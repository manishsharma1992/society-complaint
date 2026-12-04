package com.mycity.runwal.notification.application.port;

import com.mycity.runwal.notification.domain.model.notice.Recipient;
import java.util.List;

/** Sends an approved template message. Never throws: a failed send is logged, never the caller's problem. */
public interface WhatsApp {

    /**
     * @param bodyParams  the template's {{1}}, {{2}}, ... in order
     * @param buttonParam the dynamic end of the template's one button (a complaint id, or the login code)
     */
    void sendTemplate(Recipient to, String template, List<String> bodyParams, String buttonParam);
}
