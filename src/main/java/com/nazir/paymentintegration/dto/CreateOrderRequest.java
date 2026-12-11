package com.nazir.paymentintegration.dto;

import jakarta.validation.constraints.NotEmpty;
import java.util.List;

public record CreateOrderRequest(@NotEmpty(message = "Select at least one item") List<String> items) {
}