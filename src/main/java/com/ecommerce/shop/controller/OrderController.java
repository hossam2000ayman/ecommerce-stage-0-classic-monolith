package com.ecommerce.shop.controller;

import com.ecommerce.shop.service.OrderService;
import com.ecommerce.shop.service.PlacedOrder;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
class OrderController {

	private final OrderService orderService;

	OrderController(OrderService orderService) {
		this.orderService = orderService;
	}

	@PostMapping("/orders")
	@ResponseStatus(HttpStatus.CREATED)
	PlacedOrder placeOrder(@Valid @RequestBody PlaceOrderRequest request) {
		return orderService.placeOrder(request.toCommand());
	}

}
