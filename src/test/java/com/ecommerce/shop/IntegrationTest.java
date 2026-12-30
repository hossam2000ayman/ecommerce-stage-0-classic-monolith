package com.ecommerce.shop;

import java.math.BigDecimal;
import java.util.Map;

import com.ecommerce.shop.service.ConfirmationSender;
import com.ecommerce.shop.service.OrderService;
import com.ecommerce.shop.service.PlaceOrderCommand;
import com.ecommerce.shop.service.PlacedOrder;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/** Real Postgres, real transactions. Not @Transactional: that would hide commits and rollbacks. */
@SpringBootTest(properties = "shop.jobs.enabled=false")
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
abstract class IntegrationTest {

	@Autowired
	protected JdbcClient jdbc;

	@Autowired
	protected OrderService orderService;

	@MockitoBean
	protected ConfirmationSender confirmationSender;

	@BeforeEach
	void emptyDatabase() {
		jdbc.sql("TRUNCATE jobs, payments, order_items, orders, inventory, products").update();
	}

	protected long productWithStock(String price, int stock) {
		long id = jdbc.sql("INSERT INTO products (name, price) VALUES ('Lamp', :price) RETURNING id")
			.param("price", new BigDecimal(price))
			.query(Long.class)
			.single();
		jdbc.sql("INSERT INTO inventory (product_id, quantity) VALUES (:id, :stock)")
			.param("id", id)
			.param("stock", stock)
			.update();
		return id;
	}

	protected PlacedOrder buy(Map<Long, Integer> quantities) {
		return orderService.placeOrder(new PlaceOrderCommand("buyer@example.com", "tok_ok", quantities));
	}

	protected int stockOf(long productId) {
		return jdbc.sql("SELECT quantity FROM inventory WHERE product_id = :id")
			.param("id", productId)
			.query(Integer.class)
			.single();
	}

	protected int count(String table) {
		return jdbc.sql("SELECT count(*) FROM " + table).query(Integer.class).single();
	}

}
