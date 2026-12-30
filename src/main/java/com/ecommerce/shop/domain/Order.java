package com.ecommerce.shop.domain;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;

@Entity
@Table(name = "orders")
public class Order {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	private String customerEmail;

	@Enumerated(EnumType.STRING)
	private OrderStatus status = OrderStatus.PENDING;

	private BigDecimal total = BigDecimal.ZERO;

	@OneToMany(mappedBy = "order", cascade = CascadeType.PERSIST)
	private List<OrderItem> items = new ArrayList<>();

	protected Order() {
	}

	public Order(String customerEmail) {
		this.customerEmail = customerEmail;
	}

	public void addItem(Product product, int quantity) {
		OrderItem item = new OrderItem(this, product.getId(), quantity, product.getPrice());
		items.add(item);
		total = total.add(item.lineTotal());
	}

	public void confirm() {
		if (status != OrderStatus.PENDING) {
			throw new IllegalStateException("Only a pending order can be confirmed, was " + status);
		}
		status = OrderStatus.CONFIRMED;
	}

	public Long getId() {
		return id;
	}

	public String getCustomerEmail() {
		return customerEmail;
	}

	public OrderStatus getStatus() {
		return status;
	}

	public BigDecimal getTotal() {
		return total;
	}

}
