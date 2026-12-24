package com.mycity.runwal.identity.application.command;

/** @param trade PLUMBER, ELECTRICIAN, HOUSEKEEPING or SECURITY; null takes the label away */
public record SetTradeCommand(long societyId, long userId, String trade) {
}
