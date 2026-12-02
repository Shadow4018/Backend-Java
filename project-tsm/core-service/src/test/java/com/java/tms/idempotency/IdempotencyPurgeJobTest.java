package com.java.tms.idempotency;

import net.javacrumbs.shedlock.core.LockConfiguration;
import net.javacrumbs.shedlock.core.LockProvider;
import net.javacrumbs.shedlock.core.SimpleLock;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Lab 10, task 3: the scheduled method and its database lock. The lock table is the real one (created by Liquibase),
 * so what is proved here is exactly what two running instances rely on.
 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class IdempotencyPurgeJobTest {

    @Autowired
    private IdempotencyPurgeJob job;
    @Autowired
    private IdempotencyStore store;
    @Autowired
    private LockProvider lockProvider;

    @Test
    void theMethodIsScheduled_andGuardedByAShedLockNamedLock() throws NoSuchMethodException {
        var method = IdempotencyPurgeJob.class.getMethod("purgeExpiredKeys");

        assertThat(method.getAnnotation(Scheduled.class)).isNotNull();
        assertThat(method.getAnnotation(SchedulerLock.class).name()).isEqualTo("idempotencyPurge");
    }

    @Test
    void theDatabaseLockAdmitsOnlyOneHolder_untilItIsReleased() {
        LockConfiguration lock = new LockConfiguration(Instant.now(), "lab10-test-lock",
                Duration.ofMinutes(1), Duration.ZERO);

        Optional<SimpleLock> instanceA = lockProvider.lock(lock);
        Optional<SimpleLock> instanceB = lockProvider.lock(lock); // "the other instance" at the same moment

        assertThat(instanceA).isPresent();
        assertThat(instanceB).isEmpty();

        instanceA.orElseThrow().unlock();
        assertThat(lockProvider.lock(lock)).isPresent(); // free again
    }

    @Test
    void purge_removesExpiredKeysOnly_andARunInsideTheLockedWindowIsSkipped() throws Exception {
        store.tryClaim("alice", "expired-1", "h", Instant.now().minus(Duration.ofDays(3)));
        store.tryClaim("alice", "fresh-1", "h", Instant.now());

        job.purgeExpiredKeys(); // the lock is free: the method runs

        assertThat(store.find("alice", "expired-1")).isEmpty();
        assertThat(store.find("alice", "fresh-1")).isPresent();

        store.tryClaim("alice", "expired-2", "h", Instant.now().minus(Duration.ofDays(3)));
        job.purgeExpiredKeys(); // lock-at-least-for (1 minute) still holds the lock: ShedLock skips this run

        assertThat(store.find("alice", "expired-2")).isPresent();
    }
}
