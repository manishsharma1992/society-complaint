package com.mycity.runwal.identity.application.query;

/** Show {@code code}; the person taps {@code link} to send it on WhatsApp. Only this browser knows {@code requestId}. */
public record WhatsAppLoginStartedView(String requestId, String code, long expiresInSeconds, String link) {
}
