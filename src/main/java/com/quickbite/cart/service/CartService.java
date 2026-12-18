package com.quickbite.cart.service;

import com.quickbite.cart.dto.CartItemRequest;
import com.quickbite.cart.dto.CartItemResponse;
import com.quickbite.cart.dto.CartResponse;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Service;

@Service
public class CartService {

    private final Map<String, Map<String, CartItemResponse>> carts = new ConcurrentHashMap<>();

    public CartResponse getCart(String userId) {
        Map<String, CartItemResponse> userCart = carts.getOrDefault(userId, Map.of());
        return toCartResponse(userId, userCart);
    }

    public CartResponse addOrUpdateItem(String userId, CartItemRequest request) {
        Map<String, CartItemResponse> userCart = carts.computeIfAbsent(userId, key -> new ConcurrentHashMap<>());
        userCart.compute(request.menuItemId(), (id, existing) -> {
            int updatedQty = (existing == null) ? request.quantity() : existing.quantity() + request.quantity();
            BigDecimal subtotal = request.unitPrice().multiply(BigDecimal.valueOf(updatedQty));
            return new CartItemResponse(
                    request.menuItemId(),
                    request.name(),
                    request.unitPrice(),
                    updatedQty,
                    subtotal
            );
        });
        return toCartResponse(userId, userCart);
    }

    public CartResponse removeItem(String userId, String menuItemId) {
        Map<String, CartItemResponse> userCart = carts.get(userId);
        if (userCart != null) {
            userCart.remove(menuItemId);
        }
        return toCartResponse(userId, userCart == null ? Map.of() : userCart);
    }

    public void clearCart(String userId) {
        carts.remove(userId);
    }

    private CartResponse toCartResponse(String userId, Map<String, CartItemResponse> userCart) {
        List<CartItemResponse> items = List.copyOf(userCart.values());
        int totalQty = items.stream().mapToInt(CartItemResponse::quantity).sum();
        BigDecimal totalAmount = items.stream()
                .map(CartItemResponse::subtotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        return new CartResponse(userId, items, totalQty, totalAmount);
    }
}
