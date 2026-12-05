package com.mycity.runwal.integration;

import com.mycity.runwal.notification.application.port.Recipients;
import com.mycity.runwal.notification.domain.model.notice.Recipient;
import com.mycity.runwal.shared.id.UserId;
import java.util.Optional;
import org.springframework.stereotype.Component;

/** Notification's Recipients port in the feed app: nobody gets personal updates here, only the alert phones. */
@Component
class FeedRecipients implements Recipients {

    @Override
    public Optional<Recipient> optedIn(UserId user) {
        return Optional.empty();
    }
}
