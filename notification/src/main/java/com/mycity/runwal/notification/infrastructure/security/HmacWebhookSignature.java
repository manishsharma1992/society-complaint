package com.mycity.runwal.notification.infrastructure.security;

import com.mycity.runwal.notification.application.port.WebhookSignature;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.HexFormat;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/** Meta signs the raw body with the app secret: "sha256=" + hex HMAC-SHA256. No secret configured: nothing is genuine. */
public class HmacWebhookSignature implements WebhookSignature {

    private static final String PREFIX = "sha256=";

    private final byte[] secret;

    public HmacWebhookSignature(String appSecret) {
        this.secret = appSecret.getBytes(StandardCharsets.UTF_8);
    }

    @Override
    public boolean isGenuine(byte[] body, String header) {
        if (secret.length == 0 || header == null || !header.startsWith(PREFIX)) {
            return false;
        }
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret, "HmacSHA256"));
            byte[] expected = HexFormat.of().formatHex(mac.doFinal(body)).getBytes(StandardCharsets.UTF_8);
            byte[] given = header.substring(PREFIX.length()).getBytes(StandardCharsets.UTF_8);
            return MessageDigest.isEqual(expected, given);
        } catch (GeneralSecurityException e) {
            return false;
        }
    }
}
