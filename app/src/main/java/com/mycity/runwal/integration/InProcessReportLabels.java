package com.mycity.runwal.integration;

import com.mycity.runwal.complaint.application.port.ReportLabels;
import com.mycity.runwal.complaint.application.query.PersonLabelView;
import com.mycity.runwal.identity.application.query.UserNameView;
import com.mycity.runwal.identity.application.query.UserNamesQuery;
import com.mycity.runwal.identity.application.service.UserDirectoryService;
import com.mycity.runwal.residency.application.query.GetSocietyQuery;
import com.mycity.runwal.residency.application.query.ListTowersQuery;
import com.mycity.runwal.residency.application.query.SocietyView;
import com.mycity.runwal.residency.application.service.ResidencyQueryService;
import com.mycity.runwal.shared.id.SocietyId;
import com.mycity.runwal.shared.id.TowerId;
import com.mycity.runwal.shared.id.UserId;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Component;

/**
 * Names for Complaint Management's printed report: people from Identity, the society and its towers
 * from Residency. The report checks its caller.
 */
@Component
class InProcessReportLabels implements ReportLabels {

    private final UserDirectoryService users;
    private final ResidencyQueryService residency;

    InProcessReportLabels(UserDirectoryService users, ResidencyQueryService residency) {
        this.users = users;
        this.residency = residency;
    }

    @Override
    public Map<UserId, PersonLabelView> people(SocietyId societyId, Collection<UserId> userIds) {
        List<Long> ids = userIds.stream().map(UserId::value).distinct().toList();
        Map<UserId, PersonLabelView> people = new HashMap<>();
        for (int i = 0; i < ids.size(); i += UserNamesQuery.MAX_IDS) {
            List<Long> some = ids.subList(i, Math.min(i + UserNamesQuery.MAX_IDS, ids.size()));
            for (UserNameView user : users.namesOf(new UserNamesQuery(societyId.value(), some))) {
                people.put(new UserId(user.id()), new PersonLabelView(user.name(), user.trade(),
                        user.societyAdmin() || user.towerAdmin()));
            }
        }
        return people;
    }

    @Override
    public Optional<String> society(SocietyId societyId) {
        return residency.society(new GetSocietyQuery(societyId.value())).map(SocietyView::name);
    }

    @Override
    public Optional<String> tower(SocietyId societyId, TowerId towerId) {
        return residency.towers(new ListTowersQuery(societyId.value())).stream()
                .filter(tower -> tower.id() == towerId.value()).findFirst()
                .map(tower -> tower.code() + " " + tower.name());
    }
}
