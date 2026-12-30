package com.ecommerce.shop;

import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Can be switched off so tests can run the worker by hand. */
@Configuration(proxyBeanMethods = false)
@EnableScheduling
@ConditionalOnBooleanProperty(name = "shop.jobs.enabled", matchIfMissing = true)
class SchedulingConfiguration {
}
