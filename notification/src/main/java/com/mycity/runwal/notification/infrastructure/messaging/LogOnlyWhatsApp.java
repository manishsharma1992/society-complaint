package com.mycity.runwal.notification.infrastructure.messaging;

import com.mycity.runwal.notification.application.port.WhatsApp;
import com.mycity.runwal.notification.domain.model.notice.Recipient;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Without WHATSAPP_ACCESS_TOKEN (local runs, tests): logs what would be sent, sends nothing. */
public class LogOnlyWhatsApp implements WhatsApp {

    private static final Logger log = LoggerFactory.getLogger(LogOnlyWhatsApp.class);

    @Override
    public void sendTemplate(Recipient to, String template, List<String> bodyParams, String buttonParam) {
        log.info("WhatsApp not configured; would send {} to a +{}****** number", template, to.phone().substring(0, 2));
    }

    @Override
    public void sendText(Recipient to, String text) {
        log.info("WhatsApp not configured; would send a text to a +{}****** number", to.phone().substring(0, 2));
    }
}
