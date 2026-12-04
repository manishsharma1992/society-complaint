package com.mycity.runwal.identity.application.service;

import com.mycity.runwal.identity.application.command.GrantRoleCommand;
import com.mycity.runwal.identity.application.command.RevokeRoleCommand;
import com.mycity.runwal.identity.application.port.CurrentUser;
import com.mycity.runwal.identity.application.port.DomainEventPublisher;
import com.mycity.runwal.identity.application.query.UserView;
import com.mycity.runwal.identity.domain.model.user.AppUser;
import com.mycity.runwal.identity.domain.model.user.AppUserRepository;
import com.mycity.runwal.identity.domain.model.user.Role;
import com.mycity.runwal.identity.domain.model.user.RoleAssignment;
import com.mycity.runwal.shared.ddd.annotation.ApplicationService;
import com.mycity.runwal.shared.id.SocietyId;
import com.mycity.runwal.shared.id.TowerId;
import com.mycity.runwal.shared.id.UserId;
import java.time.Clock;
import java.util.Optional;
import org.springframework.transaction.annotation.Transactional;

/**
 * The society admin gives and takes staff and tower admin roles; only the platform owner the society admin role.
 * Returns empty when there is no such user. Users with an existing login keep their old roles in the token until they log in again.
 */
@ApplicationService
public class RoleService {

    private final AppUserRepository users;
    private final SocietyAdminCheck societyAdmin;
    private final DomainEventPublisher eventPublisher;
    private final Clock clock;

    public RoleService(AppUserRepository users, CurrentUser currentUser, DomainEventPublisher eventPublisher,
                       Clock clock) {
        this.users = users;
        this.societyAdmin = new SocietyAdminCheck(users, currentUser);
        this.eventPublisher = eventPublisher;
        this.clock = clock;
    }

    @Transactional
    public Optional<UserView> grant(GrantRoleCommand command) {
        RoleAssignment role = assignment(command.role(), command.societyId(), command.towerId());
        AppUser admin = allowedTo(role, "grant");
        return users.findById(new UserId(command.userId())).map(user -> {
            user.grantRole(role, admin.id(), clock.instant());
            return saveAndPublish(user);
        });
    }

    @Transactional
    public Optional<UserView> revoke(RevokeRoleCommand command) {
        RoleAssignment role = assignment(command.role(), command.societyId(), command.towerId());
        AppUser admin = allowedTo(role, "revoke");
        return users.findById(new UserId(command.userId())).map(user -> {
            user.revokeRole(role, admin.id(), clock.instant());
            return saveAndPublish(user);
        });
    }

    /** The society admin role is the platform owner's to give and take; every other role the society admin's. */
    private AppUser allowedTo(RoleAssignment role, String verb) {
        return role.role() == Role.SOCIETY_ADMIN
                ? societyAdmin.requirePlatformOwner(verb + " the society admin role")
                : societyAdmin.require(role.societyId(), verb + " roles");
    }

    private static RoleAssignment assignment(String role, long societyId, Long towerId) {
        return new RoleAssignment(Role.from(role), new SocietyId(societyId),
                towerId == null ? null : new TowerId(towerId));
    }

    private UserView saveAndPublish(AppUser user) {
        users.save(user);
        eventPublisher.publish(user.pullDomainEvents());
        return UserView.of(user);
    }
}
