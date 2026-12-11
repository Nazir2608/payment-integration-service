package com.nazir.paymentintegration.config;

import com.stripe.Stripe;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;

@Configuration
public class StripeConfig {

    private final String apiKey;

    public StripeConfig(@Value("${stripe.api-key}") String apiKey) {
        this.apiKey = apiKey;
    }

    @PostConstruct
    void init() {
        Stripe.apiKey = apiKey;   // global key used by all Stripe SDK calls
    }
}