package com.java.tms.idempotency;

import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.lang.management.ManagementFactory;
import java.time.Duration;
import java.time.Instant;

/**
 * Lab 10, task 3: THE scheduled method. It removes the stored idempotency responses that are older than
 * {@code app.idempotency.ttl}.
 *
 * <p>With two instances of the service both would fire at the same moment; {@link SchedulerLock} makes them
 * compete for ONE row of the {@code shedlock} table - the instance that inserts/updates it runs the method, the other
 * silently skips this tick. {@code lockAtMostFor} frees the lock if the owner dies mid-run;
 * {@code lockAtLeastFor} keeps it for a while even after a quick run, so a second instance with a slightly
 * different clock can not run the same tick again. The values come from application.yml.
 */
@Slf4j
@Component
public class IdempotencyPurgeJob {

    private final IdempotencyStore store;
    private final IdempotencyProperties properties;
    private final Duration demoDelay;
    private final String instance;

    public IdempotencyPurgeJob(IdempotencyStore store, IdempotencyProperties properties,
                               @Value("${app.idempotency.purge.demo-delay}") Duration demoDelay,
                               @Value("${server.port}") int port) {
        this.store = store;
        this.properties = properties;
        this.demoDelay = demoDelay;
        // pid@host + port: tells two running instances apart in the log
        this.instance = ManagementFactory.getRuntimeMXBean().getName() + ", port " + port;
    }

    @Scheduled(cron = "${app.idempotency.purge.cron}")
    @SchedulerLock(name = "idempotencyPurge",
            lockAtMostFor = "${app.idempotency.purge.lock-at-most-for}",
            lockAtLeastFor = "${app.idempotency.purge.lock-at-least-for}")
    public void purgeExpiredKeys() throws InterruptedException {
        log.info("[shedlock] idempotency purge STARTED on instance [{}]", instance);
        if (!demoDelay.isZero()) {
            // only for the two-instance demonstration: a run that lasts long enough to see the other one wait
            Thread.sleep(demoDelay.toMillis());
        }
        int removed = store.deleteOlderThan(Instant.now().minus(properties.getTtl()));
        log.info("[shedlock] idempotency purge FINISHED on instance [{}]: {} expired key(s) removed", instance, removed);
    }
}
