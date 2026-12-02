package com.nullaccess.game;

public interface TurnScheduler {
    void schedule(Runnable task, long delayMillis);

    void shutdown();
}
