package com.ecommerce.shop.service;

/** Unchecked on purpose: {@code @Transactional} rolls back on unchecked exceptions, not checked ones. */
public class PaymentDeclinedException extends RuntimeException {

	public PaymentDeclinedException() {
		super("Payment was declined");
	}

}
