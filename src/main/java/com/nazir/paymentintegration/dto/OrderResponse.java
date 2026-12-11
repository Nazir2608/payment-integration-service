package com.nazir.paymentintegration.dto;

import com.nazir.paymentintegration.model.Order;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record OrderResponse(
        UUID id,
        long amount,
        String currency,
        List<String> items,
        String status,
        String paymentIntentId,
        Instant createdAt) {

    public static OrderResponse from(Order o) {
        return new OrderResponse(o.getId(), o.getAmount(), o.getCurrency(), o.getItems(),
                o.getStatus().name(), o.getPaymentIntentId(), o.getCreatedAt());
    }
}