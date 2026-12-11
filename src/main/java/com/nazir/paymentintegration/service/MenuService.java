package com.nazir.paymentintegration.service;

import org.springframework.stereotype.Service;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

@Service
public class MenuService {

    private static final Map<String, Long> MENU;

    static {
        Map<String, Long> m = new LinkedHashMap<>();
        m.put("Margherita Pizza", 1299L);
        m.put("Veg Burger", 899L);
        m.put("Pasta Alfredo", 1099L);
        m.put("French Fries", 399L);
        m.put("Coca-Cola", 150L);
        MENU = Collections.unmodifiableMap(m);
    }

    public Map<String, Long> getMenu() {
        return MENU;
    }

    public long priceOf(String item) {
        Long price = MENU.get(item);
        if (price == null) {
            throw new IllegalArgumentException("Unknown menu item: " + item);
        }
        return price;
    }
}