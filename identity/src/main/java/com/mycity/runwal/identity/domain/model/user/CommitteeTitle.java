package com.mycity.runwal.identity.domain.model.user;

import com.mycity.runwal.identity.domain.exception.InvalidIdentityException;
import java.util.Arrays;

/** What a resident does on the society's committee. A label beside their name: unlike a {@link Role} it permits nothing. */
public enum CommitteeTitle {
    CHAIRMAN,
    SECRETARY,
    TREASURER,
    COMMITTEE_MEMBER;

    public static CommitteeTitle from(String name) {
        return Arrays.stream(values())
                .filter(title -> title.name().equals(name))
                .findFirst()
                .orElseThrow(() -> new InvalidIdentityException(
                        "Unknown committee title '" + name + "'; expected one of " + Arrays.toString(values())));
    }
}
