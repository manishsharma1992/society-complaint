package com.mycity.runwal.identity.application.query;

/**
 * Everyone with this role in the society, e.g. the staff a complaint can be assigned to.
 *
 * @param name only the {@link #MAX_FOUND} people whose name comes closest to this; null for everyone
 */
public record UsersWithRoleQuery(long societyId, String role, String name) {

    public static final int MAX_FOUND = 10;
}
