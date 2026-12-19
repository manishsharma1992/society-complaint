package com.mycity.runwal.notification.interfaces.rest;

import com.mycity.runwal.notification.application.port.WebhookSignature;
import com.mycity.runwal.notification.application.service.IncomingMessageService;
import com.mycity.runwal.notification.application.service.SeenMessages;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/** Meta's webhook: verifies it once (GET), then delivers each incoming WhatsApp message (POST). */
@RestController
@RequestMapping("/whatsapp/webhook")
class WhatsAppWebhookController {

    private static final Logger log = LoggerFactory.getLogger(WhatsAppWebhookController.class);
    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final WebhookSignature signature;
    private final IncomingMessageService messages;
    private final SeenMessages seen;
    private final String verifyToken;
    private final String phoneNumberId;

    WhatsAppWebhookController(WebhookSignature signature, IncomingMessageService messages, SeenMessages seen,
                              @Value("${notification.whatsapp.verify-token:}") String verifyToken,
                              @Value("${notification.whatsapp.phone-number-id:}") String phoneNumberId) {
        this.phoneNumberId = phoneNumberId;
        this.signature = signature;
        this.messages = messages;
        this.seen = seen;
        this.verifyToken = verifyToken;
    }

    @GetMapping
    ResponseEntity<String> verify(@RequestParam(name = "hub.mode", required = false) String mode,
                                  @RequestParam(name = "hub.verify_token", required = false) String token,
                                  @RequestParam(name = "hub.challenge", required = false) String challenge) {
        boolean genuine = "subscribe".equals(mode) && challenge != null && !verifyToken.isEmpty() && token != null
                && MessageDigest.isEqual(token.getBytes(StandardCharsets.UTF_8), verifyToken.getBytes(StandardCharsets.UTF_8));
        return genuine ? ResponseEntity.ok(challenge) : ResponseEntity.status(HttpStatus.FORBIDDEN).build();
    }

    /** Signature first, over the exact bytes; every genuine post gets 200 (Meta retries otherwise). */
    @PostMapping
    ResponseEntity<Void> receive(@RequestBody byte[] body,
                                 @RequestHeader(name = "X-Hub-Signature-256", required = false) String header) {
        if (!signature.isGenuine(body, header)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        try {
            Payload payload = JSON.readValue(body, Payload.class);
            for (Entry entry : orEmpty(payload.entry())) {
                for (Change change : orEmpty(entry.changes())) {
                    // only messages sent to our own number; without a configured number, none
                    if (change.value() == null || change.value().metadata() == null || phoneNumberId.isBlank()
                            || !phoneNumberId.equals(change.value().metadata().phoneNumberId())) {
                        continue;
                    }
                    for (Message m : orEmpty(change.value().messages())) {
                        if (m.from() == null || m.from().isBlank()) {
                            continue;
                        }
                        if ("text".equals(m.type()) && m.text() != null && m.text().body() != null) {
                            handOn(m, () -> messages.receive(m.from(), m.text().body()));
                        } else if (m.tappedValue() != null) {
                            handOn(m, () -> messages.receiveTap(m.from(), m.tappedValue()));
                        }
                    }
                }
            }
        } catch (JacksonException e) {
            // genuine but unreadable: nothing to do, and a retry would not help
        }
        return ResponseEntity.ok().build();
    }

    /** One bad message must not fail the post (Meta would resend all of it); log the class only, never the content. */
    private void handOn(Message m, Runnable handle) {
        if (!seen.firstTime(m.id())) {
            return;
        }
        try {
            handle.run();
        } catch (RuntimeException e) {
            log.warn("Incoming WhatsApp message was not handled: {}", e.getClass().getSimpleName());
        }
    }

    private static <T> List<T> orEmpty(List<T> list) {
        return list == null ? List.of() : list;
    }

    record Payload(List<Entry> entry) { }

    record Entry(List<Change> changes) { }

    record Change(Content value) { }

    record Content(Metadata metadata, List<Message> messages) { }

    record Metadata(@JsonProperty("phone_number_id") String phoneNumberId) { }

    record Message(String from, String id, String type, Text text, Button button, Interactive interactive) {

        /** The value of the button of ours they tapped: "button" under a template, "interactive" under a reply. */
        String tappedValue() {
            if ("button".equals(type) && button != null) {
                return button.payload();
            }
            return "interactive".equals(type) && interactive != null && interactive.buttonReply() != null
                    ? interactive.buttonReply().id() : null;
        }
    }

    record Button(String payload) { }

    record Interactive(@JsonProperty("button_reply") ButtonReply buttonReply) { }

    record ButtonReply(String id) { }

    record Text(String body) { }
}
