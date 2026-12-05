package com.mycity.runwal.identity.application.service;

/** Login by WhatsApp is not switched on for this site (no WhatsApp number configured). */
public class WhatsAppLoginUnavailableException extends RuntimeException {

    public WhatsAppLoginUnavailableException() {
        super("Login by WhatsApp is not available");
    }
}
