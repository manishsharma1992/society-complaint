package com.mycity.runwal.notification.application.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Remembers which WhatsApp message ids were already handed on, because Meta delivers at least once.
 * shortcut: one server per site, so memory is enough; a restart forgets (a re-delivery then is handled twice).
 */
public class SeenMessages {

    private final Clock clock;
    private final Duration keepFor;
    private final int cap;
    private final Map<String, Instant> seenAt = new LinkedHashMap<>(); // oldest first

    public SeenMessages(Clock clock, Duration keepFor, int cap) {
        this.clock = clock;
        this.keepFor = keepFor;
        this.cap = cap;
    }

    /** True the first time an id is offered (and notes it); false while it is remembered. A null id is never a repeat. */
    public synchronized boolean firstTime(String messageId) {
        if (messageId == null) {
            return true;
        }
        Instant now = clock.instant();
        for (Iterator<Instant> it = seenAt.values().iterator(); it.hasNext() && it.next().isBefore(now.minus(keepFor)); ) {
            it.remove();
        }
        if (seenAt.containsKey(messageId)) {
            return false;
        }
        seenAt.put(messageId, now);
        while (seenAt.size() > cap) {
            seenAt.remove(seenAt.keySet().iterator().next());
        }
        return true;
    }
}
