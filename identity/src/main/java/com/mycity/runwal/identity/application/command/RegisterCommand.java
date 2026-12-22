package com.mycity.runwal.identity.application.command;

/**
 * Input for the logged-in (verified) user to register as resident of a flat (occupancy OWNER or TENANT) or as staff
 * (occupancy STAFF, no flat).
 */
public record RegisterCommand(String name, long societyId, Long flatId, String occupancy) {
}
