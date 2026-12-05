package com.mycity.runwal.notification.application.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class SeenMessagesTest {

    private Instant now = Instant.parse("2026-12-05T10:00:00Z");
    private final Clock clock = new Clock() {
        public java.time.ZoneId getZone() { return ZoneOffset.UTC; }
        public Clock withZone(java.time.ZoneId zone) { return this; }
        public Instant instant() { return now; }
    };

    @Test
    void anIdIsNewOnlyOnce() {
        SeenMessages seen = new SeenMessages(clock, Duration.ofMinutes(10), 100);

        assertThat(seen.firstTime("a")).isTrue();
        assertThat(seen.firstTime("a")).isFalse();
        assertThat(seen.firstTime("b")).isTrue();
    }

    @Test
    void anIdIsForgottenAfterTheKeepTime() {
        SeenMessages seen = new SeenMessages(clock, Duration.ofMinutes(10), 100);
        seen.firstTime("a");
        now = now.plus(Duration.ofMinutes(11));

        assertThat(seen.firstTime("a")).isTrue();
    }

    @Test
    void theOldestIdIsDroppedBeyondTheCap() {
        SeenMessages seen = new SeenMessages(clock, Duration.ofMinutes(10), 2);
        seen.firstTime("a");
        seen.firstTime("b");
        seen.firstTime("c");

        assertThat(seen.firstTime("a")).isTrue();
        assertThat(seen.firstTime("c")).isFalse();
    }

    @Test
    void aMissingIdIsNeverARepeat() {
        SeenMessages seen = new SeenMessages(clock, Duration.ofMinutes(10), 2);

        assertThat(seen.firstTime(null)).isTrue();
        assertThat(seen.firstTime(null)).isTrue();
    }
}
