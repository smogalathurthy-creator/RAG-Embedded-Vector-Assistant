package com.portfolio.rag.security;

import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Brute-force protection: locks a username for {@link #LOCK_DURATION} after {@link #MAX_ATTEMPTS} consecutive
 * failures. In-memory (per instance); use a distributed cache when scaling out.
 */
@Service
public class LoginAttemptService {

    static final int MAX_ATTEMPTS = 5;
    static final Duration LOCK_DURATION = Duration.ofMinutes(15);

    private record Attempts(int failures, Instant lockedUntil) { }

    private final Map<String, Attempts> attempts = new ConcurrentHashMap<>();
    private final Clock clock;

    /** @param clock clock */
    public LoginAttemptService(Clock clock) {
        this.clock = clock;
    }

    /**
     * @param username username
     * @return true when the account is currently locked
     */
    public boolean isLocked(String username) {
        Attempts a = attempts.get(key(username));
        return a != null && a.lockedUntil() != null && a.lockedUntil().isAfter(clock.instant());
    }

    /** @param username username that failed authentication */
    public void loginFailed(String username) {
        attempts.compute(key(username), (k, current) -> {
            int failures = current == null || isExpiredLock(current) ? 1 : current.failures() + 1;
            Instant lockedUntil = failures >= MAX_ATTEMPTS ? clock.instant().plus(LOCK_DURATION) : null;
            return new Attempts(failures, lockedUntil);
        });
    }

    /** @param username username that authenticated successfully */
    public void loginSucceeded(String username) {
        attempts.remove(key(username));
    }

    private boolean isExpiredLock(Attempts a) {
        return a.lockedUntil() != null && !a.lockedUntil().isAfter(clock.instant());
    }

    private static String key(String username) {
        return username == null ? "" : username.trim().toLowerCase(Locale.ROOT);
    }
}
