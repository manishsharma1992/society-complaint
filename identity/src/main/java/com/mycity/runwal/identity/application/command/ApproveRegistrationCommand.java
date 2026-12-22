package com.mycity.runwal.identity.application.command;

import java.util.List;

/**
 * Input to accept a pending registration. The deciding admin comes from the login token.
 *
 * @param staffTowerIds for a staff sign-up, the towers they work in (empty: all towers); null for a resident
 */
public record ApproveRegistrationCommand(long societyId, long userId, List<Long> staffTowerIds) {
}
