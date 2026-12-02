package com.nullaccess.support;

import com.nullaccess.game.TurnScheduler;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * A scheduler that never runs in the background. Tests pull tasks explicitly,
 * which makes every phase transition in the match engine deterministic.
 */
public final class ManualTurnScheduler implements TurnScheduler {

    private record Task(Runnable runnable, long delayMillis) {
    }

    private final List<Task> queue = new ArrayList<>();
    private final MutableClock clock;
    private boolean advanceClock;

    public ManualTurnScheduler(MutableClock clock) {
        this.clock = clock;
        this.advanceClock = true;
    }

    /** When false, running a task does not move the clock forward. */
    public void setAdvanceClock(boolean advanceClock) {
        this.advanceClock = advanceClock;
    }

    @Override
    public void schedule(Runnable task, long delayMillis) {
        queue.add(new Task(task, Math.max(0, delayMillis)));
    }

    public int pending() {
        return queue.size();
    }

    public long nextDelayMillis() {
        return queue.isEmpty() ? -1 : queue.get(0).delayMillis();
    }

    /** Runs the oldest scheduled task, advancing the clock by its delay. */
    public boolean runNext() {
        if (queue.isEmpty()) return false;
        Task task = queue.remove(0);
        if (advanceClock) clock.advance(Duration.ofMillis(task.delayMillis));
        task.runnable.run();
        return true;
    }

    /** Runs tasks in order until the queue empties or {@code max} tasks ran. */
    public int runAll(int max) {
        int ran = 0;
        while (ran < max && runNext()) ran++;
        return ran;
    }

    public void clear() {
        queue.clear();
    }

    @Override
    public void shutdown() {
        queue.clear();
    }
}
