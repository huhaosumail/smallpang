package com.ximalaya.smallpang.service;

import com.ximalaya.smallpang.model.Product;
import com.ximalaya.smallpang.repository.ProductRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

@Service
@Transactional(readOnly = true)
public class ProductService {

    private final ProductRepository productRepository;

    public ProductService(ProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    public List<Product> listAll() {
        return productRepository.findAll();
    }

    public List<Product> listByCategory(String category) {
        return productRepository.findByCategoryIgnoreCase(category);
    }

    public Optional<Product> findById(Long id) {
        return productRepository.findById(id);
    }

    @Transactional
    public Product save(Product product) {
        return productRepository.save(product);
    }

    @Transactional
    public void initSampleData() {
        if (productRepository.count() > 0) {
            return;
        }
        save(new Product(null, "无线蓝牙耳机", "数码", new BigDecimal("199.00"), 120, "降噪长续航"));
        save(new Product(null, "纯棉T恤", "服饰", new BigDecimal("89.00"), 300, "夏季基础款"));
        save(new Product(null, "有机燕麦片", "食品", new BigDecimal("39.90"), 500, "500g 装"));
        save(new Product(null, "便携保温杯", "家居", new BigDecimal("59.00"), 80, "500ml 不锈钢"));
    }
}
