package com.ecommerce.shop.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "inventory")
public class Inventory {

	@Id
	private Long productId;

	private int quantity;

	protected Inventory() {
	}

	/** Only safe while this row is locked: it is a read followed by a write. */
	public void reserve(int requested) {
		if (requested <= 0) {
			throw new IllegalArgumentException("requested must be positive");
		}
		if (requested > quantity) {
			throw new OutOfStockException(productId, requested, quantity);
		}
		quantity -= requested;
	}

	public Long getProductId() {
		return productId;
	}

	public int getQuantity() {
		return quantity;
	}

}
