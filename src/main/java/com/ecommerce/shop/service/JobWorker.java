package com.ecommerce.shop.service;

import java.util.Optional;

import com.ecommerce.shop.repository.JobRepository;
import com.ecommerce.shop.repository.JobRepository.ClaimedJob;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Not {@code @Transactional} on purpose: claiming, running and finishing a job are separate short
 * transactions, so no lock is held while the slow work runs.
 */
@Component
public class JobWorker {

	private static final Logger log = LoggerFactory.getLogger(JobWorker.class);

	private final JobRepository jobs;

	private final ConfirmationSender confirmationSender;

	private final JobProperties properties;

	public JobWorker(JobRepository jobs, ConfirmationSender confirmationSender, JobProperties properties) {
		this.jobs = jobs;
		this.confirmationSender = confirmationSender;
		this.properties = properties;
	}

	@Scheduled(fixedDelayString = "${shop.jobs.poll-delay:1s}")
	public void runDueJobs() {
		int abandoned = jobs.failExhausted(properties.maxAttempts(), properties.stuckAfter());
		if (abandoned > 0) {
			log.error("{} job(s) failed: the worker stopped during the last attempt", abandoned);
		}
		Optional<ClaimedJob> job = claimNext();
		while (job.isPresent()) {
			run(job.get());
			job = claimNext();
		}
	}

	private Optional<ClaimedJob> claimNext() {
		return jobs.claimNext(properties.maxAttempts(), properties.stuckAfter());
	}

	private void run(ClaimedJob job) {
		try {
			confirmationSender.send(job.orderId());
		}
		catch (RuntimeException ex) {
			log.warn("Job {} failed on attempt {}", job.id(), job.attempt(), ex);
			jobs.markFailedAttempt(job, ex.toString(), properties.maxAttempts(), properties.retryDelay());
			return;
		}
		jobs.markDone(job);
	}

}
