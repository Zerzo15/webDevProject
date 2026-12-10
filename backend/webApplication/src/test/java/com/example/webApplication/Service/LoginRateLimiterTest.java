package com.example.webApplication.Service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;

import org.junit.jupiter.api.Test;

import com.example.webApplication.Exception.TooManyRequestsException;

class LoginRateLimiterTest {

    private static final class MutableClock extends Clock {
        private Instant current;

        MutableClock(Instant initial) {
            this.current = initial;
        }

        void advanceSeconds(long seconds) {
            this.current = this.current.plusSeconds(seconds);
        }

        @Override
        public ZoneId getZone() {
            return ZoneId.of("UTC");
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return current;
        }
    }

    @Test
    void blocksAfterMaxFailuresWithinWindowAndReportsRetryAfter() {
        MutableClock clock = new MutableClock(Instant.parse("2026-12-10T00:00:00Z"));
        LoginRateLimiter limiter = new LoginRateLimiter(clock, 3, 60);
        String key = "127.0.0.1|user@welo.vn";

        limiter.recordFailure(key);
        clock.advanceSeconds(10);
        limiter.recordFailure(key);
        limiter.recordFailure(key);

        assertThatThrownBy(() -> limiter.checkAllowed(key))
            .isInstanceOf(TooManyRequestsException.class)
            .satisfies(ex -> assertThat(((TooManyRequestsException) ex).getRetryAfterSeconds()).isEqualTo(50L));
    }

    @Test
    void allowsAgainOnceOldestFailureExpiresFromWindow() {
        MutableClock clock = new MutableClock(Instant.parse("2026-12-10T00:00:00Z"));
        LoginRateLimiter limiter = new LoginRateLimiter(clock, 2, 60);
        String key = "127.0.0.1|user@welo.vn";

        limiter.recordFailure(key);
        clock.advanceSeconds(20);
        limiter.recordFailure(key);

        assertThatThrownBy(() -> limiter.checkAllowed(key))
            .isInstanceOf(TooManyRequestsException.class);

        clock.advanceSeconds(41);
        assertThatCode(() -> limiter.checkAllowed(key)).doesNotThrowAnyException();
    }

    @Test
    void recordSuccessClearsPreviousFailures() {
        MutableClock clock = new MutableClock(Instant.parse("2026-12-10T00:00:00Z"));
        LoginRateLimiter limiter = new LoginRateLimiter(clock, 2, 60);
        String key = "127.0.0.1|user@welo.vn";

        limiter.recordFailure(key);
        limiter.recordFailure(key);
        limiter.recordSuccess(key);

        assertThatCode(() -> limiter.checkAllowed(key)).doesNotThrowAnyException();
    }

    @Test
    void evictExpiredRemovesStaleKeys() {
        MutableClock clock = new MutableClock(Instant.parse("2026-12-10T00:00:00Z"));
        LoginRateLimiter limiter = new LoginRateLimiter(clock, 3, 60);

        limiter.recordFailure("127.0.0.1|a@welo.vn");
        limiter.recordFailure("127.0.0.1|b@welo.vn");
        assertThat(limiter.trackedKeyCount()).isEqualTo(2);

        clock.advanceSeconds(61);
        limiter.evictExpired();

        assertThat(limiter.trackedKeyCount()).isZero();
    }
}
