package com.mycity.runwal.identity.application.service;

import com.mycity.runwal.identity.domain.model.user.Trade;
import com.mycity.runwal.identity.domain.model.user.StaffTrade;
import com.mycity.runwal.identity.application.command.SetStaffTowersCommand;
import com.mycity.runwal.identity.application.command.SetTradeCommand;
import com.mycity.runwal.identity.domain.model.user.CommitteeTitle;
import com.mycity.runwal.identity.domain.model.user.CommitteeSeat;
import com.mycity.runwal.identity.application.query.StaffTowersView;
import com.mycity.runwal.identity.application.query.UserNameView;
import com.mycity.runwal.identity.application.command.SetCommitteeTitleCommand;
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
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.transaction.annotation.Transactional;

/**
 * The society admin gives and takes staff and tower admin roles; only the platform owner the society admin role.
 * Returns empty when there is no such user. Users with an existing login keep their old roles in the token until they log in again.
 */
@ApplicationService
public class RoleService {

    private final AppUserRepository users;
    private final CurrentUser currentUser;
    private final SocietyAdminCheck societyAdmin;
    private final DomainEventPublisher eventPublisher;
    private final Clock clock;

    public RoleService(AppUserRepository users, CurrentUser currentUser, DomainEventPublisher eventPublisher,
                       Clock clock) {
        this.users = users;
        this.currentUser = currentUser;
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

    /** Labels a resident as chairman, secretary, ... or takes the label away. It changes nothing they may do. */
    @Transactional
    public Optional<UserNameView> setCommitteeTitle(SetCommitteeTitleCommand command) {
        SocietyId societyId = new SocietyId(command.societyId());
        societyAdmin.require(societyId, "choose committee members");
        return users.findById(new UserId(command.userId())).map(user -> {
            if (command.title() == null) {
                user.leaveCommittee(societyId);
            } else {
                user.joinCommittee(new CommitteeSeat(societyId, CommitteeTitle.from(command.title())));
            }
            users.save(user);
            return UserNameView.of(user, societyId);
        });
    }

    /** Labels a staff member as plumber, electrician, ... or takes the label away. It changes nothing they may do. */
    @Transactional
    public Optional<UserNameView> setTrade(SetTradeCommand command) {
        SocietyId societyId = new SocietyId(command.societyId());
        societyAdmin.require(societyId, "say what staff do");
        return users.findById(new UserId(command.userId())).map(user -> {
            if (command.trade() == null) {
                user.giveUpTrade(societyId);
            } else {
                user.practise(new StaffTrade(societyId, Trade.from(command.trade())));
            }
            users.save(user);
            return UserNameView.of(user, societyId);
        });
    }

    /** Sets all the towers a staff member works in, in one go. Tower admins: only the towers they manage may change. */
    @Transactional
    public Optional<StaffTowersView> setStaffTowers(SetStaffTowersCommand command) {
        SocietyId societyId = new SocietyId(command.societyId());
        Set<TowerId> towers = command.towerIds().stream().map(TowerId::new).collect(Collectors.toSet());
        return users.findById(new UserId(command.userId())).map(user -> {
            AppUser admin = users.findById(currentUser.userId())
                    .filter(caller -> caller.mayMoveStaff(societyId, user.staffTowersIn(societyId), towers))
                    .orElseThrow(() -> new ActionNotAllowedException(
                            "You may only change the towers you manage"));
            user.workInTowers(societyId, towers, admin.id(), clock.instant());
            users.save(user);
            eventPublisher.publish(user.pullDomainEvents());
            return StaffTowersView.of(user, societyId);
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
