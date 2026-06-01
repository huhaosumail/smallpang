package com.ximalaya.smallpang.service;

import com.ximalaya.smallpang.dto.CreateOrderRequest;
import com.ximalaya.smallpang.model.Order;
import com.ximalaya.smallpang.model.OrderItem;
import com.ximalaya.smallpang.model.Product;
import com.ximalaya.smallpang.repository.OrderRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Service
@Transactional(readOnly = true)
public class OrderService {

    private final ProductService productService;
    private final OrderRepository orderRepository;

    public OrderService(ProductService productService, OrderRepository orderRepository) {
        this.productService = productService;
        this.orderRepository = orderRepository;
    }

    public List<Order> listByUser(String userId) {
        return orderRepository.findWithItemsByUserId(userId);
    }

    public Optional<Order> findById(Long id) {
        return orderRepository.findWithItemsById(id);
    }

    @Transactional
    public Order create(CreateOrderRequest request) {
        Order order = new Order();
        order.setUserId(request.userId());
        order.setStatus(Order.Status.PENDING);
        order.setCreatedAt(LocalDateTime.now());

        BigDecimal total = BigDecimal.ZERO;

        for (CreateOrderRequest.OrderLine line : request.items()) {
            Product product = productService.findById(line.productId())
                    .orElseThrow(() -> new IllegalArgumentException("商品不存在: " + line.productId()));
            if (product.getStock() < line.quantity()) {
                throw new IllegalArgumentException("库存不足: " + product.getName());
            }
            product.setStock(product.getStock() - line.quantity());
            productService.save(product);

            OrderItem item = new OrderItem(
                    product.getId(), product.getName(), line.quantity(), product.getPrice());
            order.addItem(item);
            total = total.add(product.getPrice().multiply(BigDecimal.valueOf(line.quantity())));
        }

        order.setTotalAmount(total);
        return orderRepository.save(order);
    }

    @Transactional
    public Order updateStatus(Long orderId, Order.Status status) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new IllegalArgumentException("订单不存在: " + orderId));
        order.setStatus(status);
        return orderRepository.save(order);
    }
}
