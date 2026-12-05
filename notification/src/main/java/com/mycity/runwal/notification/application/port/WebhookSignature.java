package com.mycity.runwal.notification.application.port;

/** Checks that a webhook call really comes from Meta. */
public interface WebhookSignature {

    /** @param body the exact bytes received; @param header the X-Hub-Signature-256 value, may be null */
    boolean isGenuine(byte[] body, String header);
}
