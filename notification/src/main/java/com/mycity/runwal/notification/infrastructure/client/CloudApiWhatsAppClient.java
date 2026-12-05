package com.mycity.runwal.notification.infrastructure.client;

import com.mycity.runwal.notification.application.port.WhatsApp;
import com.mycity.runwal.notification.domain.model.notice.Recipient;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Sends approved template messages through Meta's WhatsApp Cloud API. One attempt; a failure is logged (masked
 * phone, never the token or the values) and never reaches the caller.
 * shortcut: no retry or outbox, add one if sends are lost in practice.
 */
public class CloudApiWhatsAppClient implements WhatsApp {

    private static final Logger log = LoggerFactory.getLogger(CloudApiWhatsAppClient.class);

    private static final String GRAPH_API = "https://graph.facebook.com/v23.0";

    private final RestClient restClient;
    private final String phoneNumberId;

    /** A stalled Meta must not hold a login request or the small async pool for long. */
    private static final Duration TIMEOUT = Duration.ofSeconds(10);

    public CloudApiWhatsAppClient(String phoneNumberId, String accessToken) {
        this(GRAPH_API, phoneNumberId, accessToken, TIMEOUT);
    }

    CloudApiWhatsAppClient(String baseUrl, String phoneNumberId, String accessToken, Duration timeout) {
        this(RestClient.builder().requestFactory(timingOutAfter(timeout)), baseUrl, phoneNumberId, accessToken);
    }

    CloudApiWhatsAppClient(RestClient.Builder builder, String baseUrl, String phoneNumberId, String accessToken) {
        this.restClient = builder.baseUrl(baseUrl).defaultHeader("Authorization", "Bearer " + accessToken).build();
        this.phoneNumberId = phoneNumberId;
    }

    @Override
    public void sendTemplate(Recipient to, String template, List<String> bodyParams, String buttonParam) {
        List<Map<String, Object>> components = new ArrayList<>();
        if (!bodyParams.isEmpty()) {
            components.add(Map.of("type", "body",
                    "parameters", bodyParams.stream().map(CloudApiWhatsAppClient::text).toList()));
        }
        if (buttonParam != null) {
            components.add(Map.of("type", "button", "sub_type", "url", "index", "0",
                    "parameters", List.of(text(buttonParam))));
        }
        Map<String, Object> templateBody = new LinkedHashMap<>();
        templateBody.put("name", template);
        templateBody.put("language", Map.of("code", to.language()));
        if (!components.isEmpty()) {
            templateBody.put("components", components); // Meta refuses empty component lists
        }
        Map<String, Object> body = Map.of(
                "messaging_product", "whatsapp",
                "to", to.phone(),
                "type", "template",
                "template", templateBody);
        try {
            restClient.post().uri("/{phoneNumberId}/messages", phoneNumberId)
                    .contentType(MediaType.APPLICATION_JSON).body(body).retrieve().toBodilessEntity();
        } catch (RestClientException e) {
            log.warn("WhatsApp {} to {} was not sent: {}", template, masked(to.phone()), e.getMessage());
        }
    }

    @Override
    public void sendText(Recipient to, String text) {
        Map<String, Object> body = Map.of(
                "messaging_product", "whatsapp",
                "to", to.phone(),
                "type", "text",
                "text", Map.of("body", text));
        try {
            restClient.post().uri("/{phoneNumberId}/messages", phoneNumberId)
                    .contentType(MediaType.APPLICATION_JSON).body(body).retrieve().toBodilessEntity();
        } catch (RestClientException e) {
            log.warn("WhatsApp text to {} was not sent: {}", masked(to.phone()), e.getMessage());
        }
    }

    private static JdkClientHttpRequestFactory timingOutAfter(Duration timeout) {
        JdkClientHttpRequestFactory factory =
                new JdkClientHttpRequestFactory(HttpClient.newBuilder().connectTimeout(timeout).build());
        factory.setReadTimeout(timeout);
        return factory;
    }

    private static Map<String, String> text(String value) {
        return Map.of("type", "text", "text", value);
    }

    static String masked(String phone) {
        return phone.substring(0, 2) + "******" + phone.substring(phone.length() - 4);
    }
}
