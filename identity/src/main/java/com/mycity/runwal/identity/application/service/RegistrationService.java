package com.mycity.runwal.identity.application.service;

import com.mycity.runwal.identity.application.command.ApproveFromPhoneCommand;
import com.mycity.runwal.identity.application.command.ApproveRegistrationCommand;
import com.mycity.runwal.identity.application.command.RegisterCommand;
import com.mycity.runwal.identity.application.command.SetWhatsAppUpdatesCommand;
import com.mycity.runwal.identity.application.command.RejectRegistrationCommand;
import com.mycity.runwal.identity.application.port.CurrentUser;
import com.mycity.runwal.identity.application.port.DomainEventPublisher;
import com.mycity.runwal.identity.application.port.FlatDirectory;
import com.mycity.runwal.identity.application.query.ContactView;
import com.mycity.runwal.identity.application.query.ListPendingRegistrationsQuery;
import com.mycity.runwal.identity.application.query.UserView;
import com.mycity.runwal.identity.application.query.WaitingSignUpQuery;
import com.mycity.runwal.identity.domain.exception.InvalidIdentityException;
import com.mycity.runwal.identity.domain.model.user.AppUser;
import com.mycity.runwal.identity.domain.model.user.AppUserRepository;
import com.mycity.runwal.identity.domain.model.user.FlatClaim;
import com.mycity.runwal.identity.domain.model.user.SignUpClaim;
import com.mycity.runwal.identity.domain.model.user.StaffClaim;
import com.mycity.runwal.identity.domain.model.user.Language;
import com.mycity.runwal.identity.domain.model.user.Occupancy;
import com.mycity.runwal.identity.domain.model.user.PhoneNumber;
import com.mycity.runwal.identity.domain.model.user.Role;
import com.mycity.runwal.identity.domain.model.user.UserStatus;
import com.mycity.runwal.shared.ddd.annotation.ApplicationService;
import com.mycity.runwal.shared.id.FlatId;
import com.mycity.runwal.shared.id.SocietyId;
import com.mycity.runwal.shared.id.TowerId;
import com.mycity.runwal.shared.id.UserId;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.transaction.annotation.Transactional;

/**
 * Self sign-up: the logged-in (verified) user registers for a flat, the society admin or the
 * platform owner approves or rejects, in the app or (approving only) by answering a WhatsApp message.
 * Approval publishes RegistrationApproved, which links the user to the flat in Residency.
 * Approve/reject return empty when the user has no registration in that society.
 */
@ApplicationService
public class RegistrationService {

    private final AppUserRepository users;
    private final FlatDirectory flatDirectory;
    private final CurrentUser currentUser;
    private final SocietyAdminCheck societyAdmin;
    private final DomainEventPublisher eventPublisher;
    private final Clock clock;

    public RegistrationService(AppUserRepository users, FlatDirectory flatDirectory, CurrentUser currentUser,
                               DomainEventPublisher eventPublisher, Clock clock) {
        this.users = users;
        this.flatDirectory = flatDirectory;
        this.currentUser = currentUser;
        this.societyAdmin = new SocietyAdminCheck(users, currentUser);
        this.eventPublisher = eventPublisher;
        this.clock = clock;
    }

    /** The logged-in user. */
    @Transactional(readOnly = true)
    public Optional<UserView> me() {
        return users.findById(currentUser.userId()).map(UserView::of);
    }

    /** The logged-in user turns WhatsApp updates on (recording when: their consent) or off. */
    @Transactional
    public Optional<UserView> setWhatsAppUpdates(SetWhatsAppUpdatesCommand command) {
        Language language = Language.from(command.language());
        return users.findById(currentUser.userId()).map(user -> {
            if (command.on()) {
                user.turnOnWhatsAppUpdates(language, clock.instant());
            } else {
                user.turnOffWhatsAppUpdates(clock.instant());
            }
            users.save(user);
            return UserView.of(user);
        });
    }

    @Transactional(readOnly = true)
    public List<UserView> pending(ListPendingRegistrationsQuery query) {
        SocietyId societyId = new SocietyId(query.societyId());
        societyAdmin.requireReviewer(societyId, "see pending registrations");
        return users.findPendingRegistrations(societyId).stream().map(UserView::of).toList();
    }

    @Transactional
    public Optional<UserView> register(RegisterCommand command) {
        SignUpClaim claim = claimOf(command);
        return users.findById(currentUser.userId()).map(user -> {
            requireRoom(claim);
            user.register(command.name(), claim, clock.instant());
            return saveAndPublish(user);
        });
    }

    @Transactional
    public Optional<UserView> approve(ApproveRegistrationCommand command) {
        AppUser admin = societyAdmin.requireReviewer(new SocietyId(command.societyId()), "approve registrations");
        return decide(command.societyId(), command.userId(), (user, now) -> {
            if (command.staffTowerIds() == null) {
                user.claim().ifPresent(this::requireRoom);
                user.approveRegistration(admin.id(), now);
            } else {
                Set<TowerId> towers = command.staffTowerIds().stream().map(TowerId::new).collect(Collectors.toSet());
                user.approveAsStaff(towers, admin.id(), now);
            }
        });
    }

    @Transactional
    public Optional<UserView> reject(RejectRegistrationCommand command) {
        AppUser admin = societyAdmin.requireReviewer(new SocietyId(command.societyId()), "reject registrations");
        return decide(command.societyId(), command.userId(), (user, now) ->
                user.rejectRegistration(admin.id(), command.reason(), now));
    }

    /** For other contexts (no caller check): who reviews this society's sign-ups, each person once. */
    @Transactional(readOnly = true)
    public List<UserId> reviewers(SocietyId societyId) {
        return Stream.concat(users.findWithRole(Role.SOCIETY_ADMIN, societyId).stream(),
                users.findPlatformOwners().stream()).map(AppUser::id).distinct().toList();
    }

    /** The person with this number, only if they review this society's sign-ups right now. */
    @Transactional(readOnly = true)
    public Optional<ContactView> reviewer(String phoneDigits, SocietyId societyId) {
        return findReviewer(phoneDigits, societyId).map(ContactView::of);
    }

    /** For other contexts (no caller check). */
    @Transactional(readOnly = true)
    public Optional<UserView> waiting(WaitingSignUpQuery query) {
        return findWaiting(query.societyId(), query.userId(), query.flatId()).map(UserView::of);
    }

    /** The sender's number takes the place of a login. Empty when that sign-up no longer waits. */
    @Transactional
    public Optional<UserView> approveFromPhone(ApproveFromPhoneCommand command) {
        AppUser admin = findReviewer(command.phoneDigits(), new SocietyId(command.societyId()))
                .orElseThrow(() -> new ActionNotAllowedException("This number cannot approve registrations"));
        return findWaiting(command.societyId(), command.userId(), command.flatId()).map(user -> {
            user.claim().ifPresent(this::requireRoom);
            user.approveRegistration(admin.id(), clock.instant());
            return saveAndPublish(user);
        });
    }

    /** For other contexts (no caller check): Residency removed them from their last flat in this society. */
    @Transactional
    public void movedOut(SocietyId societyId, UserId userId, UserId removedBy) {
        users.findById(userId).ifPresent(user -> {
            user.moveOut(societyId, removedBy, clock.instant());
            saveAndPublish(user);
        });
    }

    // shortcut: two approvals for one flat in the same instant can both pass; Residency then refuses the second link
    private void requireRoom(SignUpClaim claim) {
        if (claim instanceof FlatClaim flat && !flatDirectory.hasRoom(flat.societyId(), flat.flatId())) {
            throw new FlatFullException("This flat already has as many residents as it may have");
        }
    }

    private Optional<AppUser> findReviewer(String phoneDigits, SocietyId societyId) {
        PhoneNumber phone;
        try {
            phone = new PhoneNumber("+" + phoneDigits);
        } catch (InvalidIdentityException e) {
            return Optional.empty(); // a foreign number: nobody here has one
        }
        return users.findByPhone(phone).filter(user -> SocietyAdminCheck.reviewsSignUps(user, societyId));
    }

    /** @param flatId the flat the sign-up claims; null for a staff sign-up */
    private Optional<AppUser> findWaiting(long societyId, long userId, Long flatId) {
        return users.findById(new UserId(userId))
                .filter(user -> user.status() == UserStatus.PENDING)
                .filter(user -> user.claim().filter(claim -> claim.societyId().value() == societyId
                        && (claim instanceof FlatClaim flat ? flat.flatId().value() == Objects.requireNonNullElse(flatId, 0L)
                                : flatId == null))
                        .isPresent());
    }

    private SignUpClaim claimOf(RegisterCommand command) {
        SocietyId societyId = new SocietyId(command.societyId());
        if ("STAFF".equals(command.occupancy())) {
            if (command.flatId() != null) {
                throw new InvalidIdentityException("Staff sign up without a flat");
            }
            return new StaffClaim(societyId);
        }
        if (command.flatId() == null) {
            throw new InvalidIdentityException("A resident signs up for a flat");
        }
        FlatId flatId = new FlatId(command.flatId());
        if (!flatDirectory.exists(societyId, flatId)) {
            throw new InvalidIdentityException("Society " + societyId.value() + " has no flat " + flatId.value());
        }
        return new FlatClaim(societyId, flatId, Occupancy.from(command.occupancy()));
    }

    private Optional<UserView> decide(long societyId, long userId, BiConsumer<AppUser, Instant> decision) {
        SocietyId society = new SocietyId(societyId);
        return users.findById(new UserId(userId))
                .filter(user -> user.claim().map(c -> c.societyId().equals(society)).orElse(false))
                .map(user -> {
                    decision.accept(user, clock.instant());
                    return saveAndPublish(user);
                });
    }

    private UserView saveAndPublish(AppUser user) {
        users.save(user);
        eventPublisher.publish(user.pullDomainEvents());
        return UserView.of(user);
    }
}
