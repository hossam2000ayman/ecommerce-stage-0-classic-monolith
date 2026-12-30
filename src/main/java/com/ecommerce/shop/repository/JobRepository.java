package com.ecommerce.shop.repository;

import java.time.Duration;
import java.util.Optional;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Plain SQL rather than JPA: the queue depends on SKIP LOCKED and RETURNING. */
@Repository
public class JobRepository {

	/** {@code attempt} identifies this claim, so a worker that lost the job can't change it. */
	public record ClaimedJob(long id, long orderId, int attempt) {
	}

	private final JdbcClient jdbc;

	public JobRepository(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	public void enqueueOrderConfirmation(long orderId) {
		jdbc.sql("INSERT INTO jobs (type, order_id) VALUES ('SEND_ORDER_CONFIRMATION', :orderId)")
			.param("orderId", orderId)
			.update();
	}

	/**
	 * Takes one due job, or one whose worker disappeared. SKIP LOCKED makes parallel workers pass over
	 * a row another worker is claiming instead of queueing behind it.
	 */
	public Optional<ClaimedJob> claimNext(int maxAttempts, Duration stuckAfter) {
		return jdbc.sql("""
				UPDATE jobs
				SET status = 'RUNNING', locked_at = now(), attempts = attempts + 1
				WHERE id = (
				    SELECT id FROM jobs
				    WHERE attempts < :maxAttempts
				      AND ((status = 'PENDING' AND run_at <= now())
				        OR (status = 'RUNNING' AND locked_at < now() - :stuckMillis * interval '1 millisecond'))
				    ORDER BY run_at
				    LIMIT 1
				    FOR UPDATE SKIP LOCKED
				)
				RETURNING id, order_id, attempts
				""")
			.param("maxAttempts", maxAttempts)
			.param("stuckMillis", stuckAfter.toMillis())
			.query((rs, row) -> new ClaimedJob(rs.getLong("id"), rs.getLong("order_id"), rs.getInt("attempts")))
			.optional();
	}

	/** Jobs whose worker died on the last allowed attempt would otherwise stay RUNNING forever. */
	public int failExhausted(int maxAttempts, Duration stuckAfter) {
		return jdbc.sql("""
				UPDATE jobs
				SET status = 'FAILED', locked_at = NULL, last_error = 'Worker stopped during the last attempt'
				WHERE status = 'RUNNING' AND attempts >= :maxAttempts
				  AND locked_at < now() - :stuckMillis * interval '1 millisecond'
				""")
			.param("maxAttempts", maxAttempts)
			.param("stuckMillis", stuckAfter.toMillis())
			.update();
	}

	public void markDone(ClaimedJob job) {
		jdbc.sql("""
				UPDATE jobs SET status = 'DONE', locked_at = NULL, last_error = NULL
				WHERE id = :id AND status = 'RUNNING' AND attempts = :attempt
				""")
			.param("id", job.id())
			.param("attempt", job.attempt())
			.update();
	}

	public void markFailedAttempt(ClaimedJob job, String error, int maxAttempts, Duration retryDelay) {
		jdbc.sql("""
				UPDATE jobs
				SET status = CASE WHEN attempts >= :maxAttempts THEN 'FAILED' ELSE 'PENDING' END,
				    locked_at = NULL,
				    last_error = :error,
				    run_at = now() + :delayMillis * interval '1 millisecond'
				WHERE id = :id AND status = 'RUNNING' AND attempts = :attempt
				""")
			.param("maxAttempts", maxAttempts)
			.param("error", error)
			.param("delayMillis", retryDelay.toMillis())
			.param("id", job.id())
			.param("attempt", job.attempt())
			.update();
	}

}
