package com.ximalaya.smallpang.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record AddCartItemRequest(
        @NotBlank String userId,
        @NotNull Long productId,
        @Min(1) int quantity
) {
}
