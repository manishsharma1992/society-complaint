package com.mycity.runwal.notification.application.service;

import com.mycity.runwal.notification.application.port.IncomingMessages;
import com.mycity.runwal.notification.application.port.WhatsApp;
import com.mycity.runwal.notification.domain.model.notice.Recipient;

/** Hands a received WhatsApp text to whoever understands it and sends back their reply, if any. */
public class IncomingMessageService {

    private final IncomingMessages incoming;
    private final WhatsApp whatsApp;

    public IncomingMessageService(IncomingMessages incoming, WhatsApp whatsApp) {
        this.incoming = incoming;
        this.whatsApp = whatsApp;
    }

    public void receive(String fromDigits, String text) {
        incoming.replyTo(fromDigits, text).ifPresent(reply -> whatsApp.sendText(new Recipient(fromDigits, "en"), reply));
    }
}
