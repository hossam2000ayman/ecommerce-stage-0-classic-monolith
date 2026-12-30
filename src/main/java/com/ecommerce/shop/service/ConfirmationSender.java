package com.ecommerce.shop.service;

public interface ConfirmationSender {

	/** May be called more than once for an order: a worker can die after sending but before saving that. */
	void send(long orderId);

}
