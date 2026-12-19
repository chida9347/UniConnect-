package com.uniconnect.security;

import java.time.Clock;
import java.util.HashMap;
import java.util.Map;

/** Bounded, per-instance fixed-window budget. Unknown clients are rejected when full. */
public final class RequestBudget {
    private record Window(long expiresAt, int count) {}
    private final Map<String, Window> windows = new HashMap<>();
    private final Clock clock;
    private final int maxKeys;
    private long nextCleanup;

    public RequestBudget(Clock clock, int maxKeys) {
        if (maxKeys < 1) throw new IllegalArgumentException("maxKeys must be positive");
        this.clock = clock;
        this.maxKeys = maxKeys;
    }

    /** Returns zero when admitted, otherwise seconds until a retry may succeed. */
    public synchronized long acquire(String key, int limit, long windowMs) {
        if (limit < 1 || windowMs < 1000) throw new IllegalArgumentException("Invalid budget");
        long now = clock.millis();
        if (now >= nextCleanup) {
            windows.entrySet().removeIf(entry -> entry.getValue().expiresAt() <= now);
            nextCleanup = now + 1000;
        }
        Window current = windows.get(key);
        if (current == null || current.expiresAt() <= now) {
            if (current == null && windows.size() >= maxKeys) return 1;
            windows.put(key, new Window(now + windowMs, 1));
            return 0;
        }
        if (current.count() >= limit) return Math.max(1, (current.expiresAt() - now + 999) / 1000);
        windows.put(key, new Window(current.expiresAt(), current.count() + 1));
        return 0;
    }
}
