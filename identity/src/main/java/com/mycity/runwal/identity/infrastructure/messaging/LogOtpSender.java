package com.mycity.runwal.identity.infrastructure.messaging;

import com.mycity.runwal.identity.application.port.OtpSender;
import com.mycity.runwal.identity.domain.model.user.PhoneNumber;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Until WhatsApp login codes are switched on: writes the code to the server log, where an admin can read it out.
 */
public class LogOtpSender implements OtpSender {

    private static final Logger log = LoggerFactory.getLogger(LogOtpSender.class);

    @Override
    public void send(PhoneNumber phone, String code) {
        log.warn("OTP for {}: {} (WhatsApp login codes not switched on)", phone.masked(), code);
    }
}
