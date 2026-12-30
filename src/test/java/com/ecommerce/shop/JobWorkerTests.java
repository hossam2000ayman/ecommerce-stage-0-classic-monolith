package com.ecommerce.shop;

import java.time.Duration;
import java.util.Map;

import com.ecommerce.shop.repository.JobRepository;
import com.ecommerce.shop.repository.JobRepository.ClaimedJob;
import com.ecommerce.shop.service.JobWorker;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.support.TransactionTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

class JobWorkerTests extends IntegrationTest {

	private static final Duration STUCK_AFTER = Duration.ofMinutes(5);

	@Autowired
	private JobWorker worker;

	@Autowired
	private JobRepository jobs;

	@Autowired
	private TransactionTemplate transaction;

	private long product;

	@BeforeEach
	void createProduct() {
		product = productWithStock("10.00", 10);
	}

	@Test
	void runsEachPendingJobOnce() {
		long first = buy(Map.of(product, 1)).id();
		long second = buy(Map.of(product, 1)).id();

		worker.runDueJobs();
		worker.runDueJobs();

		verify(confirmationSender, times(1)).send(first);
		verify(confirmationSender, times(1)).send(second);
		assertThat(count("jobs WHERE status = 'DONE' AND attempts = 1")).isEqualTo(2);
	}

	@Test
	void failedJobIsRetriedLaterAndThenGivenUp() {
		buy(Map.of(product, 1));
		doThrow(new IllegalStateException("mail server down")).when(confirmationSender).send(anyLong());

		worker.runDueJobs();

		assertThat(count("jobs WHERE status = 'PENDING' AND attempts = 1 AND run_at > now()"
				+ " AND last_error LIKE '%mail server down%'"))
			.isOne();

		for (int attempt = 2; attempt <= 5; attempt++) {
			jdbc.sql("UPDATE jobs SET run_at = now()").update();
			worker.runDueJobs();
		}
		assertThat(count("jobs WHERE status = 'FAILED' AND attempts = 5")).isOne();
	}

	@Test
	void jobLeftRunningByADeadWorkerIsPickedUpAgain() {
		long order = buy(Map.of(product, 1)).id();
		ClaimedJob lost = claim();

		worker.runDueJobs();
		verify(confirmationSender, never()).send(anyLong());

		jdbc.sql("UPDATE jobs SET locked_at = now() - interval '6 minutes'").update();
		ClaimedJob reclaimed = claim();
		assertThat(reclaimed.attempt()).isEqualTo(2);

		jobs.markDone(lost);
		assertThat(count("jobs WHERE status = 'RUNNING'")).as("the old worker no longer owns the job").isOne();

		jdbc.sql("UPDATE jobs SET locked_at = now() - interval '6 minutes'").update();
		worker.runDueJobs();
		verify(confirmationSender).send(order);
		assertThat(count("jobs WHERE status = 'DONE'")).isOne();
	}

	@Test
	void jobWhoseWorkerDiedOnTheLastAttemptIsMarkedFailed() {
		buy(Map.of(product, 1));
		jdbc.sql("UPDATE jobs SET status = 'RUNNING', attempts = 5, locked_at = now() - interval '6 minutes'").update();

		worker.runDueJobs();

		verify(confirmationSender, never()).send(anyLong());
		assertThat(count("jobs WHERE status = 'FAILED'")).isOne();
	}

	@Test
	void parallelWorkersSkipEachOthersJobs() {
		buy(Map.of(product, 1));
		buy(Map.of(product, 1));

		transaction.executeWithoutResult(outer -> {
			ClaimedJob first = claim();
			TransactionTemplate other = new TransactionTemplate(transaction.getTransactionManager());
			other.setPropagationBehavior(TransactionTemplate.PROPAGATION_REQUIRES_NEW);
			other.setTimeout(5);
			ClaimedJob second = other.execute(status -> claim());
			assertThat(second.id()).isNotEqualTo(first.id());
		});
	}

	private ClaimedJob claim() {
		return jobs.claimNext(5, STUCK_AFTER).orElseThrow();
	}

}
