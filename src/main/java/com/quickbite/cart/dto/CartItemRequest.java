package com.quickbite.cart.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

public record CartItemRequest(
        @NotBlank(message = "menuItemId must not be blank")
        String menuItemId,

        @NotBlank(message = "name must not be blank")
        String name,

        @NotNull(message = "unitPrice must not be null")
        @DecimalMin(value = "0.01", message = "unitPrice must be greater than 0")
        BigDecimal unitPrice,

        @Min(value = 1, message = "quantity must be at least 1")
        @Max(value = 99, message = "quantity must not exceed 99")
        int quantity
) {
}
