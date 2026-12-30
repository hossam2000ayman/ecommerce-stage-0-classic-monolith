package com.ecommerce.shop.repository;

import com.ecommerce.shop.domain.Product;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ProductRepository extends JpaRepository<Product, Long> {
}
