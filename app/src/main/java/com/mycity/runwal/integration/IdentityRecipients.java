package com.mycity.runwal.integration;

import com.mycity.runwal.identity.application.service.UserDirectoryService;
import com.mycity.runwal.notification.application.port.Recipients;
import com.mycity.runwal.notification.domain.model.notice.Recipient;
import com.mycity.runwal.shared.id.UserId;
import java.util.Optional;
import org.springframework.stereotype.Component;

/** Notification's Recipients port, answered by Identity: only users who agreed to WhatsApp updates. */
@Component
class IdentityRecipients implements Recipients {

    private final UserDirectoryService users;

    IdentityRecipients(UserDirectoryService users) {
        this.users = users;
    }

    @Override
    public Optional<Recipient> optedIn(UserId user) {
        return users.contactOf(user)
                .filter(contact -> contact.whatsappUpdates())
                .map(contact -> new Recipient(contact.phone().replace("+", ""), contact.language()));
    }
}
