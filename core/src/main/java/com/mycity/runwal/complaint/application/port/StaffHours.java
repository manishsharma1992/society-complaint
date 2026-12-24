package com.mycity.runwal.complaint.application.port;

import com.mycity.runwal.complaint.application.query.HoursWorkedView;
import com.mycity.runwal.shared.id.SocietyId;
import com.mycity.runwal.shared.id.UserId;
import java.time.Instant;
import java.util.Map;

/** How long staff were on shift, kept in the Workforce context; only for the society's admins. */
public interface StaffHours {

    /** Who worked in [from, to), across the whole society. */
    Map<UserId, HoursWorkedView> workedBetween(SocietyId societyId, Instant from, Instant to);
}
