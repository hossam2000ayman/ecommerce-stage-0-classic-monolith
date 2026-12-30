package com.ecommerce.shop.service;

import java.math.BigDecimal;
import java.util.UUID;

import org.springframework.stereotype.Component;

/** Stands in for a real provider. The token {@code tok_declined} is refused, any other is accepted. */
@Component
class FakePaymentGateway implements PaymentGateway {

	static final String DECLINED_TOKEN = "tok_declined";

	@Override
	public String charge(long orderId, BigDecimal amount, String paymentToken) {
		if (DECLINED_TOKEN.equals(paymentToken)) {
			throw new PaymentDeclinedException();
		}
		return "fake_" + UUID.randomUUID();
	}

}
