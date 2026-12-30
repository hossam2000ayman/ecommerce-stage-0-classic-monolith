package com.ecommerce.shop.service;

import java.util.List;
import java.util.Map;
import java.util.TreeSet;

import com.ecommerce.shop.domain.Inventory;
import com.ecommerce.shop.domain.Order;
import com.ecommerce.shop.domain.Payment;
import com.ecommerce.shop.domain.Product;
import com.ecommerce.shop.repository.InventoryRepository;
import com.ecommerce.shop.repository.JobRepository;
import com.ecommerce.shop.repository.OrderRepository;
import com.ecommerce.shop.repository.PaymentRepository;
import com.ecommerce.shop.repository.ProductRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OrderService {

	private final ProductRepository products;

	private final InventoryRepository inventory;

	private final OrderRepository orders;

	private final PaymentRepository payments;

	private final JobRepository jobs;

	private final PaymentGateway paymentGateway;

	public OrderService(ProductRepository products, InventoryRepository inventory, OrderRepository orders,
			PaymentRepository payments, JobRepository jobs, PaymentGateway paymentGateway) {
		this.products = products;
		this.inventory = inventory;
		this.orders = orders;
		this.payments = payments;
		this.jobs = jobs;
		this.paymentGateway = paymentGateway;
	}

	/**
	 * Stock, order, payment and job commit together or not at all.
	 * <p>
	 * Trade-off: the inventory rows stay locked during the payment call, so a slow provider makes other
	 * buyers of the same product wait. And the rollback only covers our database: with a real provider,
	 * a crash after the charge but before the commit would leave a charge without an order.
	 */
	@Transactional
	public PlacedOrder placeOrder(PlaceOrderCommand command) {
		Map<Long, Integer> quantities = command.quantities();
		List<Product> found = findProducts(quantities);

		for (Inventory stock : lockInventory(quantities)) {
			stock.reserve(quantities.get(stock.getProductId()));
		}

		Order order = new Order(command.customerEmail());
		found.forEach(product -> order.addItem(product, quantities.get(product.getId())));
		orders.saveAndFlush(order);

		String reference = paymentGateway.charge(order.getId(), order.getTotal(), command.paymentToken());
		payments.save(new Payment(order.getId(), order.getTotal(), reference));

		jobs.enqueueOrderConfirmation(order.getId());
		order.confirm();
		return new PlacedOrder(order.getId(), order.getStatus(), order.getTotal());
	}

	private List<Product> findProducts(Map<Long, Integer> quantities) {
		List<Product> found = products.findAllById(quantities.keySet());
		if (found.size() != quantities.size()) {
			TreeSet<Long> missing = new TreeSet<>(quantities.keySet());
			found.forEach(product -> missing.remove(product.getId()));
			throw new ProductNotFoundException(missing);
		}
		return found;
	}

	private List<Inventory> lockInventory(Map<Long, Integer> quantities) {
		List<Inventory> locked = inventory.lockAll(quantities.keySet());
		if (locked.size() != quantities.size()) {
			throw new IllegalStateException("A product has no inventory row: " + quantities.keySet());
		}
		return locked;
	}

}
