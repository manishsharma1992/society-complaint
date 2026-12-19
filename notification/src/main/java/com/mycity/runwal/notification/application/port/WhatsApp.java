package com.mycity.runwal.notification.application.port;

import com.mycity.runwal.notification.domain.model.notice.Recipient;
import com.mycity.runwal.notification.domain.model.notice.ReplyButton;
import java.util.List;

/** Sends an approved template message. Never throws: a failed send is logged, never the caller's problem. */
public interface WhatsApp {

    /**
     * @param bodyParams  the template's {{1}}, {{2}}, ... in order; empty when it has none
     * @param buttonParam the dynamic end of the template's one button (a complaint id, or the login code);
     *                    null when the template has no button or a static one
     */
    void sendTemplate(Recipient to, String template, List<String> bodyParams, String buttonParam);

    /**
     * A template whose first button sends a value back to us when tapped (any other button is static).
     *
     * @param buttonValue what comes back, see {@link IncomingMessages#replyToTap}
     */
    void sendTemplateWithReplyButton(Recipient to, String template, List<String> bodyParams, String buttonValue);

    /** A free-form text with one to three buttons; allowed only when {@link #sendText} is. */
    void sendButtons(Recipient to, String text, List<ReplyButton> buttons);

    /** A free-form text message; WhatsApp allows it only as an answer within 24 hours of the person's own message. */
    void sendText(Recipient to, String text);
}
