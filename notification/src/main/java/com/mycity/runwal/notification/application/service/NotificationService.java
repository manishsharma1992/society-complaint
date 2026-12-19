package com.mycity.runwal.notification.application.service;

import com.mycity.runwal.notification.application.port.Recipients;
import com.mycity.runwal.notification.application.port.WhatsApp;
import com.mycity.runwal.notification.domain.model.notice.Notice;
import com.mycity.runwal.notification.domain.model.notice.NoticeKind;
import com.mycity.runwal.notification.domain.model.notice.Recipient;
import com.mycity.runwal.shared.ddd.annotation.ApplicationService;
import com.mycity.runwal.shared.id.UserId;
import java.util.List;

/** Tells people on WhatsApp: complaint updates to those who opted in, login codes, and alerts to a fixed list. */
@ApplicationService
public class NotificationService {

    private static final String LOGIN_CODE_TEMPLATE = "login_code";
    private static final String SIGN_UP_TEMPLATE = "signup_waiting";

    private final Recipients recipients;
    private final WhatsApp whatsApp;
    private final List<String> alertPhones;

    /**
     * @param alertPhones who gets {@link #alert}s, e.g. "+91 98765 43210"; set on the server only, and they agreed
     *                    by asking for it
     */
    public NotificationService(Recipients recipients, WhatsApp whatsApp, List<String> alertPhones) {
        this.recipients = recipients;
        this.whatsApp = whatsApp;
        this.alertPhones = alertPhones.stream().map(phone -> phone.replaceAll("[^0-9]", ""))
                .filter(phone -> !phone.isEmpty())
                .map(phone -> phone.length() == 10 ? "91" + phone : phone) // a bare mobile number is Indian
                .toList();
    }

    /** Sends nothing to a user who did not agree to WhatsApp updates. */
    public void tell(UserId user, Notice notice) {
        recipients.optedIn(user).ifPresent(to -> whatsApp.sendTemplate(to, notice.kind().template(), notice.params(),
                String.valueOf(notice.complaintId())));
    }

    /**
     * Tells someone who reviews sign-ups about a new one; sends nothing if they did not agree to WhatsApp updates.
     *
     * @param approveValue comes back when they tap Approve
     */
    public void tellOfSignUp(UserId reviewer, String name, String flat, String phone, String approveValue) {
        recipients.optedIn(reviewer).ifPresent(to -> whatsApp.sendTemplateWithReplyButton(to, SIGN_UP_TEMPLATE,
                List.of(Notice.onOneLine(name), flat, phone), approveValue));
    }

    /** @param phone e.g. +919876543210; the user asked for the code, so no opt-in is needed */
    public void sendLoginCode(String phone, String code) {
        whatsApp.sendTemplate(new Recipient(phone.replace("+", ""), "en"), LOGIN_CODE_TEMPLATE, List.of(code), code);
    }

    /** Sends a template without values or button to every alert phone, in English. */
    public void alert(NoticeKind kind) {
        alertPhones.forEach(phone -> whatsApp.sendTemplate(new Recipient(phone, "en"), kind.template(), List.of(), null));
    }
}
