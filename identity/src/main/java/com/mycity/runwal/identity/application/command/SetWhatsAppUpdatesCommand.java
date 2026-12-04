package com.mycity.runwal.identity.application.command;

/** The logged-in user turns WhatsApp updates on or off; language is en, hi or mr (the app's current language). */
public record SetWhatsAppUpdatesCommand(boolean on, String language) {
}
