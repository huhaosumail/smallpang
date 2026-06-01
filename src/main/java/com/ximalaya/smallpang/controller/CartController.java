package com.ximalaya.smallpang.controller;

import com.ximalaya.smallpang.dto.AddCartItemRequest;
import com.ximalaya.smallpang.dto.ApiResponse;
import com.ximalaya.smallpang.model.CartItem;
import com.ximalaya.smallpang.service.CartService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/cart")
public class CartController {

    private final CartService cartService;

    public CartController(CartService cartService) {
        this.cartService = cartService;
    }

    @GetMapping
    public ApiResponse<List<CartItem>> getCart(@RequestParam String userId) {
        return ApiResponse.ok(cartService.getCart(userId));
    }

    @PostMapping("/items")
    public ApiResponse<CartItem> addItem(@Valid @RequestBody AddCartItemRequest request) {
        return ApiResponse.ok("已加入购物车", cartService.addItem(request));
    }

    @DeleteMapping
    public ApiResponse<Void> clearCart(@RequestParam String userId) {
        cartService.clearCart(userId);
        return ApiResponse.ok("购物车已清空", null);
    }
}
