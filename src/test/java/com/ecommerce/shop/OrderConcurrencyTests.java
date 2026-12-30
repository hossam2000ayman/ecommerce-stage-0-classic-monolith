package com.ecommerce.shop;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import com.ecommerce.shop.domain.OutOfStockException;

import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class OrderConcurrencyTests extends IntegrationTest {

	/** The Stage 0 done-when test. Repeated because a race can pass by luck. */
	@RepeatedTest(10)
	void parallelBuyersNeverGetTheLastItemTwice() throws Exception {
		long product = productWithStock("25.00", 1);

		List<Throwable> failures = runTogether(20, buyer -> () -> buy(Map.of(product, 1)));

		assertThat(failures).hasSize(19).allSatisfy(ex -> assertThat(ex).isInstanceOf(OutOfStockException.class));
		assertThat(stockOf(product)).isZero();
		assertThat(count("orders WHERE status = 'CONFIRMED'")).isOne();
		assertThat(count("orders")).isOne();
		assertThat(count("payments")).isOne();
		assertThat(count("jobs")).isOne();
	}

	@Test
	void parallelCartsWithTwoProductsAllSucceed() throws Exception {
		long first = productWithStock("10.00", 100);
		long second = productWithStock("10.00", 100);

		List<Throwable> failures = runTogether(20, buyer -> () -> buy(Map.of(first, 1, second, 1)));

		assertThat(failures).isEmpty();
		assertThat(stockOf(first)).isEqualTo(80);
		assertThat(stockOf(second)).isEqualTo(80);
	}

	private interface Buyer {

		Callable<?> action(int number);

	}

	/** Starts every action at the same moment and returns the exceptions they threw. */
	private static List<Throwable> runTogether(int threads, Buyer buyer) throws Exception {
		CyclicBarrier start = new CyclicBarrier(threads);
		List<Throwable> failures = new ArrayList<>();
		try (ExecutorService executor = Executors.newFixedThreadPool(threads)) {
			List<Future<?>> results = new ArrayList<>();
			for (int i = 0; i < threads; i++) {
				Callable<?> action = buyer.action(i);
				results.add(executor.submit(() -> {
					start.await(10, TimeUnit.SECONDS);
					return action.call();
				}));
			}
			for (Future<?> result : results) {
				try {
					result.get(30, TimeUnit.SECONDS);
				}
				catch (ExecutionException ex) {
					failures.add(ex.getCause());
				}
			}
		}
		return failures;
	}

}
