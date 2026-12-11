package com.nazir.paymentintegration.service;

import com.nazir.paymentintegration.dto.PaymentIntentResponse;
import com.nazir.paymentintegration.model.Order;
import com.nazir.paymentintegration.model.OrderStatus;
import com.stripe.exception.StripeException;
import com.stripe.model.PaymentIntent;
import com.stripe.model.Refund;
import com.stripe.net.RequestOptions;
import com.stripe.param.PaymentIntentCreateParams;
import com.stripe.param.RefundCreateParams;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.UUID;

@Service
public class PaymentService {

    private final OrderService orderService;

    public PaymentService(OrderService orderService) {
        this.orderService = orderService;
    }

    /** Step 1 of payment: create (or reuse) a Stripe PaymentIntent for the order. */
    @Transactional
    public PaymentIntentResponse createIntent(UUID orderId) throws StripeException {
        Order order = orderService.get(orderId);
        if (order.getStatus() == OrderStatus.PAID || order.getStatus() == OrderStatus.REFUNDED) {
            throw new IllegalStateException("Order is already " + order.getStatus());
        }

        PaymentIntent intent;
        if (order.getPaymentIntentId() != null) {
            intent = PaymentIntent.retrieve(order.getPaymentIntentId());
        } else {
            PaymentIntentCreateParams params = PaymentIntentCreateParams.builder()
                    .setAmount(order.getAmount())
                    .setCurrency(order.getCurrency())
                    .putMetadata("orderId", order.getId().toString())   // links webhook events back to the order
                    .setAutomaticPaymentMethods(PaymentIntentCreateParams.AutomaticPaymentMethods.builder()
                                    .setEnabled(true).build()).build();

            RequestOptions options = RequestOptions.builder().setIdempotencyKey("intent-" + order.getId()).build();

            intent = PaymentIntent.create(params, options);
            order.setPaymentIntentId(intent.getId());
        }

        order.setStatus(OrderStatus.PAYMENT_PENDING);
        return new PaymentIntentResponse(intent.getId(), intent.getClientSecret(), intent.getStatus());
    }

    /** Fallback: ask Stripe directly for the latest status (useful when webhooks are not running). */
    @Transactional
    public Order syncFromStripe(UUID orderId) throws StripeException {
        Order order = orderService.get(orderId);
        if (order.getPaymentIntentId() == null) {
            throw new IllegalStateException("Payment has not been started for this order");
        }

        PaymentIntent intent = PaymentIntent.retrieve(order.getPaymentIntentId());
        return switch (intent.getStatus()) {
            case "succeeded" -> orderService.markPaid(orderId);
            case "canceled" -> orderService.markFailed(orderId);
            default -> order;   // requires_payment_method, processing, etc.: keep waiting
        };
    }

    /** Full refund of a PAID order. */
    @Transactional
    public Order refund(UUID orderId) throws StripeException {
        Order order = orderService.get(orderId);
        if (order.getStatus() != OrderStatus.PAID) {
            throw new IllegalStateException("Only PAID orders can be refunded, current: " + order.getStatus());
        }

        RefundCreateParams params = RefundCreateParams.builder()
                .setPaymentIntent(order.getPaymentIntentId())
                .build();

        Refund.create(params, RequestOptions.builder()
                .setIdempotencyKey("refund-" + orderId)
                .build());

        return orderService.markRefunded(orderId);
    }
}