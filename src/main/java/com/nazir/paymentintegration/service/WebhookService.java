package com.nazir.paymentintegration.service;

import com.nazir.paymentintegration.model.Order;
import com.nazir.paymentintegration.repository.OrderRepository;
import com.stripe.model.Charge;
import com.stripe.model.Event;
import com.stripe.model.PaymentIntent;
import com.stripe.model.StripeObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.Optional;
import java.util.UUID;

@Service
public class WebhookService {

    private static final Logger log = LoggerFactory.getLogger(WebhookService.class);

    private final OrderService orderService;
    private final OrderRepository orders;

    public WebhookService(OrderService orderService, OrderRepository orders) {
        this.orderService = orderService;
        this.orders = orders;
    }

    /**
     * Stripe may send the same event more than once. Each handler is idempotent:
     * setting an order to PAID twice has no further effect.
     */
    @Transactional
    public void handle(Event event) {
        log.info("Stripe event: {} ({})", event.getType(), event.getId());

        switch (event.getType()) {
            case "payment_intent.succeeded" -> {
                PaymentIntent pi = dataObject(event, PaymentIntent.class);
                orderFor(pi).ifPresent(o -> orderService.markPaid(o.getId()));
            }
            case "payment_intent.payment_failed" -> {
                PaymentIntent pi = dataObject(event, PaymentIntent.class);
                orderFor(pi).ifPresent(o -> orderService.markFailed(o.getId()));
            }
            case "charge.refunded" -> {
                Charge charge = dataObject(event, Charge.class);
                orders.findByPaymentIntentId(charge.getPaymentIntent()).ifPresent(o -> orderService.markRefunded(o.getId()));
            }
            default -> log.debug("Ignored event type: {}", event.getType());
        }
    }

    private Optional<Order> orderFor(PaymentIntent pi) {
        String orderId = pi.getMetadata().get("orderId");
        if (orderId == null) {
            return Optional.empty();
        }
        return orders.findById(UUID.fromString(orderId));
    }

    private <T extends StripeObject> T dataObject(Event event, Class<T> type) {
        return event.getDataObjectDeserializer().getObject()
                .filter(type::isInstance)
                .map(type::cast)
                .orElseThrow(() -> new IllegalStateException("Cannot read event data: " + event.getId()));
    }
}