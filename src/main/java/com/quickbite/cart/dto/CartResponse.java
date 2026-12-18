package com.quickbite.cart.dto;

import java.math.BigDecimal;
import java.util.List;

public record CartResponse(
        String userId,
        List<CartItemResponse> items,
        int totalQuantity,
        BigDecimal totalAmount
) {
}
