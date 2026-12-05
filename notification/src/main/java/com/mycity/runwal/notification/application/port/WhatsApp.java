package com.mycity.runwal.notification.application.port;

import com.mycity.runwal.notification.domain.model.notice.Recipient;
import java.util.List;

/** Sends an approved template message. Never throws: a failed send is logged, never the caller's problem. */
public interface WhatsApp {

    /**
     * @param bodyParams  the template's {{1}}, {{2}}, ... in order; empty when it has none
     * @param buttonParam the dynamic end of the template's one button (a complaint id, or the login code);
     *                    null when the template has no button or a static one
     */
    void sendTemplate(Recipient to, String template, List<String> bodyParams, String buttonParam);

    /** A free-form text message; WhatsApp allows it only as an answer within 24 hours of the person's own message. */
    void sendText(Recipient to, String text);
}
