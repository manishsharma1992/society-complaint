package com.mycity.runwal.notification.infrastructure.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.util.HexFormat;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.Test;

class HmacWebhookSignatureTest {

    private static final byte[] BODY = "{\"a\":1}".getBytes(StandardCharsets.UTF_8);

    private static String sign(String secret, byte[] body) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        return "sha256=" + HexFormat.of().formatHex(mac.doFinal(body));
    }

    @Test
    void aSignatureOverTheBodyIsGenuine() throws Exception {
        assertThat(new HmacWebhookSignature("test-secret").isGenuine(BODY, sign("test-secret", BODY))).isTrue();
    }

    @Test
    void aWrongOrMissingSignatureIsNot() throws Exception {
        HmacWebhookSignature signature = new HmacWebhookSignature("test-secret");

        assertThat(signature.isGenuine(BODY, sign("other-secret", BODY))).isFalse();
        assertThat(signature.isGenuine(BODY, null)).isFalse();
        assertThat(signature.isGenuine(BODY, "")).isFalse();
        assertThat(signature.isGenuine(BODY, "sha256=")).isFalse();
        assertThat(signature.isGenuine(BODY, sign("test-secret", BODY).substring(7))).isFalse(); // no prefix
    }

    @Test
    void aSignatureOverAnotherBodyIsNot() throws Exception {
        String forOther = sign("test-secret", "{\"a\":2}".getBytes(StandardCharsets.UTF_8));

        assertThat(new HmacWebhookSignature("test-secret").isGenuine(BODY, forOther)).isFalse();
    }

    @Test
    void withoutASecretNothingIsGenuine() throws Exception {
        assertThat(new HmacWebhookSignature("").isGenuine(BODY, sign("test-secret", BODY))).isFalse();
    }
}
