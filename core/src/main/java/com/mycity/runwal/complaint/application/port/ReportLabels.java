package com.mycity.runwal.complaint.application.port;

import com.mycity.runwal.complaint.application.query.PersonLabelView;
import com.mycity.runwal.shared.id.SocietyId;
import com.mycity.runwal.shared.id.TowerId;
import com.mycity.runwal.shared.id.UserId;
import java.util.Collection;
import java.util.Map;
import java.util.Optional;

/** What a printed report calls people and places, which Identity and Residency own. */
public interface ReportLabels {

    /** The society's people among these; whoever has left the society is missing. */
    Map<UserId, PersonLabelView> people(SocietyId societyId, Collection<UserId> userIds);

    Optional<String> society(SocietyId societyId);

    /** e.g. "B2 Radiant" */
    Optional<String> tower(SocietyId societyId, TowerId towerId);
}
