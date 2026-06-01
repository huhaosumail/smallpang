package com.ximalaya.smallpang.config;

import com.ximalaya.smallpang.service.ProductService;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class DataInitializer {

    @Bean
    CommandLineRunner initProducts(ProductService productService) {
        return args -> productService.initSampleData();
    }
}
