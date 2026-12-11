package com.nazir.paymentintegration.model;

public enum OrderStatus {
    CREATED,          // order saved, no payment started
    PAYMENT_PENDING,  // PaymentIntent created, waiting for the customer
    PAID,             // confirmed by Stripe (webhook or sync)
    FAILED,           // payment failed
    REFUNDED          // money returned to the customer
}