package com.nazir.paymentintegration.service;

import com.nazir.paymentintegration.exception.NotFoundException;
import com.nazir.paymentintegration.model.Order;
import com.nazir.paymentintegration.model.OrderStatus;
import com.nazir.paymentintegration.repository.OrderRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
import java.util.UUID;

@Service
public class OrderService {

    public static final String CURRENCY = "usd";

    private final OrderRepository orders;
    private final MenuService menu;

    public OrderService(OrderRepository orders, MenuService menu) {
        this.orders = orders;
        this.menu = menu;
    }

    @Transactional
    public Order create(List<String> items) {
        long total = 0;
        for (String item : items) {
            total += menu.priceOf(item);
        }
        return orders.save(new Order(CURRENCY, total, items));
    }

    @Transactional(readOnly = true)
    public Order get(UUID id) {
        return orders.findById(id).orElseThrow(() -> new NotFoundException("Order not found: " + id));
    }

    @Transactional
    public Order markPaid(UUID id) {
        Order order = get(id);
        order.setStatus(OrderStatus.PAID);
        return order;
    }

    @Transactional
    public Order markFailed(UUID id) {
        Order order = get(id);
        if (order.getStatus() != OrderStatus.PAID) {   // never downgrade a paid order
            order.setStatus(OrderStatus.FAILED);
        }
        return order;
    }

    @Transactional
    public Order markRefunded(UUID id) {
        Order order = get(id);
        order.setStatus(OrderStatus.REFUNDED);
        return order;
    }
}