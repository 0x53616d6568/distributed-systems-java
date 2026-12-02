package com.nullaccess.game;

import jakarta.annotation.PreDestroy;
import org.springframework.stereotype.Component;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

@Component
public class ExecutorTurnScheduler implements TurnScheduler {

    private final ScheduledExecutorService executor;

    public ExecutorTurnScheduler() {
        AtomicInteger counter = new AtomicInteger();
        this.executor = Executors.newScheduledThreadPool(4, r -> {
            Thread t = new Thread(r, "nullaccess-timer-" + counter.incrementAndGet());
            t.setDaemon(true);
            return t;
        });
    }

    @Override
    public void schedule(Runnable task, long delayMillis) {
        ScheduledFuture<?> future = executor.schedule(() -> {
            try {
                task.run();
            } catch (RuntimeException ex) {
                org.slf4j.LoggerFactory.getLogger(ExecutorTurnScheduler.class)
                        .error("Scheduled game task failed", ex);
            }
        }, Math.max(0, delayMillis), TimeUnit.MILLISECONDS);
        // Keep a strong reference only until it runs; the executor owns the task.
        future.toString();
    }

    @PreDestroy
    @Override
    public void shutdown() {
        executor.shutdownNow();
    }
}
