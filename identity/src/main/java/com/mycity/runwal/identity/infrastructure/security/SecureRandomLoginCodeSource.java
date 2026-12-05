package com.mycity.runwal.identity.infrastructure.security;

import com.mycity.runwal.identity.application.port.LoginCodeSource;
import com.mycity.runwal.identity.domain.model.whatsapplogin.LoginCode;
import java.security.SecureRandom;
import java.util.Base64;

public class SecureRandomLoginCodeSource implements LoginCodeSource {

    private final SecureRandom random = new SecureRandom();

    @Override
    public LoginCode newCode() {
        return LoginCode.generate(random);
    }

    @Override
    public String newRequestId() {
        byte[] bytes = new byte[24];
        random.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
