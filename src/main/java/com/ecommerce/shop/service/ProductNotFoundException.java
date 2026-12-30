package com.ecommerce.shop.service;

import java.util.Collection;

public class ProductNotFoundException extends RuntimeException {

	public ProductNotFoundException(Collection<Long> productIds) {
		super("Unknown products: " + productIds);
	}

}
