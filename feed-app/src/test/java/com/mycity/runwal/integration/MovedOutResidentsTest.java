package com.mycity.runwal.integration;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import com.mycity.runwal.identity.application.service.RegistrationService;
import com.mycity.runwal.residency.application.query.FlatsOfMemberQuery;
import com.mycity.runwal.residency.application.service.ResidencyQueryService;
import com.mycity.runwal.residency.domain.event.FlatMemberRemoved;
import com.mycity.runwal.shared.id.FlatId;
import com.mycity.runwal.shared.id.SocietyId;
import com.mycity.runwal.shared.id.UserId;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;

class MovedOutResidentsTest {

    private static final FlatMemberRemoved REMOVED = new FlatMemberRemoved(new FlatId(667), new SocietyId(1),
            new UserId(100), new UserId(1), Instant.parse("2026-12-23T08:00:00Z"));

    private final ResidencyQueryService residency = mock(ResidencyQueryService.class);
    private final RegistrationService registrations = mock(RegistrationService.class);
    private final PlatformTransactionManager transactions = mock(PlatformTransactionManager.class);
    private final MovedOutResidents movedOut = new MovedOutResidents(residency, registrations, transactions);

    @BeforeEach
    void transactionsWork() {
        given(transactions.getTransaction(any())).willReturn(new SimpleTransactionStatus());
    }

    @Test
    void leavingTheLastFlatEndsResidentAccess() {
        movedOut.on(REMOVED);

        verify(registrations).movedOut(new SocietyId(1), new UserId(100), new UserId(1));
    }

    @Test
    void someoneWithAnotherFlatStaysAResident() {
        given(residency.livesInSociety(new FlatsOfMemberQuery(1, 100))).willReturn(true);

        movedOut.on(REMOVED);

        verifyNoInteractions(registrations);
    }
}
