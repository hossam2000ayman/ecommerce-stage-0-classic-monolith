package com.ecommerce.shop.domain;

import java.math.BigDecimal;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "payments")
public class Payment {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	private Long orderId;

	private BigDecimal amount;

	private String providerReference;

	protected Payment() {
	}

	public Payment(Long orderId, BigDecimal amount, String providerReference) {
		this.orderId = orderId;
		this.amount = amount;
		this.providerReference = providerReference;
	}

}
