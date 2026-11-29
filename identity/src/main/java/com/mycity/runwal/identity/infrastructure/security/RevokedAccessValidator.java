package com.mycity.runwal.identity.infrastructure.security;

import com.mycity.runwal.identity.domain.model.user.AppUser;
import com.mycity.runwal.identity.domain.model.user.UserStatus;
import com.mycity.runwal.shared.id.UserId;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;

/**
 * Refuses a login token that claims more than the user has now: a role revoked since it was issued, an ACTIVE status
 * or platform ownership the user no longer has. A token with less (issued before an approval or a new role) stays
 * valid, so the web app's renewal still picks up new rights without a new code.
 * shortcut: one user lookup per request; cache it briefly if request volume ever makes that matter.
 */
public class RevokedAccessValidator implements OAuth2TokenValidator<Jwt> {

    private static final OAuth2TokenValidatorResult REVOKED = OAuth2TokenValidatorResult.failure(
            new OAuth2Error("invalid_token", "Your access has changed, please log in again", null));

    private final Function<UserId, Optional<AppUser>> storedUser;

    public RevokedAccessValidator(Function<UserId, Optional<AppUser>> storedUser) {
        this.storedUser = storedUser;
    }

    @Override
    public OAuth2TokenValidatorResult validate(Jwt token) {
        return storedUser.apply(new UserId(Long.parseLong(token.getSubject())))
                .filter(user -> claimsNoMoreThan(token, user))
                .map(user -> OAuth2TokenValidatorResult.success())
                .orElse(REVOKED);
    }

    private static boolean claimsNoMoreThan(Jwt token, AppUser user) {
        List<String> roles = token.getClaimAsStringList("roles");
        return JwtAccessTokenIssuer.roles(user.roles()).containsAll(roles == null ? List.of() : roles)
                && (!"ACTIVE".equals(token.getClaimAsString("status")) || user.status() == UserStatus.ACTIVE)
                && (!Boolean.TRUE.equals(token.getClaimAsBoolean("platformOwner")) || user.isPlatformOwner());
    }
}
