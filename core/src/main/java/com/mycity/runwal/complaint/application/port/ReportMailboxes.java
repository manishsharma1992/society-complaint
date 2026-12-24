package com.mycity.runwal.complaint.application.port;

import com.mycity.runwal.complaint.application.query.ReportMailboxView;
import com.mycity.runwal.complaint.domain.model.report.EmailAddress;
import com.mycity.runwal.shared.id.SocietyId;
import com.mycity.runwal.shared.id.TowerId;
import com.mycity.runwal.shared.id.UserId;
import java.time.Instant;
import java.util.List;

/** Where each tower's monthly report goes; a tower without an address gets no email. */
public interface ReportMailboxes {

    /** Every society's, for the monthly job. */
    List<ReportMailboxView> all();

    List<ReportMailboxView> of(SocietyId societyId);

    /** Replaces the tower's address. */
    void save(SocietyId societyId, TowerId towerId, EmailAddress email, UserId by, Instant at);

    void remove(SocietyId societyId, TowerId towerId);
}
