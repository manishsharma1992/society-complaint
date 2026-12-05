package com.mycity.runwal.notification.interfaces.rest;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.mycity.runwal.notification.application.port.WebhookSignature;
import com.mycity.runwal.notification.application.service.IncomingMessageService;
import com.mycity.runwal.notification.application.service.SeenMessages;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** No notification.whatsapp.verify-token configured: Meta's verification is always refused. */
@WebMvcTest(WhatsAppWebhookController.class)
class WhatsAppWebhookControllerWithoutTokenTest {

    @Autowired
    MockMvc mvc;
    @MockitoBean
    WebhookSignature signature;
    @MockitoBean
    IncomingMessageService messages;
    @MockitoBean
    SeenMessages seen;

    @Test
    void withoutAConfiguredTokenVerificationIsRefused() throws Exception {
        mvc.perform(get("/notification/whatsapp/webhook").param("hub.mode", "subscribe")
                        .param("hub.verify_token", "").param("hub.challenge", "12345"))
                .andExpect(status().isForbidden());
        mvc.perform(get("/notification/whatsapp/webhook").param("hub.mode", "subscribe")
                        .param("hub.verify_token", "anything").param("hub.challenge", "12345"))
                .andExpect(status().isForbidden());
    }
}
