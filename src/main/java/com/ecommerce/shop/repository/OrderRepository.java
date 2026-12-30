package com.ecommerce.shop.repository;

import com.ecommerce.shop.domain.Order;

import org.springframework.data.jpa.repository.JpaRepository;

public interface OrderRepository extends JpaRepository<Order, Long> {
}
