package com.ecommerce.shop.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/** Stands in for a real email provider. */
@Component
class LoggingConfirmationSender implements ConfirmationSender {

	private static final Logger log = LoggerFactory.getLogger(LoggingConfirmationSender.class);

	@Override
	public void send(long orderId) {
		log.info("Order confirmation sent for order {}", orderId);
	}

}
