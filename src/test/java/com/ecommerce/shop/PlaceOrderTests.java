package com.ecommerce.shop;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import static org.assertj.core.api.Assertions.assertThat;

class PlaceOrderTests extends IntegrationTest {

	@Autowired
	private MockMvcTester mvc;

	@Test
	void confirmsTheOrderAndSavesEverything() {
		long product = productWithStock("12.50", 5);

		MvcTestResult result = post("tok_ok", item(product, 2));

		assertThat(result).hasStatus(HttpStatus.CREATED);
		assertThat(result).bodyJson().extractingPath("$.status").isEqualTo("CONFIRMED");
		assertThat(result).bodyJson().extractingPath("$.total").isEqualTo(25.0);
		assertThat(stockOf(product)).isEqualTo(3);
		assertThat(count("orders WHERE status = 'CONFIRMED' AND total = 25.00")).isOne();
		assertThat(count("order_items WHERE quantity = 2 AND unit_price = 12.50")).isOne();
		assertThat(count("payments WHERE amount = 25.00")).isOne();
		assertThat(count("jobs WHERE status = 'PENDING'")).isOne();
	}

	@Test
	void declinedPaymentRollsBackOrderAndStock() {
		long product = productWithStock("12.50", 5);

		assertThat(post("tok_declined", item(product, 2))).hasStatus(HttpStatus.PAYMENT_REQUIRED);

		assertThat(stockOf(product)).isEqualTo(5);
		assertNothingWasSaved();
	}

	@Test
	void oneItemOutOfStockRollsBackTheWholeCart() {
		long available = productWithStock("10.00", 5);
		long soldOut = productWithStock("10.00", 0);

		assertThat(post("tok_ok", item(available, 1) + "," + item(soldOut, 1))).hasStatus(HttpStatus.CONFLICT);

		assertThat(stockOf(available)).isEqualTo(5);
		assertNothingWasSaved();
	}

	@Test
	void sameProductTwiceIsCheckedAgainstTheCombinedQuantity() {
		long product = productWithStock("10.00", 3);

		assertThat(post("tok_ok", item(product, 2) + "," + item(product, 2))).hasStatus(HttpStatus.CONFLICT);

		assertThat(stockOf(product)).isEqualTo(3);
	}

	@Test
	void repeatingAProductDoesNotGetAroundTheQuantityLimit() {
		long product = productWithStock("10.00", 500);

		assertThat(post("tok_ok", item(product, 100) + "," + item(product, 1))).hasStatus(HttpStatus.BAD_REQUEST);
		assertThat(stockOf(product)).isEqualTo(500);

		assertThat(post("tok_ok", item(product, 60) + "," + item(product, 40))).hasStatus(HttpStatus.CREATED);
		assertThat(stockOf(product)).isEqualTo(400);
	}

	@Test
	void unknownProductIsNotFound() {
		assertThat(post("tok_ok", item(999_999, 1))).hasStatus(HttpStatus.NOT_FOUND);
	}

	@Test
	void invalidRequestsAreRejected() {
		long product = productWithStock("10.00", 3);

		assertThat(post("tok_ok", item(product, 0))).hasStatus(HttpStatus.BAD_REQUEST);
		assertThat(post("tok_ok", item(product, -1))).hasStatus(HttpStatus.BAD_REQUEST);
		assertThat(post("tok_ok", "")).hasStatus(HttpStatus.BAD_REQUEST);
		assertThat(post("tok_ok", "null")).hasStatus(HttpStatus.BAD_REQUEST);
		assertThat(stockOf(product)).isEqualTo(3);
	}

	@Test
	void laterPriceChangeDoesNotChangeOldOrders() {
		long product = productWithStock("10.00", 3);
		buy(Map.of(product, 1));

		jdbc.sql("UPDATE products SET price = 99.00").update();

		assertThat(count("order_items WHERE unit_price = 10.00")).isOne();
	}

	private void assertNothingWasSaved() {
		assertThat(count("orders")).isZero();
		assertThat(count("order_items")).isZero();
		assertThat(count("payments")).isZero();
		assertThat(count("jobs")).isZero();
	}

	private static String item(long productId, int quantity) {
		return "{\"productId\": %d, \"quantity\": %d}".formatted(productId, quantity);
	}

	private MvcTestResult post(String token, String items) {
		return mvc.post().uri("/orders").contentType(MediaType.APPLICATION_JSON).content("""
				{"customerEmail": "buyer@example.com", "paymentToken": "%s", "items": [%s]}
				""".formatted(token, items)).exchange();
	}

}
