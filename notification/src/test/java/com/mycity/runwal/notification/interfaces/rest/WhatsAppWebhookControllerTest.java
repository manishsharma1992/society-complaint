package com.mycity.runwal.notification.interfaces.rest;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.mycity.runwal.notification.application.port.WebhookSignature;
import com.mycity.runwal.notification.application.service.IncomingMessageService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@WebMvcTest(WhatsAppWebhookController.class)
@TestPropertySource(properties = "notification.whatsapp.verify-token=verify-me")
class WhatsAppWebhookControllerTest {

    private static final String URL = "/notification/whatsapp/webhook";
    private static final String SIGNATURE = "X-Hub-Signature-256";

    @Autowired
    MockMvc mvc;
    @MockitoBean
    WebhookSignature signature;
    @MockitoBean
    IncomingMessageService messages;

    private static final String TEXT = """
            {"object":"whatsapp_business_account","entry":[{"id":"WABA","changes":[{"field":"messages","value":
            {"messaging_product":"whatsapp","metadata":{"display_phone_number":"15550001111","phone_number_id":"123"},
             "contacts":[{"profile":{"name":"Asha"},"wa_id":"919000000001"}],
             "messages":[{"from":"919000000001","id":"wamid.X","timestamp":"1733390000","type":"text",
                          "text":{"body":"Log me in to runwalltdfakepromises.com: K7P2-9XQM"}}]}}]}]}""";

    private ResultActions signedPost(String body) throws Exception {
        when(signature.isGenuine(any(), eq("sha256=ok"))).thenReturn(true);
        return mvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).header(SIGNATURE, "sha256=ok").content(body));
    }

    @Test
    void metaVerifiesTheWebhook() throws Exception {
        mvc.perform(get(URL).param("hub.mode", "subscribe").param("hub.verify_token", "verify-me")
                        .param("hub.challenge", "12345"))
                .andExpect(status().isOk()).andExpect(content().string("12345"));
        mvc.perform(get(URL).param("hub.mode", "subscribe").param("hub.verify_token", "wrong")
                        .param("hub.challenge", "12345"))
                .andExpect(status().isForbidden());
        mvc.perform(get(URL).param("hub.mode", "unsubscribe").param("hub.verify_token", "verify-me")
                        .param("hub.challenge", "12345"))
                .andExpect(status().isForbidden());
    }

    @Test
    void aSignedMessageIsHandedOn() throws Exception {
        signedPost(TEXT).andExpect(status().isOk());

        verify(messages).receive("919000000001", "Log me in to runwalltdfakepromises.com: K7P2-9XQM");
    }

    @Test
    void anUnsignedPostIsRefused() throws Exception {
        mvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content(TEXT)).andExpect(status().isForbidden());
        mvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).header(SIGNATURE, "sha256=bad").content(TEXT))
                .andExpect(status().isForbidden());

        verifyNoInteractions(messages);
    }

    @Test
    void statusUpdatesAreIgnored() throws Exception {
        signedPost("""
                {"object":"whatsapp_business_account","entry":[{"id":"WABA","changes":[{"field":"messages","value":
                {"messaging_product":"whatsapp","statuses":[{"id":"wamid.X","status":"delivered","recipient_id":"919000000001"}]}}]}]}""")
                .andExpect(status().isOk());

        verifyNoInteractions(messages);
    }

    @Test
    void nonTextMessagesAreIgnored() throws Exception {
        signedPost("""
                {"entry":[{"changes":[{"value":{"messages":[{"from":"919000000001","id":"wamid.X","type":"image",
                "image":{"id":"MEDIA","mime_type":"image/jpeg"}}]}}]}]}""").andExpect(status().isOk());

        verifyNoInteractions(messages);
    }

    @Test
    void aMessageWithoutAPhoneIsIgnored() throws Exception {
        signedPost("""
                {"entry":[{"changes":[{"value":{"messages":[{"from_user_id":"US.1","id":"wamid.X","type":"text",
                "text":{"body":"hello"}}]}}]}]}""").andExpect(status().isOk());

        verifyNoInteractions(messages);
    }

    @Test
    void aGenuineButUnreadableBodyIsStillAnswered() throws Exception {
        signedPost("not json").andExpect(status().isOk());

        verifyNoInteractions(messages);
    }
}
