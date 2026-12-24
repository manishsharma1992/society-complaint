package com.mycity.runwal.identity.application.query;

/** Someone who manages this tower; a person who manages two towers appears twice. */
public record TowerAdminView(long towerId, UserNameView user) {
}
