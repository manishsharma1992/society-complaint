package com.mycity.runwal.identity.application.port;

import com.mycity.runwal.identity.domain.model.user.PhoneNumber;

/** Delivers a one-time code to a phone (WhatsApp once Meta has verified the business; the server log until then). */
public interface OtpSender {

    void send(PhoneNumber phone, String code);
}
