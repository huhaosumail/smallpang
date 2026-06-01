package com.ximalaya.smallpang.service;

import com.ximalaya.smallpang.dto.AddCartItemRequest;
import com.ximalaya.smallpang.model.CartItem;
import com.ximalaya.smallpang.model.Product;
import com.ximalaya.smallpang.repository.CartItemRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional(readOnly = true)
public class CartService {

    private final ProductService productService;
    private final CartItemRepository cartItemRepository;

    public CartService(ProductService productService, CartItemRepository cartItemRepository) {
        this.productService = productService;
        this.cartItemRepository = cartItemRepository;
    }

    public List<CartItem> getCart(String userId) {
        return cartItemRepository.findByUserId(userId);
    }

    @Transactional
    public CartItem addItem(AddCartItemRequest request) {
        Product product = productService.findById(request.productId())
                .orElseThrow(() -> new IllegalArgumentException("商品不存在: " + request.productId()));

        return cartItemRepository.findByUserIdAndProductId(request.userId(), product.getId())
                .map(existing -> {
                    existing.setQuantity(existing.getQuantity() + request.quantity());
                    return cartItemRepository.save(existing);
                })
                .orElseGet(() -> cartItemRepository.save(new CartItem(
                        request.userId(),
                        product.getId(),
                        product.getName(),
                        request.quantity(),
                        product.getPrice()
                )));
    }

    @Transactional
    public void clearCart(String userId) {
        cartItemRepository.deleteByUserId(userId);
    }
}
