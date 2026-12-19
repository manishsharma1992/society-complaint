package com.mycity.runwal.notification.infrastructure.client;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.mycity.runwal.notification.domain.model.notice.Recipient;
import com.mycity.runwal.notification.domain.model.notice.ReplyButton;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class CloudApiWhatsAppClientTest {

    private static final String MESSAGES_URL = "https://graph.example/v23.0/1544419168744348/messages";
    private static final Recipient ASHA = new Recipient("919876543210", "mr");

    private final RestClient.Builder builder = RestClient.builder();
    private final MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    private final CloudApiWhatsAppClient client = new CloudApiWhatsAppClient(builder, "https://graph.example/v23.0",
            "1544419168744348", "secret-token");

    @Test
    void sendsTheTemplateWithBodyValuesAndTheButtonSuffix() {
        server.expect(requestTo(MESSAGES_URL))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", "Bearer secret-token"))
                .andExpect(content().json("""
                        {"messaging_product": "whatsapp", "to": "919876543210", "type": "template",
                         "template": {"name": "complaint_resolved", "language": {"code": "mr"},
                           "components": [
                             {"type": "body", "parameters": [{"type": "text", "text": "Leaking tap"}]},
                             {"type": "button", "sub_type": "url", "index": "0",
                              "parameters": [{"type": "text", "text": "42"}]}]}}""", JsonCompareMode.STRICT))
                .andRespond(withSuccess());

        client.sendTemplate(ASHA, "complaint_resolved", List.of("Leaking tap"), "42");

        server.verify();
    }

    @Test
    void sendsATemplateWhoseButtonAnswersUs() {
        server.expect(requestTo(MESSAGES_URL))
                .andExpect(content().json("""
                        {"messaging_product": "whatsapp", "to": "919876543210", "type": "template",
                         "template": {"name": "signup_waiting", "language": {"code": "mr"},
                           "components": [
                             {"type": "body", "parameters": [{"type": "text", "text": "Ravi"}]},
                             {"type": "button", "sub_type": "quick_reply", "index": "0",
                              "parameters": [{"type": "payload", "payload": "signup:ask:1:100:667"}]}]}}""",
                        JsonCompareMode.STRICT))
                .andRespond(withSuccess());

        client.sendTemplateWithReplyButton(ASHA, "signup_waiting", List.of("Ravi"), "signup:ask:1:100:667");

        server.verify();
    }

    @Test
    void sendsATextWithButtons() {
        server.expect(requestTo(MESSAGES_URL))
                .andExpect(content().json("""
                        {"messaging_product": "whatsapp", "to": "919876543210", "type": "interactive",
                         "interactive": {"type": "button", "body": {"text": "Sure?"},
                           "action": {"buttons": [
                             {"type": "reply", "reply": {"id": "yes", "title": "Yes, approve"}},
                             {"type": "reply", "reply": {"id": "no", "title": "Cancel"}}]}}}""",
                        JsonCompareMode.STRICT))
                .andRespond(withSuccess());

        client.sendButtons(ASHA, "Sure?", List.of(new ReplyButton("yes", "Yes, approve"), new ReplyButton("no", "Cancel")));

        server.verify();
    }

    @Test
    void aTemplateWithoutValuesOrButtonSendsNoComponents() {
        server.expect(requestTo(MESSAGES_URL))
                .andExpect(content().json("""
                        {"messaging_product": "whatsapp", "to": "919000000001", "type": "template",
                         "template": {"name": "feed_post_waiting", "language": {"code": "en"}}}""",
                        JsonCompareMode.STRICT))
                .andRespond(withSuccess());

        client.sendTemplate(new Recipient("919000000001", "en"), "feed_post_waiting", List.of(), null);

        server.verify();
    }

    @Test
    void anExpiredTokenIsLoggedNotThrown() {
        server.expect(requestTo(MESSAGES_URL)).andRespond(withStatus(HttpStatus.UNAUTHORIZED));

        assertThatCode(() -> client.sendTemplate(ASHA, "complaint_resolved", List.of("Leak"), "42"))
                .doesNotThrowAnyException();
    }

    @Test
    void aStalledMetaGivesUpQuicklyInsteadOfHoldingTheThread() throws IOException {
        HttpServer stalled = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        stalled.createContext("/", exchange -> {
            try {
                Thread.sleep(5_000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            exchange.close();
        });
        stalled.start();
        try {
            CloudApiWhatsAppClient slow = new CloudApiWhatsAppClient(
                    "http://127.0.0.1:" + stalled.getAddress().getPort(), "1544419168744348", "secret-token",
                    Duration.ofMillis(300));

            assertTimeoutPreemptively(Duration.ofSeconds(2),
                    () -> slow.sendTemplate(ASHA, "complaint_resolved", List.of("Leak"), "42"));
        } finally {
            stalled.stop(0);
        }
    }

    @Test
    void metaBeingUnreachableIsLoggedNotThrown() {
        server.expect(requestTo(MESSAGES_URL)).andRespond(withException(new IOException("connection reset")));

        assertThatCode(() -> client.sendTemplate(ASHA, "complaint_resolved", List.of("Leak"), "42"))
                .doesNotThrowAnyException();
    }

    @Test
    void sendsAFreeFormText() {
        server.expect(requestTo(MESSAGES_URL))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", "Bearer secret-token"))
                .andExpect(content().json("""
                        {"messaging_product": "whatsapp", "to": "919000000001", "type": "text",
                         "text": {"body": "Hi"}}""", JsonCompareMode.STRICT))
                .andRespond(withSuccess());

        client.sendText(new Recipient("919000000001", "en"), "Hi");

        server.verify();
    }

    @Test
    void aFailedTextIsLoggedNotThrown() {
        server.expect(requestTo(MESSAGES_URL)).andRespond(withStatus(HttpStatus.UNAUTHORIZED));

        assertThatCode(() -> client.sendText(new Recipient("919000000001", "en"), "Hi")).doesNotThrowAnyException();
    }
}
