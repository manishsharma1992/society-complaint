package com.mycity.runwal.identity.application.command;

/** A browser wants to log in by WhatsApp; {@code address} is the client's network address (for rate limiting). */
public record StartWhatsAppLoginCommand(String language, String address) {
}
