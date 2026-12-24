package com.mycity.runwal.complaint.application.service;

import static com.mycity.runwal.complaint.application.service.TestActors.SOCIETY;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.mycity.runwal.complaint.application.command.SetReportMailboxCommand;
import com.mycity.runwal.complaint.application.port.ReportLabels;
import com.mycity.runwal.complaint.application.port.ReportMailboxes;
import com.mycity.runwal.complaint.application.query.ListReportMailboxesQuery;
import com.mycity.runwal.complaint.application.query.PersonLabelView;
import com.mycity.runwal.complaint.application.query.ReportMailboxView;
import com.mycity.runwal.complaint.domain.exception.InvalidComplaintException;
import com.mycity.runwal.complaint.domain.model.actor.Actor;
import com.mycity.runwal.complaint.domain.model.report.EmailAddress;
import com.mycity.runwal.complaint.domain.service.ComplaintAccessPolicy;
import com.mycity.runwal.shared.id.SocietyId;
import com.mycity.runwal.shared.id.TowerId;
import com.mycity.runwal.shared.id.UserId;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;

class ReportMailboxServiceTest {

    private final Map<Long, String> saved = new TreeMap<>();
    private final TestActors.Switchable caller = new TestActors.Switchable(TestActors.societyAdmin(1));
    private final ReportMailboxService service = new ReportMailboxService(new ReportMailboxes() {
        @Override
        public List<ReportMailboxView> all() {
            return saved.entrySet().stream().map(e -> new ReportMailboxView(1, e.getKey(), e.getValue())).toList();
        }

        @Override
        public List<ReportMailboxView> of(SocietyId societyId) {
            return all();
        }

        @Override
        public void save(SocietyId societyId, TowerId towerId, EmailAddress email, UserId by, Instant at) {
            saved.put(towerId.value(), email.value());
        }

        @Override
        public void remove(SocietyId societyId, TowerId towerId) {
            saved.remove(towerId.value());
        }
    }, new ReportLabels() {
        @Override
        public Map<UserId, PersonLabelView> people(SocietyId societyId, Collection<UserId> userIds) {
            return Map.of();
        }

        @Override
        public Optional<String> society(SocietyId societyId) {
            return Optional.of("Runwal MyCity");
        }

        @Override
        public Optional<String> tower(SocietyId societyId, TowerId towerId) {
            return Optional.of("Tower").filter(t -> towerId.value() <= 10);
        }
    }, new ComplaintAccessPolicy(), caller, Clock.fixed(Instant.parse("2026-12-24T12:00:00Z"), ZoneOffset.UTC));

    private List<ReportMailboxView> set(long towerId, String email) {
        return service.set(new SetReportMailboxCommand(SOCIETY.value(), towerId, email));
    }

    @Test
    void theSocietyAdminSetsChangesAndRemovesATowersAddress() {
        assertThat(set(7, "old@example.org")).containsExactly(new ReportMailboxView(1, 7, "old@example.org"));
        assertThat(set(7, " new@example.org ")).containsExactly(new ReportMailboxView(1, 7, "new@example.org"));
        assertThat(set(7, " ")).isEmpty();
        assertThat(set(7, null)).isEmpty();
    }

    @Test
    void nobodyElseSeesOrChangesTheAddresses() {
        for (Actor other : List.of(TestActors.towerAdmin(2, 7), TestActors.staff(30), TestActors.resident(10))) {
            caller.become(other);
            assertThatThrownBy(() -> service.list(new ListReportMailboxesQuery(SOCIETY.value())))
                    .isInstanceOf(ActionNotAllowedException.class);
            assertThatThrownBy(() -> set(7, "tower@example.org")).isInstanceOf(ActionNotAllowedException.class);
        }
        assertThat(saved).isEmpty();
    }

    @Test
    void aWrongAddressOrAnotherSocietysTowerIsRefused() {
        assertThatThrownBy(() -> set(7, "tower@")).isInstanceOf(InvalidComplaintException.class);
        assertThatThrownBy(() -> set(11, "tower@example.org")).isInstanceOf(InvalidComplaintException.class);
        assertThat(saved).isEmpty();
    }
}
