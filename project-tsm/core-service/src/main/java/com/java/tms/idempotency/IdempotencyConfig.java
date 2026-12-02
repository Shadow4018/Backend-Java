package com.java.tms.idempotency;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/** Lab 10: binds and validates {@code app.idempotency.*} (see {@link IdempotencyProperties}). */
@Configuration
@EnableConfigurationProperties(IdempotencyProperties.class)
public class IdempotencyConfig {
}
