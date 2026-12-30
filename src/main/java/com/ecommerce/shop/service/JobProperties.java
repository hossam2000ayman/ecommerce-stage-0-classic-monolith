package com.ecommerce.shop.service;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * @param stuckAfter a RUNNING job older than this is treated as abandoned, so it must be longer than
 * the slowest job
 */
@ConfigurationProperties("shop.jobs")
public record JobProperties(@DefaultValue("5") int maxAttempts, @DefaultValue("5m") Duration stuckAfter,
		@DefaultValue("30s") Duration retryDelay) {
}
