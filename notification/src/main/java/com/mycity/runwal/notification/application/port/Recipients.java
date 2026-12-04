package com.mycity.runwal.notification.application.port;

import com.mycity.runwal.notification.domain.model.notice.Recipient;
import com.mycity.runwal.shared.id.UserId;
import java.util.Optional;

/** Where to reach a user, only if they agreed to WhatsApp updates (Identity answers, in-process). */
public interface Recipients {

    Optional<Recipient> optedIn(UserId user);
}
