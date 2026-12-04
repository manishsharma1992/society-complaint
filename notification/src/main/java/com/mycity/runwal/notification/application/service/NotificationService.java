package com.mycity.runwal.notification.application.service;

import com.mycity.runwal.notification.application.port.Recipients;
import com.mycity.runwal.notification.application.port.WhatsApp;
import com.mycity.runwal.notification.domain.model.notice.Notice;
import com.mycity.runwal.notification.domain.model.notice.Recipient;
import com.mycity.runwal.shared.ddd.annotation.ApplicationService;
import com.mycity.runwal.shared.id.UserId;
import java.util.List;

/** Tells people on WhatsApp: complaint updates to those who opted in, and login codes. */
@ApplicationService
public class NotificationService {

    private static final String LOGIN_CODE_TEMPLATE = "login_code";

    private final Recipients recipients;
    private final WhatsApp whatsApp;

    public NotificationService(Recipients recipients, WhatsApp whatsApp) {
        this.recipients = recipients;
        this.whatsApp = whatsApp;
    }

    /** Sends nothing to a user who did not agree to WhatsApp updates. */
    public void tell(UserId user, Notice notice) {
        recipients.optedIn(user).ifPresent(to -> whatsApp.sendTemplate(to, notice.kind().template(), notice.params(),
                String.valueOf(notice.complaintId())));
    }

    /** @param phone e.g. +919876543210; the user asked for the code, so no opt-in is needed */
    public void sendLoginCode(String phone, String code) {
        whatsApp.sendTemplate(new Recipient(phone.replace("+", ""), "en"), LOGIN_CODE_TEMPLATE, List.of(code), code);
    }
}
