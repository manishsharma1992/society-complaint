package com.mycity.runwal.identity.application.command;

/** @param trade the name of a {@link com.mycity.runwal.identity.domain.model.user.Trade}; null takes the label away */
public record SetTradeCommand(long societyId, long userId, String trade) {
}
