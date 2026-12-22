package com.mycity.runwal.integration;

import com.mycity.runwal.identity.application.query.ContactView;
import com.mycity.runwal.identity.application.service.RegistrationService;
import com.mycity.runwal.identity.application.service.UserDirectoryService;
import com.mycity.runwal.identity.domain.event.RegistrationSubmitted;
import com.mycity.runwal.identity.domain.model.user.FlatClaim;
import com.mycity.runwal.notification.application.service.NotificationService;
import com.mycity.runwal.residency.application.query.GetFlatQuery;
import com.mycity.runwal.residency.application.service.ResidencyQueryService;
import com.mycity.runwal.shared.id.UserId;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * A new sign-up becomes a WhatsApp message to everyone who reviews sign-ups; {@link SignUpApprovals} handles their
 * answer. Runs after the sign-up is committed, on another thread, so WhatsApp never slows or undoes it.
 */
@Component
class SignUpAlerts {

    private static final Logger log = LoggerFactory.getLogger(SignUpAlerts.class);

    private static final Map<String, String> STAFF = Map.of("en", "Staff", "hi", "स्टाफ़", "mr", "कर्मचारी");

    private final RegistrationService registrations;
    private final UserDirectoryService users;
    private final ResidencyQueryService residency;
    private final NotificationService notifications;

    SignUpAlerts(RegistrationService registrations, UserDirectoryService users, ResidencyQueryService residency,
                 NotificationService notifications) {
        this.registrations = registrations;
        this.users = users;
        this.residency = residency;
        this.notifications = notifications;
    }

    @Async
    @TransactionalEventListener(fallbackExecution = true)
    void on(RegistrationSubmitted event) {
        long societyId = event.claim().societyId().value();
        long flatId = event.claim() instanceof FlatClaim claim ? claim.flatId().value() : SignUpButton.STAFF;
        try {
            var person = users.contactOf(event.userId()).orElseThrow();
            String flat = flatId == SignUpButton.STAFF ? null
                    : residency.flatLabel(new GetFlatQuery(societyId, flatId)).orElseThrow();
            String approve = new SignUpButton(SignUpButton.Step.ASK, societyId, event.userId().value(), flatId).value();
            for (UserId reviewer : registrations.reviewers(event.claim().societyId())) {
                // the template's "Flat:" line says Staff instead, in the reviewer's language
                String flatOrStaff = flat != null ? flat
                        : STAFF.getOrDefault(users.contactOf(reviewer).map(ContactView::language).orElse("en"), "Staff");
                notifications.tellOfSignUp(reviewer, person.name(), flatOrStaff, person.phone(), approve);
            }
        } catch (RuntimeException e) {
            // the class only: a message could carry the person's name or number
            log.warn("Nobody was told on WhatsApp of sign-up {}: {}", event.userId().value(),
                    e.getClass().getSimpleName());
        }
    }
}
