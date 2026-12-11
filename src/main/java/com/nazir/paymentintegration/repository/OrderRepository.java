package com.nazir.paymentintegration.repository;

import com.nazir.paymentintegration.model.Order;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
import java.util.UUID;

public interface OrderRepository extends JpaRepository<Order, UUID> {
    Optional<Order> findByPaymentIntentId(String paymentIntentId);
}