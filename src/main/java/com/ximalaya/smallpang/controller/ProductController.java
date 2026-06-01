package com.ximalaya.smallpang.controller;

import com.ximalaya.smallpang.dto.ApiResponse;
import com.ximalaya.smallpang.model.Product;
import com.ximalaya.smallpang.service.ProductService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/products")
public class ProductController {

    private final ProductService productService;

    public ProductController(ProductService productService) {
        this.productService = productService;
    }

    @GetMapping
    public ApiResponse<List<Product>> list(@RequestParam(required = false) String category) {
        if (category != null && !category.isBlank()) {
            return ApiResponse.ok(productService.listByCategory(category));
        }
        return ApiResponse.ok(productService.listAll());
    }

    @GetMapping("/{id}")
    public ApiResponse<Product> detail(@PathVariable Long id) {
        return productService.findById(id)
                .map(ApiResponse::ok)
                .orElseGet(() -> ApiResponse.fail("商品不存在"));
    }
}
