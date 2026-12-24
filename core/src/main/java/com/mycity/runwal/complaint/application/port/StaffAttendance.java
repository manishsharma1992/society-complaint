package com.mycity.runwal.complaint.application.port;

import com.mycity.runwal.complaint.application.query.ShiftWorkedView;
import com.mycity.runwal.shared.id.SocietyId;
import com.mycity.runwal.shared.id.TowerId;
import com.mycity.runwal.shared.id.UserId;
import java.time.Instant;
import java.util.List;
import java.util.Set;

/** Every shift staff worked, kept in the Workforce context; only for the society's admins. */
public interface StaffAttendance {

    /** Shifts in [from, to) across the whole society, oldest first. */
    List<ShiftWorkedView> shiftsBetween(SocietyId societyId, Instant from, Instant to);

    /**
     * Who had a shift in [from, to), also when they have left since.
     *
     * @param towerId only those who worked for this tower at the time; null for the whole society
     */
    Set<UserId> staffWhoWorked(SocietyId societyId, TowerId towerId, Instant from, Instant to);
}
