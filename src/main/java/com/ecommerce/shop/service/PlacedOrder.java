package com.ecommerce.shop.service;

import java.math.BigDecimal;

import com.ecommerce.shop.domain.OrderStatus;

public record PlacedOrder(long id, OrderStatus status, BigDecimal total) {
}
