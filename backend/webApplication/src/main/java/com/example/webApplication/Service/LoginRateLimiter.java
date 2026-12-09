package com.example.webApplication.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import com.example.webApplication.Exception.TooManyRequestsException;

/**
 * In-memory sliding-window rate limiter for failed login attempts (TR-B8).
 */
@Service
public class LoginRateLimiter {

    static final int MAX_TRACKED_KEYS = 10_000;

    private final Clock clock;
    private final int maxAttempts;
    private final long windowSeconds;
    private final ConcurrentHashMap<String, Deque<Instant>> attempts = new ConcurrentHashMap<>();

    @Autowired
    public LoginRateLimiter(
            @Value("${app.security.login-rate-limit.max-attempts:5}") int maxAttempts,
            @Value("${app.security.login-rate-limit.window-seconds:900}") long windowSeconds) {
        this(Clock.systemUTC(), maxAttempts, windowSeconds);
    }

    LoginRateLimiter(Clock clock, int maxAttempts, long windowSeconds) {
        this.clock = clock;
        this.maxAttempts = Math.max(1, maxAttempts);
        this.windowSeconds = Math.max(1L, windowSeconds);
    }

    public void checkAllowed(String key) {
        if (key == null || key.isBlank()) {
            return;
        }
        Instant now = clock.instant();
        Instant cutoff = now.minusSeconds(windowSeconds);

        attempts.computeIfPresent(key, (k, timestamps) -> {
            synchronized (timestamps) {
                pruneExpired(timestamps, cutoff);
                if (timestamps.size() >= maxAttempts) {
                    Instant oldest = timestamps.peekFirst();
                    long retryAfter = oldest == null
                        ? windowSeconds
                        : Math.max(1L, Duration.between(now, oldest.plusSeconds(windowSeconds)).getSeconds());
                    throw new TooManyRequestsException(
                        "Too many failed login attempts. Please try again later.",
                        retryAfter
                    );
                }
                return timestamps.isEmpty() ? null : timestamps;
            }
        });
    }

    public void recordFailure(String key) {
        if (key == null || key.isBlank()) {
            return;
        }
        if (attempts.size() >= MAX_TRACKED_KEYS && !attempts.containsKey(key)) {
            evictExpired();
        }
        Instant now = clock.instant();
        Instant cutoff = now.minusSeconds(windowSeconds);

        attempts.compute(key, (k, existing) -> {
            Deque<Instant> timestamps = existing == null ? new ArrayDeque<>() : existing;
            synchronized (timestamps) {
                pruneExpired(timestamps, cutoff);
                timestamps.addLast(now);
            }
            return timestamps;
        });
    }

    public void recordSuccess(String key) {
        if (key == null || key.isBlank()) {
            return;
        }
        attempts.computeIfPresent(key, (k, timestamps) -> {
            synchronized (timestamps) {
                timestamps.clear();
            }
            return null;
        });
    }

    @Scheduled(fixedDelay = 300_000L)
    public void evictExpired() {
        Instant cutoff = clock.instant().minusSeconds(windowSeconds);
        for (String key : attempts.keySet()) {
            attempts.computeIfPresent(key, (k, timestamps) -> {
                synchronized (timestamps) {
                    pruneExpired(timestamps, cutoff);
                    return timestamps.isEmpty() ? null : timestamps;
                }
            });
        }
    }

    int trackedKeyCount() {
        return attempts.size();
    }

    private static void pruneExpired(Deque<Instant> timestamps, Instant cutoff) {
        while (!timestamps.isEmpty() && !timestamps.peekFirst().isAfter(cutoff)) {
            timestamps.pollFirst();
        }
    }
}
