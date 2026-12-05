package com.mycity.runwal.identity.application.port;

import com.mycity.runwal.identity.domain.model.whatsapplogin.LoginCode;

/** Unpredictable login codes and request ids. */
public interface LoginCodeSource {

    LoginCode newCode();

    /** At least 128 random bits, URL-safe. */
    String newRequestId();
}
