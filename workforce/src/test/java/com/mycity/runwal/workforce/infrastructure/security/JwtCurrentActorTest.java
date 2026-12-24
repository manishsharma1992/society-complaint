package com.mycity.runwal.workforce.infrastructure.security;

import static org.assertj.core.api.Assertions.assertThat;

import com.mycity.runwal.shared.id.SocietyId;
import com.mycity.runwal.shared.id.TowerId;
import com.mycity.runwal.workforce.domain.model.actor.Actor;
import com.mycity.runwal.workforce.domain.model.actor.ActorRole.Part;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;

class JwtCurrentActorTest {

    private static final SocietyId RUNWAL = new SocietyId(1);

    private static Actor withRoles(String... roles) {
        return JwtCurrentActor.toActor(Jwt.withTokenValue("t").header("alg", "HS256").subject("30")
                .claim("status", "ACTIVE").claim("roles", List.of(roles)).build());
    }

    @Test
    void theTokenSaysWhichTowersStaffWorkIn() {
        Actor guard = withRoles("STAFF:1:7", "STAFF:1:8", "TOWER_ADMIN:1:9", "STAFF:2:3", "UNKNOWN:1");

        assertThat(guard.staffTowers(RUNWAL)).containsExactlyInAnyOrder(new TowerId(7), new TowerId(8));
        assertThat(guard.has(Part.STAFF, RUNWAL)).isTrue();
        assertThat(guard.has(Part.TOWER_ADMIN, RUNWAL)).isTrue();
        assertThat(guard.has(Part.SOCIETY_ADMIN, RUNWAL)).isFalse();
    }

    @Test
    void staffWithoutATowerWorkInAllOfThem() {
        assertThat(withRoles("STAFF:1", "STAFF:1:7").staffTowers(RUNWAL)).isEmpty();
    }
}
