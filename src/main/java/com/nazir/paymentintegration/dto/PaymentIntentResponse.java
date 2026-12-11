package com.nazir.paymentintegration.dto;

public record PaymentIntentResponse(String paymentIntentId, String clientSecret, String status) {
}