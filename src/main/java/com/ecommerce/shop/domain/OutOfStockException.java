package com.ecommerce.shop.domain;

public class OutOfStockException extends RuntimeException {

	public OutOfStockException(Long productId, int requested, int available) {
		super("Product %d: requested %d, available %d".formatted(productId, requested, available));
	}

}
