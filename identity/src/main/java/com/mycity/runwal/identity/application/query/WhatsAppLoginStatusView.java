package com.mycity.runwal.identity.application.query;

/** {@code status} is PENDING, EXPIRED or LOGGED_IN; {@code session} is null unless LOGGED_IN. */
public record WhatsAppLoginStatusView(String status, SessionView session) {
}
