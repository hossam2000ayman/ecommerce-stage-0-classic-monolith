package com.ecommerce.shop.service;

import java.math.BigDecimal;

public interface PaymentGateway {

	/**
	 * @return the provider's reference for the charge
	 * @throws PaymentDeclinedException if the provider refuses it
	 */
	String charge(long orderId, BigDecimal amount, String paymentToken);

}
