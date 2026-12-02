package com.nullaccess.security;

import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Small in-memory sliding-window limiter for join attempts and WebSocket
 * message floods. It is intentionally not a distributed rate limiter: the game
 * is a single-process LAN host.
 */
@Component
public class RateLimiter {
    private final Map<String, Deque<Long>> hits = new ConcurrentHashMap<>();

    public boolean allow(String key, int max, Duration window) {
        long now = System.nanoTime();
        long cutoff = now - window.toNanos();
        Deque<Long> deque = hits.computeIfAbsent(key, k -> new ArrayDeque<>());
        synchronized (deque) {
            while (!deque.isEmpty() && deque.peekFirst() < cutoff) deque.pollFirst();
            if (deque.size() >= max) return false;
            deque.addLast(now);
            return true;
        }
    }

    public void reset(String key) {
        hits.remove(key);
    }
}
