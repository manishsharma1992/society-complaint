package com.mycity.runwal.identity.domain.model.user;

import com.mycity.runwal.identity.domain.exception.InvalidIdentityException;
import java.util.Arrays;

/** What a staff member does. A label beside their name; which complaints they get is Complaint Management's own setting. */
public enum Trade {
    PLUMBER,
    ELECTRICIAN,
    HOUSEKEEPING,
    /** Guards one tower, on the day shift. */
    TOWER_SECURITY_DAY,
    /** Guards one tower, on the night shift. */
    TOWER_SECURITY_NIGHT,
    COMMON_AREA_SECURITY,
    /** Looks after the common area garden. */
    GARDENER;

    public static Trade from(String name) {
        return Arrays.stream(values())
                .filter(trade -> trade.name().equals(name))
                .findFirst()
                .orElseThrow(() -> new InvalidIdentityException(
                        "Unknown trade '" + name + "'; expected one of " + Arrays.toString(values())));
    }
}
