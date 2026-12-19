package com.mycity.runwal.notification.interfaces.rest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.mycity.runwal.notification.application.port.WebhookSignature;
import com.mycity.runwal.notification.application.service.IncomingMessageService;
import com.mycity.runwal.notification.application.service.SeenMessages;
import java.time.Clock;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@WebMvcTest(WhatsAppWebhookController.class)
@Import(WhatsAppWebhookControllerTest.RealMemory.class)
@TestPropertySource(properties = {"notification.whatsapp.verify-token=verify-me",
        "notification.whatsapp.phone-number-id=123"})
class WhatsAppWebhookControllerTest {

    private static final String URL = "/notification/whatsapp/webhook";
    private static final String SIGNATURE = "X-Hub-Signature-256";

    @TestConfiguration
    static class RealMemory {
        @Bean
        SeenMessages seenMessages() {
            return new SeenMessages(Clock.systemUTC(), Duration.ofMinutes(10), 100);
        }
    }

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
    void aMessageForAnotherNumberIsSkipped() throws Exception {
        signedPost(TEXT.replace("\"phone_number_id\":\"123\"", "\"phone_number_id\":\"999\"")).andExpect(status().isOk());
        signedPost(TEXT.replace(",\"phone_number_id\":\"123\"", "").replace("wamid.X", "wamid.NOMETA"))
                .andExpect(status().isOk());
        verifyNoInteractions(messages);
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

    @Test
    void aFailingHandlerStillGets200SoMetaDoesNotResend() throws Exception {
        doThrow(new IllegalStateException("db timeout")).when(messages).receive(any(), any());

        signedPost(TEXT).andExpect(status().isOk());
    }

    private static String textWithId(String id) {
        return TEXT.replace("wamid.X", id);
    }

    private static final String TEXT_PART = """
            "type":"text",
                          "text":{"body":"Log me in to runwalltdfakepromises.com: K7P2-9XQM"}""";

    private static String tap(String id, String content) {
        String tap = TEXT.replace(TEXT_PART, content).replace("wamid.X", id);
        assertThat(tap).contains(content);
        return tap;
    }

    @Test
    void tapsUnderATemplateAndUnderAReplyAreHandedOnOnce() throws Exception {
        String template = tap("wamid.T1", "\"type\":\"button\",\"button\":{\"payload\":\"ask\",\"text\":\"Approve\"}");
        signedPost(template).andExpect(status().isOk());
        signedPost(template).andExpect(status().isOk());
        signedPost(tap("wamid.T2", "\"type\":\"interactive\",\"interactive\":{\"type\":\"button_reply\","
                + "\"button_reply\":{\"id\":\"yes\",\"title\":\"Yes\"}}")).andExpect(status().isOk());

        verify(messages, times(1)).receiveTap("919000000001", "ask");
        verify(messages, times(1)).receiveTap("919000000001", "yes");
        verifyNoMoreInteractions(messages);
    }

    @Test
    void aTapWithABadSignatureOrWithoutAValueDoesNothing() throws Exception {
        mvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).header(SIGNATURE, "sha256=bad")
                        .content(tap("wamid.T3", "\"type\":\"button\",\"button\":{\"payload\":\"ask\"}")))
                .andExpect(status().isForbidden());
        signedPost(tap("wamid.T4", "\"type\":\"button\"")).andExpect(status().isOk());
        signedPost(tap("wamid.T5", "\"type\":\"interactive\",\"interactive\":{\"type\":\"list_reply\"}"))
                .andExpect(status().isOk());

        verifyNoInteractions(messages);
    }

    @Test
    void theSameMessageIdDeliveredTwiceIsHandedOnOnce() throws Exception {
        signedPost(textWithId("wamid.A")).andExpect(status().isOk());
        signedPost(textWithId("wamid.A")).andExpect(status().isOk());

        verify(messages, times(1)).receive(any(), any());
    }

    @Test
    void twoDifferentMessageIdsAreBothHandedOn() throws Exception {
        signedPost(textWithId("wamid.B")).andExpect(status().isOk());
        signedPost(textWithId("wamid.C")).andExpect(status().isOk());

        verify(messages, times(2)).receive(any(), any());
    }
}
