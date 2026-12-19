package com.mycity.runwal.notification.infrastructure.client;

import com.mycity.runwal.notification.application.port.WhatsApp;
import com.mycity.runwal.notification.domain.model.notice.Recipient;
import com.mycity.runwal.notification.domain.model.notice.ReplyButton;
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
        sendTemplate(to, template, bodyParams, buttonParam == null ? null
                : Map.of("type", "button", "sub_type", "url", "index", "0", "parameters", List.of(text(buttonParam))));
    }

    @Override
    public void sendTemplateWithReplyButton(Recipient to, String template, List<String> bodyParams,
                                            String buttonValue) {
        sendTemplate(to, template, bodyParams, Map.of("type", "button", "sub_type", "quick_reply", "index", "0",
                "parameters", List.of(Map.of("type", "payload", "payload", buttonValue))));
    }

    private void sendTemplate(Recipient to, String template, List<String> bodyParams, Map<String, Object> button) {
        List<Map<String, Object>> components = new ArrayList<>();
        if (!bodyParams.isEmpty()) {
            components.add(Map.of("type", "body",
                    "parameters", bodyParams.stream().map(CloudApiWhatsAppClient::text).toList()));
        }
        if (button != null) {
            components.add(button);
        }
        Map<String, Object> templateBody = new LinkedHashMap<>();
        templateBody.put("name", template);
        templateBody.put("language", Map.of("code", to.language()));
        if (!components.isEmpty()) {
            templateBody.put("components", components); // Meta refuses empty component lists
        }
        send(to, "template", templateBody, template);
    }

    @Override
    public void sendButtons(Recipient to, String text, List<ReplyButton> buttons) {
        send(to, "interactive", Map.of(
                "type", "button",
                "body", Map.of("text", text),
                "action", Map.of("buttons", buttons.stream().map(button -> Map.of("type", "reply",
                        "reply", Map.of("id", button.value(), "title", button.title()))).toList())), "buttons");
    }

    @Override
    public void sendText(Recipient to, String text) {
        send(to, "text", Map.of("body", text), "text");
    }

    private void send(Recipient to, String type, Map<String, Object> content, String nameInLog) {
        Map<String, Object> body = Map.of(
                "messaging_product", "whatsapp",
                "to", to.phone(),
                "type", type,
                type, content);
        try {
            restClient.post().uri("/{phoneNumberId}/messages", phoneNumberId)
                    .contentType(MediaType.APPLICATION_JSON).body(body).retrieve().toBodilessEntity();
        } catch (RestClientException e) {
            log.warn("WhatsApp {} to {} was not sent: {}", nameInLog, masked(to.phone()), e.getMessage());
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
