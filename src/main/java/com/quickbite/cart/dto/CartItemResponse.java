package com.quickbite.cart.dto;

import java.math.BigDecimal;

public record CartItemResponse(
        String menuItemId,
        String name,
        BigDecimal unitPrice,
        int quantity,
        BigDecimal subtotal
) {
}
