package com.mycity.runwal.identity.application.command;

import java.util.List;

/** @param towerIds every tower the staff member works in from now on; empty means all towers */
public record SetStaffTowersCommand(long societyId, long userId, List<Long> towerIds) {
}
