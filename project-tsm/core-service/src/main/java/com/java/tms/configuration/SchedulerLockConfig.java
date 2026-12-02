package com.java.tms.configuration;

import net.javacrumbs.shedlock.core.LockProvider;
import net.javacrumbs.shedlock.provider.jdbctemplate.JdbcTemplateLockProvider;
import net.javacrumbs.shedlock.spring.annotation.EnableSchedulerLock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.EnableScheduling;

import javax.sql.DataSource;

/**
 * Lab 10, task 3: switches on {@code @Scheduled} and ShedLock, and tells ShedLock to keep its locks in the DATABASE
 * (table {@code shedlock}, created by Liquibase) - the one thing two instances of the service share.
 *
 * <p>{@code usingDbTime()}: the lock times are taken from the database server's clock, not from each instance's
 * own clock, so a difference between the clocks of the instances can not break the lock.
 * {@code defaultLockAtMostFor} is only a safety net for a method without its own value.
 */
@Configuration
@EnableScheduling
@EnableSchedulerLock(defaultLockAtMostFor = "PT10M")
public class SchedulerLockConfig {

    @Bean
    public LockProvider lockProvider(DataSource dataSource) {
        return new JdbcTemplateLockProvider(JdbcTemplateLockProvider.Configuration.builder()
                .withJdbcTemplate(new JdbcTemplate(dataSource))
                .usingDbTime()
                .build());
    }
}
