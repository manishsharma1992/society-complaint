package com.mycity.runwal.workforce.domain.model.actor;

import com.mycity.runwal.shared.ddd.annotation.ValueObject;
import com.mycity.runwal.shared.id.SocietyId;
import com.mycity.runwal.shared.id.TowerId;
import com.mycity.runwal.shared.id.UserId;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * A logged-in user, in this context's terms (translated from the login token).
 *
 * @param active false while a self sign-up is not yet approved
 */
@ValueObject
public record Actor(UserId userId, boolean active, Set<ActorRole> roles) {

    public Actor {
        Objects.requireNonNull(userId, "userId");
        roles = Set.copyOf(roles);
    }

    public boolean has(ActorRole.Part part, SocietyId societyId) {
        return roles.stream().anyMatch(role -> role.part() == part && role.societyId().equals(societyId));
    }

    /** The towers they work in as staff; empty for all towers. */
    public Set<TowerId> staffTowers(SocietyId societyId) {
        List<ActorRole> jobs = roles.stream()
                .filter(role -> role.part() == ActorRole.Part.STAFF && role.societyId().equals(societyId)).toList();
        return jobs.stream().anyMatch(role -> role.towerId() == null) ? Set.of()
                : jobs.stream().map(ActorRole::towerId).collect(Collectors.toUnmodifiableSet());
    }
}
