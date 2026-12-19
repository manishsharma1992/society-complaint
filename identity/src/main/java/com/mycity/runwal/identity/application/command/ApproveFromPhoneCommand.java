package com.mycity.runwal.identity.application.command;

/**
 * Approves a sign-up on behalf of whoever sent a WhatsApp message.
 *
 * @param phoneDigits the sender's number, digits only with the country code, as Meta vouches for it
 * @param flatId      the flat the sign-up was for, so an old message never approves a newer claim
 */
public record ApproveFromPhoneCommand(String phoneDigits, long societyId, long userId, long flatId) {
}
