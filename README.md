# SmallPang 小胖电商

与 `waybill-tracker` 同级的轻量 Spring Boot 电商 REST 服务，提供商品、购物车、订单等基础接口。

## 技术栈

- Java 21
- Spring Boot 3.2.5
- Spring Data JPA
- H2 内存数据库（业务数据持久化，开箱即用）

## 数据存储

业务数据与限流计数均通过 **H2 内存数据库 + Spring Data JPA** 持久化。

### 数据库配置

```yaml
spring:
  datasource:
    url: jdbc:h2:mem:smallpang;DB_CLOSE_DELAY=-1;MODE=MySQL
    username: sa
    password:
  jpa:
    hibernate:
      ddl-auto: update   # 启动时自动建表/更新表结构
  h2:
    console:
      enabled: true
      path: /h2-console  # 浏览器访问 H2 控制台
```

H2 控制台连接信息：

| 项 | 值 |
|----|-----|
| JDBC URL | `jdbc:h2:mem:smallpang` |
| 用户名 | `sa` |
| 密码 | （空） |

### 数据表

| 表名 | JPA 实体 | 主键 | 主要字段 | 说明 |
|------|----------|------|----------|------|
| `product` | `Product` | `id` (自增) | `name`, `category`, `price`, `stock`, `description` | 商品 |
| `cart_item` | `CartItem` | `id` (自增) | `user_id`, `product_id`, `product_name`, `quantity`, `unit_price` | 购物车，`user_id + product_id` 唯一 |
| `orders` | `Order` | `id` (自增) | `user_id`, `status`, `total_amount`, `created_at` | 订单（表名避开 SQL 保留字 `order`） |
| `order_item` | `OrderItem` | `id` (自增) | `order_id`, `product_id`, `product_name`, `quantity`, `unit_price` | 订单明细，外键关联 `orders.id` |
| `rate_limit_counter` | `RateLimitCounter` | `id` (自增) | `bucket_key`, `window_second`, `count` | 限流计数，`bucket_key + window_second` 唯一 |

### 表关系

```
product (1) ──< (N) cart_item     # 按 product_id 逻辑关联
product (1) ──< (N) order_item   # 按 product_id 逻辑关联
orders  (1) ──< (N) order_item   # order_id 外键
```

### 代码分层

| 层 | 包/类 | 职责 |
|----|-------|------|
| 实体 | `model/Product`, `CartItem`, `Order`, `OrderItem` | JPA `@Entity`，映射上表 |
| 仓库 | `repository/*Repository` | Spring Data JPA 数据访问（含 `RateLimitCounterRepository`） |
| 服务 | `service/*Service`, `ratelimit/PerSecondRateLimiter` | 业务逻辑 / 限流计数 + `@Transactional` |
| 初始化 | `config/DataInitializer` | 启动时若 `product` 表为空则写入 4 条示例商品 |

### 特点与说明

- **H2 内存库**：数据在进程运行期间持久于 H2，进程退出后清空；重启会重新建表并初始化示例商品
- **自动建表**：`ddl-auto: update`，无需手写 SQL 迁移脚本
- **事务**：写操作（加购、下单、限流计数）使用 `@Transactional` 保证一致性
- **限流计数**：写入 H2 表 `rate_limit_counter`，见下文「API 限流」章节

## 启动

```bash
cd smallpang
mvn spring-boot:run
```

服务默认端口：**8091**

## API 入口

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/api/health` | 健康检查 |
| GET | `/api/products` | 商品列表，可选 `?category=数码` |
| GET | `/api/products/{id}` | 商品详情 |
| GET | `/api/cart?userId=u001` | 查看购物车 |
| POST | `/api/cart/items` | 加入购物车 |
| DELETE | `/api/cart?userId=u001` | 清空购物车 |
| GET | `/api/orders?userId=u001` | 用户订单列表 |
| GET | `/api/orders/{id}` | 订单详情 |
| POST | `/api/orders` | 创建订单 |
| PUT | `/api/orders/{id}/status?status=PAID` | 更新订单状态 |

## 示例

```bash
# 商品列表
curl http://localhost:8091/api/products

# 加入购物车
curl -X POST http://localhost:8091/api/cart/items \
  -H 'Content-Type: application/json' \
  -d '{"userId":"u001","productId":1,"quantity":2}'

# 下单
curl -X POST http://localhost:8091/api/orders \
  -H 'Content-Type: application/json' \
  -d '{"userId":"u001","items":[{"productId":1,"quantity":1}]}'
```

启动后会自动初始化 4 个示例商品。

## API 限流

针对 `/api/**` JSON 接口提供**按端点、秒级**的限流能力，用于应对特定路由上的突发自动化流量（如商品搜索、领券等），避免影响正常用户并减少无效日志。

### 设计要点

| 能力 | 说明 |
|------|------|
| 按端点配置 | 每个 `METHOD /api/path` 可单独设置 QPS 上限 |
| 秒级窗口 | 固定 1 秒时间窗（requests per second），非分钟/小时 |
| 作用范围 | 仅 `/api/**`；未配置的端点行为与改造前一致 |
| 客户端识别 | 优先使用已有 Session ID；无 Session 时回退到客户端 IP（支持 `X-Forwarded-For` / `X-Real-IP`） |
| 超限响应 | HTTP **429**，JSON 体沿用 `ApiResponse` 格式，并附带 `Retry-After: 1` |
| 存储 | H2 表 `rate_limit_counter`，与业务数据共用同一数据源 |

### 技术架构

```
HTTP Request (/api/*)
       │
       ▼
┌──────────────────┐
│  RateLimitFilter │  ← Servlet Filter，最高优先级，仅匹配 /api/*
└────────┬─────────┘
         │
         ▼
┌──────────────────────────┐
│ EndpointRateLimitMatcher │  ← 将请求匹配到配置的 endpoint 规则
└────────┬─────────────────┘
         │ 未匹配 → 直接放行
         ▼
┌──────────────────────────┐
│ ClientIdentityResolver   │  ← session:{id} 或 ip:{address}
└────────┬─────────────────┘
         ▼
┌──────────────────────────┐
│ PerSecondRateLimiter     │  ← H2 rate_limit_counter 表 + 1 秒固定窗口
└────────┬─────────────────┘
         │ 超限 → 429 JSON
         ▼
   Controller 正常处理
```

**核心模块**

| 包/类 | 职责 |
|-------|------|
| `config/RateLimitProperties` | 读取 `application.yml` 中的限流配置 |
| `config/RateLimitConfig` | 注册 Filter、启用定时清理 |
| `ratelimit/RateLimitFilter` | 请求拦截与 429 响应写入 |
| `ratelimit/EndpointRateLimitMatcher` | 规则匹配，路径占位符 `{id}` 自动转为 Ant 模式 |
| `ratelimit/RateLimitCounter` | JPA 实体，映射限流计数表 |
| `ratelimit/RateLimitCounterRepository` | 限流计数数据访问（含悲观锁查询） |
| `ratelimit/PerSecondRateLimiter` | 秒级计数递增与过期窗口清理 |
| `ratelimit/ClientIdentityResolver` | 解析客户端身份 |

### H2 计数实现原理

限流计数持久化在 H2 表 **`rate_limit_counter`** 中，与商品/订单等业务表共用同一数据源。

#### 表结构 `rate_limit_counter`

| 字段 | 类型 | 约束 | 说明 |
|------|------|------|------|
| `id` | BIGINT | PK, 自增 | 记录 ID |
| `bucket_key` | VARCHAR(512) | NOT NULL | 计数桶标识 `{clientId}\|{endpoint}` |
| `window_second` | BIGINT | NOT NULL | Unix 秒级时间戳（窗口标识） |
| `count` | INT | NOT NULL | 当前窗口内请求计数 |

唯一约束：`uk_rate_limit_bucket_window (bucket_key, window_second)`

#### 计数桶 Key

每次请求进入 Filter 后，按以下规则组装计数桶 Key：

```
bucketKey = {clientId}|{endpoint}
```

示例：

```
ip:127.0.0.1|GET /api/products
session:a1b2c3d4|POST /api/cart/items
```

同一客户端、同一端点、同一秒内共享一条计数记录；不同客户端或不同端点互不影响。

#### 固定窗口算法

采用**按秒对齐的固定窗口**（Fixed Window），以 Unix 秒级时间戳作为窗口标识：

```
windowSecond = Instant.now().getEpochSecond()   // 如 1748768784
```

每个 `(bucket_key, window_second)` 对应表中的一行：

```sql
SELECT * FROM rate_limit_counter
WHERE bucket_key = 'ip:127.0.0.1|GET /api/products'
  AND window_second = 1748768784;
-- count = 7
```

**计数流程**（`PerSecondRateLimiter.tryAcquire`）：

1. 读取当前秒 `windowSecond`
2. 在 `@Transactional` 事务中：
   - `PESSIMISTIC_WRITE` 锁定已有行，或插入新行（`count = 0`）
   - `count + 1` 后写回 H2
3. 判断 `count <= limitPerSecond`：
   - 是 → 放行（`permitted = true`）
   - 否 → 拒绝（返回 429，`Retry-After: 1`）

```
第 1~10 次请求（同一秒）  → count: 1→10  → 200 OK
第 11 次请求（同一秒）    → count: 11     → 429 Too Many Requests
下一秒第 1 次请求         → 新行 count=1 → 200 OK（配额重置）
```

#### 并发安全

| 机制 | 作用 |
|------|------|
| `@Transactional` | 每次计数在独立事务中完成 |
| `PESSIMISTIC_WRITE` | 对同一 `(bucket_key, window_second)` 行加写锁，避免并发竞态 |
| 唯一约束 + 重试 | 并发插入新行时捕获冲突，回退到加锁查询 |
| `@Scheduled` 定时清理 | 每 60 秒删除 2 秒前的过期行，防止表无限膨胀 |

#### 与业务表的关系

限流计数与业务数据**共用 H2 数据源**，但逻辑独立，无外键关联：

| 表 | 用途 |
|----|------|
| `product` / `cart_item` / `orders` / `order_item` | 电商业务 |
| `rate_limit_counter` | API 限流计数（短生命周期，定时清理） |

### 配置方式

在 `src/main/resources/application.yml` 中维护：

```yaml
rate-limit:
  endpoints:
    - endpoint: "GET /api/products"
      limit: 10          # 每秒最多 10 次
    - endpoint: "GET /api/products/{id}"
      limit: 20
    - endpoint: "POST /api/cart/items"
      limit: 5
```

- `endpoint`：HTTP 方法 + 路径，路径支持 `{变量}` 占位符
- `limit`：该端点在每个客户端、每一秒内允许的最大请求数
- 不在列表中的端点（如 `GET /api/health`）**不限流**

### 超限响应示例

```bash
# 快速连续请求超过限额后
curl -i http://localhost:8091/api/products
```

```http
HTTP/1.1 429
Retry-After: 1
Content-Type: application/json;charset=UTF-8

{"success":false,"message":"Too many requests. Please try again in a moment.","data":null}
```

### 验证限流

#### 自动化测试

运行全部限流相关测试：

```bash
cd smallpang
mvn test
```

仅运行限流测试：

```bash
mvn -Dtest="com.ximalaya.smallpang.ratelimit.*,com.ximalaya.smallpang.config.RateLimitPropertiesBindingTest" test
```

**测试用例一览**

| 测试类 | 用例 | 验证点 |
|--------|------|--------|
| `RateLimitFilterIntegrationTest` | `returns429WithJsonBodyWhenLimitExceeded` | 超过 `GET /api/products` 限额后返回 429、`Retry-After: 1` 及 JSON 错误体 |
| `RateLimitFilterIntegrationTest` | `doesNotRateLimitUnconfiguredEndpoints` | 未配置的 `GET /api/health` 不受限流影响 |
| `RateLimitFilterIntegrationTest` | `limitsEndpointsIndependently` | 商品列表触顶后，商品详情仍可正常访问 |
| `RateLimitFilterIntegrationTest` | `limitsPostCartItemsEndpoint` | `POST /api/cart/items` 超过 5 次/秒返回 429 |
| `RateLimitFilterIntegrationTest` | `isolatesClientsByForwardedIp` | 不同 `X-Forwarded-For` 客户端拥有独立配额 |
| `RateLimitFilterIntegrationTest` | `isolatesClientsBySession` | 不同 Session 客户端拥有独立配额 |
| `RateLimitFilterIntegrationTest` | `allowsRequestsAgainAfterWindowExpires` | 进入下一秒后配额自动恢复 |
| `RateLimitFilterIntegrationTest` | `doesNotRateLimitStaticHtmlPages` | 静态 HTML 页面（非 `/api/**`）不受限流影响 |
| `PerSecondRateLimiterTest` | `allowsRequestsUpToLimitPerSecond` | 秒级窗口内请求数不超过配置上限 |
| `PerSecondRateLimiterTest` | `deniedDecisionIncludesRetryAfter` | 拒绝决策包含 `retryAfterSeconds=1` |
| `PerSecondRateLimiterTest` | `isolatesBucketsByClientAndEndpoint` | 客户端与端点组合独立计数 |
| `EndpointRateLimitMatcherTest` | `matchesExactListEndpoint` | 精确匹配 `GET /api/products` |
| `EndpointRateLimitMatcherTest` | `matchesPathVariableEndpoint` | 路径变量 `{id}` 正确匹配 |
| `EndpointRateLimitMatcherTest` | `returnsEmptyForUnconfiguredEndpoint` | 未配置端点不匹配任何规则 |
| `ClientIdentityResolverTest` | `prefersSessionIdWhenSessionExists` | 有 Session 时优先使用 Session ID |
| `ClientIdentityResolverTest` | `fallsBackToXForwardedForWhenNoSession` | 无 Session 时使用 `X-Forwarded-For` 首段 IP |
| `ClientIdentityResolverTest` | `fallsBackToXRealIpWhenNoSessionOrForwardedHeader` | 回退到 `X-Real-IP` |
| `ClientIdentityResolverTest` | `fallsBackToRemoteAddrWhenNoProxyHeaders` | 最终回退到 `remoteAddr` |
| `RateLimitPropertiesBindingTest` | `loadsConfiguredEndpointLimits` | YAML 配置正确加载到 `RateLimitProperties` |

#### 手动验证（curl）

**场景 1：商品列表超限**

对 `GET /api/products`（默认 limit=10）连续请求，第 11 次起应返回 429：

```bash
for i in $(seq 1 12); do
  curl -s -o /dev/null -w "req $i: %{http_code}\n" http://localhost:8091/api/products
done
```

预期：前 10 次 `200`，第 11 次起 `429`。

**场景 2：未配置端点不限流**

```bash
for i in $(seq 1 20); do
  curl -s -o /dev/null -w "health $i: %{http_code}\n" http://localhost:8091/api/health
done
```

预期：全部 `200`。

**场景 3：端点间互不影响**

```bash
# 先打满商品列表配额
for i in $(seq 1 11); do curl -s -o /dev/null http://localhost:8091/api/products; done
# 商品详情仍应可访问
curl -s -o /dev/null -w "detail: %{http_code}\n" http://localhost:8091/api/products/1
```

预期：商品详情返回 `200`。

**场景 4：加入购物车超限**

```bash
for i in $(seq 1 6); do
  curl -s -o /dev/null -w "cart $i: %{http_code}\n" \
    -X POST http://localhost:8091/api/cart/items \
    -H 'Content-Type: application/json' \
    -d '{"userId":"u001","productId":1,"quantity":1}'
done
```

预期：前 5 次 `200`，第 6 次 `429`。

**场景 5：查看 429 响应详情**

```bash
for i in $(seq 1 11); do curl -s -o /dev/null http://localhost:8091/api/products; done
curl -i http://localhost:8091/api/products
```

预期响应头包含 `Retry-After: 1`，响应体为：

```json
{"success":false,"message":"Too many requests. Please try again in a moment.","data":null}
```

**场景 6：HTML 页面不受限流影响**

Filter 仅注册在 `/api/*`，静态页面路径不在限流范围内：

```bash
# HTML 演示页连续 20 次请求，应全部 200
for i in $(seq 1 20); do
  curl -s -o /dev/null -w "html $i: %{http_code}\n" http://localhost:8091/rate-limit-demo.html
done
```

预期：全部 `200`（对比 `/api/products` 第 11 次起为 `429`）。

#### 浏览器演示页

访问 **http://localhost:8091/rate-limit-demo.html**（不限流），点击「连续发起 15 次请求」可在浏览器内直观看到 API 限流效果。该页面本身位于 `/api/**` 之外，可反复打开和刷新。
