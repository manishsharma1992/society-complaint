package com.mycity.runwal.integration;

import com.mycity.runwal.identity.application.service.RegistrationService;
import com.mycity.runwal.residency.application.query.FlatsOfMemberQuery;
import com.mycity.runwal.residency.application.service.ResidencyQueryService;
import com.mycity.runwal.residency.domain.event.FlatMemberRemoved;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * When someone is removed from their last flat in a society (Residency), ends their resident access (Identity).
 * Runs after the removal has committed, in its own transaction, like {@link ApprovedResidentLinker}.
 */
@Component
class MovedOutResidents {

    private static final Logger log = LoggerFactory.getLogger(MovedOutResidents.class);

    private final ResidencyQueryService residency;
    private final RegistrationService registrations;
    private final TransactionTemplate newTransaction;

    MovedOutResidents(ResidencyQueryService residency, RegistrationService registrations,
                      PlatformTransactionManager transactionManager) {
        this.residency = residency;
        this.registrations = registrations;
        this.newTransaction = new TransactionTemplate(transactionManager);
        this.newTransaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    @TransactionalEventListener
    void on(FlatMemberRemoved removed) {
        try {
            newTransaction.executeWithoutResult(status -> {
                if (!residency.livesInSociety(new FlatsOfMemberQuery(removed.societyId().value(), removed.userId().value()))) {
                    registrations.movedOut(removed.societyId(), removed.userId(), removed.removedBy());
                }
            });
        } catch (RuntimeException e) {
            log.error("User {} was removed from flat {} but keeps resident access: revoke their role by hand",
                    removed.userId().value(), removed.flatId().value(), e);
        }
    }
}
