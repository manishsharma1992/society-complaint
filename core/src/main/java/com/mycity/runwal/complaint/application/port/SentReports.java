package com.mycity.runwal.complaint.application.port;

import com.mycity.runwal.shared.id.SocietyId;
import com.mycity.runwal.shared.id.TowerId;
import java.time.Instant;
import java.time.YearMonth;

/** Remembers which monthly report emails went out. */
public interface SentReports {

    boolean wasSent(SocietyId societyId, TowerId towerId, YearMonth month);

    void markSent(SocietyId societyId, TowerId towerId, YearMonth month, Instant at);
}
