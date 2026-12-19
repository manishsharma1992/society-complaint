package com.mycity.runwal.identity.application.query;

/** One sign-up, for this flat, if it still waits for a decision. */
public record WaitingSignUpQuery(long societyId, long userId, long flatId) {
}
