package com.mycity.runwal.identity.domain.model.user;

import com.mycity.runwal.identity.domain.event.RegistrationApproved;
import com.mycity.runwal.identity.domain.event.RegistrationRejected;
import com.mycity.runwal.identity.domain.event.RegistrationSubmitted;
import com.mycity.runwal.identity.domain.event.RoleGranted;
import com.mycity.runwal.identity.domain.event.RoleRevoked;
import com.mycity.runwal.identity.domain.exception.InvalidIdentityException;
import com.mycity.runwal.shared.ddd.AbstractAggregateRoot;
import com.mycity.runwal.shared.ddd.annotation.AggregateRoot;
import com.mycity.runwal.shared.id.SocietyId;
import com.mycity.runwal.shared.id.TowerId;
import com.mycity.runwal.shared.id.UserId;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.Set;

/**
 * A person who uses the app, known by their verified phone number. Self sign-up:
 * VERIFIED (phone proved by OTP) -> register for a flat, or as staff -> PENDING -> approved: ACTIVE resident or
 * staff, or REJECTED (may register again). Staff and admins also become ACTIVE when the society grants them a role.
 * Personal data is limited to what the society needs: phone number and name (India DPDP Act).
 */
@AggregateRoot
public class AppUser extends AbstractAggregateRoot {

    public static final int MAX_NAME_LENGTH = 100;
    private static final Pattern WORD_START = Pattern.compile("(?<!\\S)\\p{Ll}");
    public static final int MAX_REASON_LENGTH = 500;

    private final UserId id;
    private final PhoneNumber phone;
    private final Instant createdAt;
    private final List<RoleAssignment> roles;
    private String name;
    private UserStatus status;
    private SignUpClaim claim;
    private String rejectionReason;
    private final boolean platformOwner;
    private Instant whatsappUpdatesAt;
    private Instant whatsappStoppedAt;
    private Language language;
    // shortcut: one seat per person, enough while people live in one society; make it a list when someone needs two
    private CommitteeSeat committeeSeat;
    // shortcut: one main trade per person; make it a list when someone needs two
    private StaffTrade staffTrade;

    public AppUser(UserId id, PhoneNumber phone, Instant createdAt, String name, UserStatus status, SignUpClaim claim,
                   String rejectionReason, List<RoleAssignment> roles) {
        this(id, phone, createdAt, name, status, claim, rejectionReason, roles, false);
    }

    /**
     * @param platformOwner runs the platform itself (above any society): decides which add-ons a society may use.
     *                      Set in the database only; there is no way to grant it in the app.
     */
    public AppUser(UserId id, PhoneNumber phone, Instant createdAt, String name, UserStatus status, SignUpClaim claim,
                   String rejectionReason, List<RoleAssignment> roles, boolean platformOwner) {
        this(id, phone, createdAt, name, status, claim, rejectionReason, roles, platformOwner, null, null, Language.EN, null, null);
    }

    /**
     * @param whatsappUpdatesAt when the user last agreed to WhatsApp updates; null if they never did
     * @param whatsappStoppedAt when they turned them off after that; null while they are on
     * @param committeeSeat     null for someone who is not on the committee
     * @param staffTrade        null for someone without a trade
     */
    public AppUser(UserId id, PhoneNumber phone, Instant createdAt, String name, UserStatus status, SignUpClaim claim,
                   String rejectionReason, List<RoleAssignment> roles, boolean platformOwner,
                   Instant whatsappUpdatesAt, Instant whatsappStoppedAt, Language language,
                   CommitteeSeat committeeSeat, StaffTrade staffTrade) {
        this.staffTrade = staffTrade;
        this.committeeSeat = committeeSeat;
        this.platformOwner = platformOwner;
        this.whatsappUpdatesAt = whatsappUpdatesAt;
        this.whatsappStoppedAt = whatsappStoppedAt;
        this.language = Objects.requireNonNull(language, "language");
        this.id = Objects.requireNonNull(id, "id");
        this.phone = Objects.requireNonNull(phone, "phone");
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt");
        this.name = name == null ? null : capitalized(name);
        this.status = Objects.requireNonNull(status, "status");
        this.claim = claim;
        this.rejectionReason = rejectionReason;
        this.roles = new ArrayList<>(roles);
    }

    /** Someone proved they own this phone number for the first time. */
    public static AppUser verified(UserId id, PhoneNumber phone, Instant at) {
        return new AppUser(id, phone, at, null, UserStatus.VERIFIED, null, null, List.of());
    }

    /** Asks the society to accept this user as a resident of the claimed flat, or as its staff. */
    public void register(String fullName, SignUpClaim signUpClaim, Instant at) {
        Objects.requireNonNull(signUpClaim, "signUpClaim");
        if (status != UserStatus.VERIFIED && status != UserStatus.REJECTED) {
            throw new InvalidIdentityException("Only a new or rejected user can register, but this user is " + status);
        }
        this.name = checkedName(fullName);
        this.claim = signUpClaim;
        this.rejectionReason = null;
        this.status = UserStatus.PENDING;
        recordEvent(new RegistrationSubmitted(id, signUpClaim, at));
    }

    /** Accepts a resident's sign-up. Staff are approved with {@link #approveAsStaff}, which says their towers. */
    public void approveRegistration(UserId approvedBy, Instant at) {
        requirePending();
        if (!(claim instanceof FlatClaim)) {
            throw new InvalidIdentityException("Staff are approved with the towers they work in");
        }
        approve(List.of(RoleAssignment.societyWide(Role.RESIDENT, claim.societyId())), approvedBy, at);
    }

    /** Accepts a staff sign-up for these towers; no towers means all of the society's towers. */
    public void approveAsStaff(Set<TowerId> towers, UserId approvedBy, Instant at) {
        requirePending();
        if (!(claim instanceof StaffClaim)) {
            throw new InvalidIdentityException("Only a staff sign-up is approved with towers");
        }
        approve(towers.isEmpty()
                ? List.of(RoleAssignment.societyWide(Role.STAFF, claim.societyId()))
                : towers.stream().map(tower -> new RoleAssignment(Role.STAFF, claim.societyId(), tower)).toList(),
                approvedBy, at);
    }

    private void approve(List<RoleAssignment> given, UserId approvedBy, Instant at) {
        given.stream().filter(role -> !roles.contains(role)).forEach(roles::add);
        status = UserStatus.ACTIVE;
        recordEvent(new RegistrationApproved(id, claim, Objects.requireNonNull(approvedBy, "approvedBy"), at));
    }

    public void rejectRegistration(UserId rejectedBy, String reason, Instant at) {
        requirePending();
        if (reason == null || reason.isBlank() || reason.strip().length() > MAX_REASON_LENGTH) {
            throw new InvalidIdentityException(
                    "Rejecting a registration needs a reason of at most " + MAX_REASON_LENGTH + " characters");
        }
        status = UserStatus.REJECTED;
        rejectionReason = reason.strip();
        recordEvent(new RegistrationRejected(id, claim, rejectionReason,
                Objects.requireNonNull(rejectedBy, "rejectedBy"), at));
    }

    /**
     * They no longer live in any flat of the society, so they stop being its resident. Someone with nothing else to do
     * here may sign up again, for their new flat; staff, admins and the platform owner keep their access.
     */
    public void moveOut(SocietyId societyId, UserId removedBy, Instant at) {
        RoleAssignment resident = RoleAssignment.societyWide(Role.RESIDENT, societyId);
        if (!roles.contains(resident)) {
            return;
        }
        revokeRole(resident, removedBy, at);
        leaveCommittee(societyId);
        if (roles.isEmpty() && !platformOwner) {
            status = UserStatus.VERIFIED;
            claim = null;
        }
    }

    /** Puts a resident on the committee, or changes their title. */
    public void joinCommittee(CommitteeSeat seat) {
        if (status != UserStatus.ACTIVE || !hasRoleIn(Role.RESIDENT, seat.societyId())) {
            throw new InvalidIdentityException("Only a resident of the society can be on its committee");
        }
        this.committeeSeat = seat;
    }

    public void leaveCommittee(SocietyId societyId) {
        if (committeeTitleIn(societyId).isPresent()) {
            this.committeeSeat = null;
        }
    }

    public Optional<CommitteeTitle> committeeTitleIn(SocietyId societyId) {
        return committeeSeat().filter(seat -> seat.societyId().equals(societyId)).map(CommitteeSeat::title);
    }

    public Optional<CommitteeSeat> committeeSeat() {
        return Optional.ofNullable(committeeSeat);
    }

    /** Says what a staff member does, or changes it. */
    public void practise(StaffTrade trade) {
        if (status != UserStatus.ACTIVE || !hasRoleIn(Role.STAFF, trade.societyId())) {
            throw new InvalidIdentityException("Only staff of the society can have a trade");
        }
        this.staffTrade = trade;
    }

    public void giveUpTrade(SocietyId societyId) {
        if (tradeIn(societyId).isPresent()) {
            this.staffTrade = null;
        }
    }

    public Optional<Trade> tradeIn(SocietyId societyId) {
        return staffTrade().filter(own -> own.societyId().equals(societyId)).map(StaffTrade::trade);
    }

    public Optional<StaffTrade> staffTrade() {
        return Optional.ofNullable(staffTrade);
    }

    /** Gives a role (staff, admin, ...). The user becomes ACTIVE. A pending registration must be decided first. */
    public void grantRole(RoleAssignment role, UserId grantedBy, Instant at) {
        Objects.requireNonNull(role, "role");
        if (status == UserStatus.PENDING) {
            throw new InvalidIdentityException("Approve or reject the pending registration before granting roles");
        }
        if (roles.contains(role)) {
            throw new InvalidIdentityException("The user already has this role");
        }
        roles.add(role);
        status = UserStatus.ACTIVE;
        recordEvent(new RoleGranted(id, role, Objects.requireNonNull(grantedBy, "grantedBy"), at));
    }

    public void revokeRole(RoleAssignment role, UserId revokedBy, Instant at) {
        if (!roles.remove(role)) {
            throw new InvalidIdentityException("The user does not have this role");
        }
        if (!hasRoleIn(Role.STAFF, role.societyId())) {
            giveUpTrade(role.societyId());
        }
        recordEvent(new RoleRevoked(id, role, Objects.requireNonNull(revokedBy, "revokedBy"), at));
    }

    /** True when the user has this role in the society, society-wide or for any tower. */
    public boolean hasRoleIn(Role role, SocietyId societyId) {
        return roles.stream().anyMatch(r -> r.role() == role && r.societyId().equals(societyId));
    }

    private void requirePending() {
        if (status != UserStatus.PENDING) {
            throw new InvalidIdentityException("There is no pending registration; the user is " + status);
        }
    }

    private static String checkedName(String fullName) {
        if (fullName == null || fullName.isBlank() || fullName.strip().length() > MAX_NAME_LENGTH) {
            throw new InvalidIdentityException("A name of at most " + MAX_NAME_LENGTH + " characters is needed");
        }
        return capitalized(fullName);
    }

    /** "manish  sharma" is "Manish Sharma"; the other letters stay as typed ("McDonald", "SK"). */
    private static String capitalized(String name) {
        return WORD_START.matcher(name.strip().replaceAll("\\s+", " ")).replaceAll(m -> m.group().toUpperCase(Locale.ROOT));
    }

    /** The user agrees to WhatsApp updates on their complaints and jobs, in this language (consent, DPDP). */
    public void turnOnWhatsAppUpdates(Language inLanguage, Instant at) {
        this.language = Objects.requireNonNull(inLanguage, "language");
        this.whatsappUpdatesAt = Objects.requireNonNull(at, "at");
        this.whatsappStoppedAt = null;
    }

    /** Withdraws consent; when they had agreed stays on record (DPDP: proof of consent for what was sent). */
    public void turnOffWhatsAppUpdates(Instant at) {
        if (whatsappUpdatesSince().isPresent()) {
            this.whatsappStoppedAt = Objects.requireNonNull(at, "at");
        }
    }

    /** When the user agreed to WhatsApp updates; empty if they get none. */
    public Optional<Instant> whatsappUpdatesSince() {
        return whatsappStoppedAt == null ? Optional.ofNullable(whatsappUpdatesAt) : Optional.empty();
    }

    /** When the user last agreed to WhatsApp updates, even if they have turned them off since. */
    public Optional<Instant> whatsappConsentGivenAt() {
        return Optional.ofNullable(whatsappUpdatesAt);
    }

    public Optional<Instant> whatsappUpdatesStoppedAt() {
        return Optional.ofNullable(whatsappStoppedAt);
    }

    public Language language() {
        return language;
    }

    /** Runs the platform (above any society); see the constructor. */
    public boolean isPlatformOwner() {
        return platformOwner;
    }

    public UserId id() {
        return id;
    }

    public PhoneNumber phone() {
        return phone;
    }

    public Instant createdAt() {
        return createdAt;
    }

    public Optional<String> name() {
        return Optional.ofNullable(name);
    }

    public UserStatus status() {
        return status;
    }

    public Optional<SignUpClaim> claim() {
        return Optional.ofNullable(claim);
    }

    public Optional<String> rejectionReason() {
        return Optional.ofNullable(rejectionReason);
    }

    public List<RoleAssignment> roles() {
        return List.copyOf(roles);
    }
}
