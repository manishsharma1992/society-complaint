package com.mycity.runwal.identity.application.service;

/** {@code number}: the WhatsApp number people message, digits only (blank = off); {@code site}: its domain name. */
public record WhatsAppLoginSettings(String number, String site) {

    boolean enabled() {
        return number != null && !number.isBlank();
    }
}
