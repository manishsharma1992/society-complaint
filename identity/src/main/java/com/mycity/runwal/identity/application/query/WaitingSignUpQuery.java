package com.mycity.runwal.identity.application.query;

/** One sign-up, for this flat (null: a staff sign-up), if it still waits for a decision. */
public record WaitingSignUpQuery(long societyId, long userId, Long flatId) {
}
