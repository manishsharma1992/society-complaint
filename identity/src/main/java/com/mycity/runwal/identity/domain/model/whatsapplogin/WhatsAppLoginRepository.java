package com.mycity.runwal.identity.domain.model.whatsapplogin;

import com.mycity.runwal.shared.ddd.annotation.DomainRepository;
import java.time.Instant;
import java.util.Optional;

@DomainRepository
public interface WhatsAppLoginRepository {

    void save(WhatsAppLogin login);

    Optional<WhatsAppLogin> findByRequestId(String requestId);

    Optional<WhatsAppLogin> findByCode(LoginCode code);

    void remove(WhatsAppLogin login);

    /** Forgets every request that expired by {@code now}. */
    void removeExpired(Instant now);

    int count();

    int countFrom(String address);
}
