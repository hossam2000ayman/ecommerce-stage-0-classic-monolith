package com.ecommerce.shop.controller;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import com.ecommerce.shop.service.PlaceOrderCommand;

import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record PlaceOrderRequest(@NotBlank @Email String customerEmail, @NotBlank String paymentToken,
		@NotEmpty @Size(max = 50) List<@NotNull @Valid Item> items) {

	private static final int MAX_PER_PRODUCT = 100;

	public record Item(@NotNull Long productId, @NotNull @Positive @Max(MAX_PER_PRODUCT) Integer quantity) {
	}

	/** Without this, repeating a product line would get around the limit on each line. */
	@AssertTrue(message = "at most " + MAX_PER_PRODUCT + " of each product")
	boolean isWithinLimitPerProduct() {
		if (items == null) {
			return true;
		}
		Map<Long, Long> totals = items.stream()
			.filter(item -> item != null && item.productId() != null && item.quantity() != null)
			.collect(Collectors.groupingBy(Item::productId, Collectors.summingLong(Item::quantity)));
		return totals.values().stream().allMatch(total -> total <= MAX_PER_PRODUCT);
	}

	/** The same product listed twice becomes one line. */
	PlaceOrderCommand toCommand() {
		Map<Long, Integer> quantities = items.stream()
			.collect(Collectors.toMap(Item::productId, Item::quantity, Integer::sum));
		return new PlaceOrderCommand(customerEmail, paymentToken, quantities);
	}

}
