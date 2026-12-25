package com.portfolio.rag.security;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

class LoginAttemptServiceTest {

    private static class MutableClock extends Clock {
        Instant now = Instant.parse("2026-01-01T00:00:00Z");
        @Override public ZoneOffset getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(java.time.ZoneId zone) { return this; }
        @Override public Instant instant() { return now; }
    }

    @Test
    void locksAfterMaxFailuresAndUnlocksAfterDuration() {
        MutableClock clock = new MutableClock();
        LoginAttemptService service = new LoginAttemptService(clock);
        for (int i = 0; i < LoginAttemptService.MAX_ATTEMPTS - 1; i++) {
            service.loginFailed("Admin");
        }
        assertThat(service.isLocked("admin")).isFalse();
        service.loginFailed("admin");
        assertThat(service.isLocked("ADMIN")).isTrue();

        clock.now = clock.now.plus(LoginAttemptService.LOCK_DURATION).plusSeconds(1);
        assertThat(service.isLocked("admin")).isFalse();
    }

    @Test
    void successResetsCounter() {
        LoginAttemptService service = new LoginAttemptService(new MutableClock());
        for (int i = 0; i < LoginAttemptService.MAX_ATTEMPTS - 1; i++) {
            service.loginFailed("u");
        }
        service.loginSucceeded("u");
        service.loginFailed("u");
        assertThat(service.isLocked("u")).isFalse();
    }
}
