package com.mycity.runwal.identity.infrastructure.persistence;

import com.mycity.runwal.identity.domain.model.whatsapplogin.LoginCode;
import com.mycity.runwal.identity.domain.model.whatsapplogin.WhatsAppLogin;
import com.mycity.runwal.identity.domain.model.whatsapplogin.WhatsAppLoginRepository;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

// shortcut: one server per site; persist if the site ever runs on two
@Component
class WhatsAppLoginRepositoryAdapter implements WhatsAppLoginRepository {

    private final Map<String, WhatsAppLogin> byRequestId = new ConcurrentHashMap<>();

    @Override
    public void save(WhatsAppLogin login) {
        byRequestId.put(login.requestId(), login);
    }

    @Override
    public Optional<WhatsAppLogin> findByRequestId(String requestId) {
        return Optional.ofNullable(byRequestId.get(requestId));
    }

    @Override
    public Optional<WhatsAppLogin> findByCode(LoginCode code) {
        return byRequestId.values().stream().filter(login -> login.code().equals(code)).findFirst();
    }

    @Override
    public void remove(WhatsAppLogin login) {
        byRequestId.remove(login.requestId());
    }

    @Override
    public void removeExpired(Instant now) {
        byRequestId.values().removeIf(login -> login.isExpired(now));
    }

    @Override
    public int count() {
        return byRequestId.size();
    }

    @Override
    public int countFrom(String address) {
        return (int) byRequestId.values().stream().filter(login -> login.address().equals(address)).count();
    }
}
