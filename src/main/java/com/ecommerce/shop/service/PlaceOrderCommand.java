package com.ecommerce.shop.service;

import java.util.Map;

/** @param quantities product id to quantity */
public record PlaceOrderCommand(String customerEmail, String paymentToken, Map<Long, Integer> quantities) {
}
