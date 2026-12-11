package com.nazir.paymentintegration.controller;

import com.nazir.paymentintegration.dto.OrderResponse;
import com.nazir.paymentintegration.dto.PaymentIntentResponse;
import com.nazir.paymentintegration.dto.StripeConfigResponse;
import com.nazir.paymentintegration.service.PaymentService;
import com.stripe.exception.StripeException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;
import java.util.UUID;

@RestController
@RequestMapping("/api/payments")
public class PaymentController {

    private final PaymentService paymentService;
    private final String publishableKey;

    public PaymentController(PaymentService paymentService, @Value("${stripe.publishable-key}") String publishableKey) {
        this.paymentService = paymentService;
        this.publishableKey = publishableKey;
    }

    /** The publishable key is safe to expose. The frontend uses it to load Stripe.js. */
    @GetMapping("/config")
    public StripeConfigResponse config() {
        return new StripeConfigResponse(publishableKey);
    }

    @PostMapping("/{orderId}/intent")
    public PaymentIntentResponse createIntent(@PathVariable UUID orderId) throws StripeException {
        return paymentService.createIntent(orderId);
    }

    @PostMapping("/{orderId}/sync")
    public OrderResponse sync(@PathVariable UUID orderId) throws StripeException {
        return OrderResponse.from(paymentService.syncFromStripe(orderId));
    }

    @PostMapping("/{orderId}/refund")
    public OrderResponse refund(@PathVariable UUID orderId) throws StripeException {
        return OrderResponse.from(paymentService.refund(orderId));
    }
}