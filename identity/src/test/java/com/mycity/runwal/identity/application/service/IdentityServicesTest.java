package com.mycity.runwal.identity.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.mycity.runwal.identity.application.query.UserNameView;
import com.mycity.runwal.identity.application.command.SetStaffTowersCommand;
import com.mycity.runwal.identity.application.command.SetTradeCommand;
import com.mycity.runwal.identity.domain.event.StaffTowersChanged;
import com.mycity.runwal.identity.application.command.SetCommitteeTitleCommand;
import com.mycity.runwal.identity.application.command.ApproveFromPhoneCommand;
import com.mycity.runwal.identity.application.command.ApproveRegistrationCommand;
import com.mycity.runwal.identity.application.command.GrantRoleCommand;
import com.mycity.runwal.identity.application.command.RegisterCommand;
import com.mycity.runwal.identity.application.command.SetWhatsAppUpdatesCommand;
import com.mycity.runwal.identity.application.command.RejectRegistrationCommand;
import com.mycity.runwal.identity.application.command.RequestOtpCommand;
import com.mycity.runwal.identity.application.command.RevokeRoleCommand;
import com.mycity.runwal.identity.application.command.VerifyOtpCommand;
import com.mycity.runwal.identity.application.port.FlatDirectory;
import com.mycity.runwal.identity.application.port.OtpCodeSource;
import com.mycity.runwal.identity.application.query.FlatClaimView;
import com.mycity.runwal.identity.application.query.ListPendingRegistrationsQuery;
import com.mycity.runwal.identity.application.query.OtpSentView;
import com.mycity.runwal.identity.application.query.RoleView;
import com.mycity.runwal.identity.application.query.SessionView;
import com.mycity.runwal.identity.application.query.UserView;
import com.mycity.runwal.identity.application.query.WaitingSignUpQuery;
import com.mycity.runwal.identity.domain.event.RegistrationApproved;
import com.mycity.runwal.identity.domain.event.RoleGranted;
import com.mycity.runwal.identity.domain.exception.InvalidIdentityException;
import com.mycity.runwal.identity.domain.model.user.AppUser;
import com.mycity.runwal.identity.domain.model.user.PhoneNumber;
import com.mycity.runwal.identity.domain.model.user.Role;
import com.mycity.runwal.identity.domain.model.user.RoleAssignment;
import com.mycity.runwal.identity.domain.model.user.UserStatus;
import com.mycity.runwal.shared.id.FlatId;
import com.mycity.runwal.shared.id.SocietyId;
import com.mycity.runwal.shared.id.TowerId;
import com.mycity.runwal.shared.id.UserId;
import com.mycity.runwal.shared.ddd.DomainEvent;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class IdentityServicesTest {

    private static final Instant START = Instant.parse("2026-10-25T08:00:00Z");
    private static final String PHONE = "98765 43210";

    private final MutableClock clock = new MutableClock(START);
    private final IdentityFakes.Users users = new IdentityFakes.Users();
    private final IdentityFakes.Challenges challenges = new IdentityFakes.Challenges();
    private final Map<PhoneNumber, String> sms = new LinkedHashMap<>();
    private final List<DomainEvent> published = new ArrayList<>();
    private int codes;

    private final OtpLoginService login = new OtpLoginService(challenges, users,
            new OtpCodeSource() {
                @Override
                public String newCode(PhoneNumber phone) {
                    return String.format("%06d", 111111 * (++codes % 9 + 1));
                }

                @Override
                public boolean isDemo(PhoneNumber phone) {
                    return phone.equals(PhoneNumber.parse("9000000001"));
                }
            },
            (phone, code) -> "hash(" + phone.value() + ":" + code + ")",
            sms::put,
            (user, issuedAt, expiresAt) -> "token-for-" + user.id().value() + "-" + user.status(),
            clock);
    private long caller;
    private boolean flatFull;
    private final RegistrationService registrations = new RegistrationService(users,
            new FlatDirectory() {
                @Override
                public boolean exists(SocietyId societyId, FlatId flatId) {
                    return societyId.value() == 1 && flatId.value() == 667;
                }

                @Override
                public boolean hasRoom(SocietyId societyId, FlatId flatId) {
                    return !flatFull;
                }
            }, () -> new UserId(caller),
            published::addAll, clock);
    private final RoleService roles = new RoleService(users, () -> new UserId(caller), published::addAll, clock);
    private static final Instant LOGIN_ENDS = START.plus(Duration.ofDays(30));
    private final SessionService sessions = new SessionService(users, () -> new UserId(caller), () -> LOGIN_ENDS,
            (user, issuedAt, expiresAt) -> "token-for-" + user.id().value() + "-" + user.status() + "-until-" + expiresAt,
            clock);

    IdentityServicesTest() {
        users.save(new AppUser(new UserId(1), PhoneNumber.parse("9000000001"), START, "Admin", UserStatus.ACTIVE,
                null, null, List.of(RoleAssignment.societyWide(Role.SOCIETY_ADMIN, new SocietyId(1)))));
    }

    /** Logs in the test's phone number and makes it the caller. */
    private long loggedInUser() {
        caller = logIn().user().id();
        return caller;
    }

    private void asAdmin() {
        caller = 1;
    }

    private SessionView logIn() {
        login.requestOtp(new RequestOtpCommand(PHONE));
        return login.verify(new VerifyOtpCommand(PHONE, sms.get(PhoneNumber.parse(PHONE))));
    }

    @Test
    void newNumberLogsInAsVerifiedUser() {
        OtpSentView sent = login.requestOtp(new RequestOtpCommand(PHONE));
        assertThat(sent.sentTo()).isEqualTo("+91******3210");
        assertThat(sent.expiresInSeconds()).isEqualTo(300);

        SessionView session = login.verify(new VerifyOtpCommand("+919876543210", sms.values().iterator().next()));

        assertThat(session.user().id()).isEqualTo(100);
        assertThat(session.user().status()).isEqualTo("VERIFIED");
        assertThat(session.token()).isEqualTo("token-for-100-VERIFIED");
        assertThat(session.expiresAt()).isEqualTo(START.plus(Duration.ofDays(30)));
    }

    @Test
    void sameNumberIsTheSameUserNextTime() {
        long first = logIn().user().id();
        clock.advance(Duration.ofMinutes(1));

        assertThat(logIn().user().id()).isEqualTo(first);
        assertThat(users.stored).hasSize(2);
    }

    @Test
    void wrongCodeIsRejectedAndCounted() {
        login.requestOtp(new RequestOtpCommand(PHONE));

        assertThatThrownBy(() -> login.verify(new VerifyOtpCommand(PHONE, "000000")))
                .isInstanceOf(LoginFailedException.class);
        assertThat(challenges.stored.get(PhoneNumber.parse(PHONE)).failedAttempts()).isEqualTo(1);
        assertThat(users.stored).hasSize(1);
    }

    @Test
    void verifyWithoutRequestingFails() {
        assertThatThrownBy(() -> login.verify(new VerifyOtpCommand(PHONE, "111111")))
                .isInstanceOf(LoginFailedException.class);
    }

    /** The demo numbers may belong to real people, who must not receive a code for a demo account. */
    @Test
    void nothingIsSentToDemoNumbers() {
        login.requestOtp(new RequestOtpCommand("9000000001"));

        assertThat(sms).isEmpty();
        assertThat(challenges.stored).containsKey(PhoneNumber.parse("9000000001"));
    }

    @Test
    void codesAreRateLimited() {
        login.requestOtp(new RequestOtpCommand(PHONE));

        assertThatThrownBy(() -> login.requestOtp(new RequestOtpCommand(PHONE)))
                .isInstanceOf(TooManyCodesException.class);
    }

    @Test
    void staffSignUpWithoutAFlatAndAreApprovedForTheirTowers() {
        long userId = loggedInUser();
        assertThatThrownBy(() -> registrations.register(new RegisterCommand("Ramesh Patil", 1, 667L, "STAFF")))
                .isInstanceOf(InvalidIdentityException.class);
        assertThatThrownBy(() -> registrations.register(new RegisterCommand("Ramesh Patil", 1, null, "OWNER")))
                .isInstanceOf(InvalidIdentityException.class);

        UserView pending = registrations.register(new RegisterCommand("Ramesh Patil", 1, null, "STAFF"))
                .orElseThrow();
        assertThat(pending.claim()).isEqualTo(new FlatClaimView(1, null, "STAFF"));
        assertThat(registrations.waiting(new WaitingSignUpQuery(1, userId, null))).isPresent();
        assertThat(registrations.waiting(new WaitingSignUpQuery(1, userId, 667L))).isEmpty();
        asAdmin();
        assertThatThrownBy(() -> registrations.approve(new ApproveRegistrationCommand(1, userId, null)))
                .isInstanceOf(InvalidIdentityException.class);

        UserView active = registrations.approve(new ApproveRegistrationCommand(1, userId, List.of(3L))).orElseThrow();
        assertThat(active.status()).isEqualTo("ACTIVE");
        assertThat(active.roles()).containsExactly(new RoleView("STAFF", 1, 3L));
    }

    @Test
    void signUpApproveAndLogInAsResident() {
        long userId = loggedInUser();

        UserView pending = registrations.register(new RegisterCommand("Manish Sharma", 1, 667L, "OWNER"))
                .orElseThrow();
        assertThat(pending.status()).isEqualTo("PENDING");
        assertThat(pending.claim().flatId()).isEqualTo(667L);
        asAdmin();
        assertThat(registrations.pending(new ListPendingRegistrationsQuery(1)))
                .extracting(UserView::name).containsExactly("Manish Sharma");
        assertThatThrownBy(() -> registrations.pending(new ListPendingRegistrationsQuery(2)))
                .isInstanceOf(ActionNotAllowedException.class);

        UserView active = registrations.approve(new ApproveRegistrationCommand(1, userId, null)).orElseThrow();
        assertThat(active.status()).isEqualTo("ACTIVE");
        assertThat(active.roles()).containsExactly(new RoleView("RESIDENT", 1, null));
        assertThat(published).last().isInstanceOf(RegistrationApproved.class);

        caller = userId;
        SessionView renewed = sessions.renew().orElseThrow();
        assertThat(renewed.token()).isEqualTo("token-for-" + userId + "-ACTIVE-until-" + LOGIN_ENDS);
        assertThat(renewed.expiresAt()).isEqualTo(LOGIN_ENDS);
        assertThat(renewed.user().status()).isEqualTo("ACTIVE");

        clock.advance(Duration.ofMinutes(1));
        assertThat(logIn().token()).isEqualTo("token-for-" + userId + "-ACTIVE");
    }

    @Test
    void aFullFlatIsRefusedAtSignUpAndAtApproval() {
        long userId = loggedInUser();
        flatFull = true;
        assertThatThrownBy(() -> registrations.register(new RegisterCommand("Manish", 1, 667L, "OWNER")))
                .isInstanceOf(FlatFullException.class);
        flatFull = false;
        registrations.register(new RegisterCommand("Manish", 1, 667L, "OWNER"));

        flatFull = true; // others were approved while this one waited
        asAdmin();
        assertThatThrownBy(() -> registrations.approve(new ApproveRegistrationCommand(1, userId, null)))
                .isInstanceOf(FlatFullException.class);
        assertThatThrownBy(() -> registrations.approveFromPhone(
                new ApproveFromPhoneCommand("919000000001", 1, userId, 667))).isInstanceOf(FlatFullException.class);
        assertThat(users.findById(new UserId(userId)).orElseThrow().status()).isEqualTo(UserStatus.PENDING);
    }

    @Test
    void movingOutEndsResidentAccessAndAllowsANewSignUp() {
        long userId = loggedInUser();
        registrations.register(new RegisterCommand("Manish", 1, 667L, "TENANT"));
        asAdmin();
        registrations.approve(new ApproveRegistrationCommand(1, userId, null));

        registrations.movedOut(RUNWAL, new UserId(userId), new UserId(1));

        AppUser movedOut = users.findById(new UserId(userId)).orElseThrow();
        assertThat(movedOut.status()).isEqualTo(UserStatus.VERIFIED);
        assertThat(movedOut.roles()).isEmpty();
        caller = userId;
        assertThat(registrations.register(new RegisterCommand("Manish", 1, 667L, "OWNER"))).isPresent();
    }

    @Test
    void movingOutKeepsOtherAccess() {
        RoleAssignment admin = RoleAssignment.societyWide(Role.SOCIETY_ADMIN, RUNWAL);
        RoleAssignment resident = RoleAssignment.societyWide(Role.RESIDENT, RUNWAL);
        addUser(5, "9000000005", UserStatus.ACTIVE, true, resident);
        addUser(6, "9000000006", UserStatus.ACTIVE, false, admin, resident);

        registrations.movedOut(RUNWAL, new UserId(5), new UserId(1));
        registrations.movedOut(RUNWAL, new UserId(6), new UserId(1));

        assertThat(users.findById(new UserId(5)).orElseThrow().status()).isEqualTo(UserStatus.ACTIVE);
        assertThat(users.findById(new UserId(6)).orElseThrow().status()).isEqualTo(UserStatus.ACTIVE);
        assertThat(users.findById(new UserId(6)).orElseThrow().roles()).containsExactly(admin);
    }

    @Test
    void registrationNeedsAnExistingFlat() {
        long userId = loggedInUser();

        assertThatThrownBy(() -> registrations.register(new RegisterCommand("Manish", 1, 99999L, "OWNER")))
                .isInstanceOf(InvalidIdentityException.class)
                .hasMessage("Society 1 has no flat 99999");
    }

    @Test
    void registrationIsDecidedOnlyInItsOwnSociety() {
        long userId = loggedInUser();
        registrations.register(new RegisterCommand("Manish", 1, 667L, "TENANT"));
        users.save(new AppUser(new UserId(2), PhoneNumber.parse("9000000009"), START, "Other admin",
                UserStatus.ACTIVE, null, null, List.of(RoleAssignment.societyWide(Role.SOCIETY_ADMIN, new SocietyId(2)))));
        caller = 2;

        assertThat(registrations.approve(new ApproveRegistrationCommand(2, userId, null))).isEmpty();
        asAdmin();
        assertThat(registrations.reject(new RejectRegistrationCommand(1, userId, "Not a tenant here")))
                .hasValueSatisfying(u -> assertThat(u.status()).isEqualTo("REJECTED"));
    }

    @Test
    void onlyTheSocietyAdminDecidesAndGrants() {
        long userId = loggedInUser();
        registrations.register(new RegisterCommand("Manish", 1, 667L, "OWNER"));

        assertThatThrownBy(() -> registrations.approve(new ApproveRegistrationCommand(1, userId, null)))
                .isInstanceOf(ActionNotAllowedException.class)
                .hasMessage("Only the society admin or the platform owner can approve registrations");
        assertThatThrownBy(() -> registrations.pending(new ListPendingRegistrationsQuery(1)))
                .isInstanceOf(ActionNotAllowedException.class);
        assertThatThrownBy(() -> roles.grant(new GrantRoleCommand(1, userId, "SOCIETY_ADMIN", null)))
                .isInstanceOf(ActionNotAllowedException.class);
        asAdmin();
        assertThatThrownBy(() -> registrations.approve(new ApproveRegistrationCommand(2, userId, null)))
                .isInstanceOf(ActionNotAllowedException.class);
    }

    private static final SocietyId RUNWAL = new SocietyId(1);

    private void addUser(long id, String phone, UserStatus status, boolean owner, RoleAssignment... roles) {
        users.save(new AppUser(new UserId(id), PhoneNumber.parse(phone), START, "User " + id, status, null, null,
                List.of(roles), owner));
    }

    @Test
    void thePlatformOwnerReviewsSignUpsToo() {
        long userId = loggedInUser();
        registrations.register(new RegisterCommand("Manish", 1, 667L, "OWNER"));
        addUser(5, "9000000005", UserStatus.ACTIVE, true);
        caller = 5;

        assertThat(registrations.pending(new ListPendingRegistrationsQuery(1))).hasSize(1);
        assertThat(registrations.approve(new ApproveRegistrationCommand(1, userId, null)))
                .hasValueSatisfying(u -> assertThat(u.status()).isEqualTo("ACTIVE"));
    }

    @Test
    void everyReviewerIsListedOnce() {
        addUser(5, "9000000005", UserStatus.ACTIVE, true, RoleAssignment.societyWide(Role.SOCIETY_ADMIN, RUNWAL));
        addUser(6, "9000000006", UserStatus.ACTIVE, true);
        addUser(7, "9000000007", UserStatus.ACTIVE, false, RoleAssignment.societyWide(Role.RESIDENT, RUNWAL));

        assertThat(registrations.reviewers(RUNWAL))
                .containsExactlyInAnyOrder(new UserId(1), new UserId(5), new UserId(6));
    }

    @Test
    void aReviewerApprovesFromTheirPhoneOnce() {
        long userId = loggedInUser();
        registrations.register(new RegisterCommand("Manish", 1, 667L, "OWNER"));
        caller = -1; // nobody is logged in
        published.clear();
        ApproveFromPhoneCommand approve = new ApproveFromPhoneCommand("919000000001", 1, userId, 667);

        assertThat(registrations.waiting(new WaitingSignUpQuery(1, userId, 667L))).isPresent();
        assertThat(registrations.waiting(new WaitingSignUpQuery(1, userId, null))).isEmpty(); // not staff
        assertThat(registrations.approveFromPhone(approve))
                .hasValueSatisfying(u -> assertThat(u.status()).isEqualTo("ACTIVE"));
        assertThat(published).singleElement().isInstanceOfSatisfying(RegistrationApproved.class,
                approved -> assertThat(approved.approvedBy()).isEqualTo(new UserId(1)));
        assertThat(registrations.approveFromPhone(approve)).isEmpty();
        assertThat(registrations.waiting(new WaitingSignUpQuery(1, userId, 667L))).isEmpty();
    }

    @Test
    void anOldMessageDoesNotApproveASignUpForAnotherFlatOrSociety() {
        long userId = loggedInUser();
        registrations.register(new RegisterCommand("Manish", 1, 667L, "OWNER"));
        addUser(5, "9000000005", UserStatus.ACTIVE, true);

        assertThat(registrations.approveFromPhone(new ApproveFromPhoneCommand("919000000005", 1, userId, 668))).isEmpty();
        assertThat(registrations.approveFromPhone(new ApproveFromPhoneCommand("919000000005", 2, userId, 667))).isEmpty();
        assertThat(users.findById(new UserId(userId)).orElseThrow().status()).isEqualTo(UserStatus.PENDING);
    }

    @Test
    void nobodyElseApprovesFromTheirPhone() {
        long userId = loggedInUser();
        registrations.register(new RegisterCommand("Manish", 1, 667L, "OWNER"));
        addUser(6, "9000000006", UserStatus.ACTIVE, false, new RoleAssignment(Role.TOWER_ADMIN, RUNWAL, new TowerId(7)));
        addUser(7, "9000000007", UserStatus.ACTIVE, false, RoleAssignment.societyWide(Role.RESIDENT, RUNWAL));
        addUser(8, "9000000008", UserStatus.ACTIVE, false,
                RoleAssignment.societyWide(Role.SOCIETY_ADMIN, new SocietyId(2)));
        addUser(9, "9000000009", UserStatus.REJECTED, true, RoleAssignment.societyWide(Role.SOCIETY_ADMIN, RUNWAL));

        // a tower admin, a resident, another society's admin, an owner no longer active, a stranger, a foreign number
        for (String phone : List.of("919000000006", "919000000007", "919000000008", "919000000009", "919123456789",
                "447911123456")) {
            assertThat(registrations.reviewer(phone, RUNWAL)).as(phone).isEmpty();
            assertThatThrownBy(() -> registrations.approveFromPhone(new ApproveFromPhoneCommand(phone, 1, userId, 667)))
                    .as(phone).isInstanceOf(ActionNotAllowedException.class);
        }
        assertThat(users.findById(new UserId(userId)).orElseThrow().status()).isEqualTo(UserStatus.PENDING);
    }

    @Test
    void theSocietyAdminLabelsResidentsAsCommittee() {
        addUser(7, "9000000007", UserStatus.ACTIVE, false, RoleAssignment.societyWide(Role.RESIDENT, RUNWAL));
        addUser(8, "9000000008", UserStatus.ACTIVE, false, RoleAssignment.societyWide(Role.STAFF, RUNWAL));
        caller = 7;
        assertThatThrownBy(() -> roles.setCommitteeTitle(new SetCommitteeTitleCommand(1, 7, "CHAIRMAN")))
                .isInstanceOf(ActionNotAllowedException.class);
        asAdmin();

        assertThat(roles.setCommitteeTitle(new SetCommitteeTitleCommand(1, 7, "CHAIRMAN")).orElseThrow().committeeTitle())
                .isEqualTo("CHAIRMAN");
        AppUser chairman = users.findById(new UserId(7)).orElseThrow();
        assertThat(chairman.roles()).containsExactly(RoleAssignment.societyWide(Role.RESIDENT, RUNWAL));
        assertThat(chairman.committeeTitleIn(new SocietyId(2))).isEmpty();
        for (String[] refused : new String[][] {{"8", "CHAIRMAN"}, {"7", "KING"}}) {
            assertThatThrownBy(() -> roles.setCommitteeTitle(
                    new SetCommitteeTitleCommand(1, Long.parseLong(refused[0]), refused[1])))
                    .isInstanceOf(InvalidIdentityException.class);
        }

        assertThat(roles.setCommitteeTitle(new SetCommitteeTitleCommand(1, 7, null)).orElseThrow().committeeTitle())
                .isNull();
        roles.setCommitteeTitle(new SetCommitteeTitleCommand(1, 7, "TREASURER"));
        registrations.movedOut(RUNWAL, new UserId(7), new UserId(1));
        assertThat(users.findById(new UserId(7)).orElseThrow().committeeSeat()).isEmpty();
    }

    @Test
    void theAdminTagsFollowTheRoles() {
        addUser(8, "9000000008", UserStatus.ACTIVE, false, RoleAssignment.societyWide(Role.STAFF, RUNWAL));
        asAdmin();
        roles.grant(new GrantRoleCommand(1, 8, "TOWER_ADMIN", 7L));
        assertThat(UserNameView.of(users.findById(new UserId(8)).orElseThrow(), RUNWAL))
                .returns(true, UserNameView::towerAdmin).returns(false, UserNameView::societyAdmin);

        roles.revoke(new RevokeRoleCommand(1, 8, "TOWER_ADMIN", 7L));
        assertThat(UserNameView.of(users.findById(new UserId(8)).orElseThrow(), RUNWAL).towerAdmin()).isFalse();
    }

    @Test
    void theSocietyAdminLabelsStaffWithTheirTrade() {
        addUser(7, "9000000007", UserStatus.ACTIVE, false, RoleAssignment.societyWide(Role.RESIDENT, RUNWAL));
        addUser(8, "9000000008", UserStatus.ACTIVE, false, RoleAssignment.societyWide(Role.STAFF, RUNWAL));
        caller = 8;
        assertThatThrownBy(() -> roles.setTrade(new SetTradeCommand(1, 8, "PLUMBER")))
                .isInstanceOf(ActionNotAllowedException.class);
        asAdmin();

        assertThat(roles.setTrade(new SetTradeCommand(1, 8, "PLUMBER")).orElseThrow().trade()).isEqualTo("PLUMBER");
        assertThatThrownBy(() -> roles.setTrade(new SetTradeCommand(1, 7, "PLUMBER")))
                .isInstanceOf(InvalidIdentityException.class);
        assertThatThrownBy(() -> roles.setTrade(new SetTradeCommand(1, 8, "WIZARD")))
                .isInstanceOf(InvalidIdentityException.class);
        assertThat(roles.setTrade(new SetTradeCommand(1, 8, null)).orElseThrow().trade()).isNull();

        roles.setTrade(new SetTradeCommand(1, 8, "GARDENER"));
        roles.revoke(new RevokeRoleCommand(1, 8, "STAFF", null));
        assertThat(users.findById(new UserId(8)).orElseThrow().staffTrade()).isEmpty();
    }

    private static RoleAssignment staffIn(long tower) {
        return new RoleAssignment(Role.STAFF, RUNWAL, new TowerId(tower));
    }

    private List<Long> moveStaff(long userId, Long... towers) {
        return roles.setStaffTowers(new SetStaffTowersCommand(1, userId, List.of(towers))).orElseThrow().towerIds();
    }

    @Test
    void theSocietyAdminMovesStaffBetweenTowersInOneGo() {
        addUser(7, "9000000007", UserStatus.ACTIVE, false, RoleAssignment.societyWide(Role.RESIDENT, RUNWAL));
        addUser(8, "9000000008", UserStatus.ACTIVE, false, staffIn(7));
        asAdmin();
        roles.setTrade(new SetTradeCommand(1, 8, "PLUMBER"));
        published.clear();

        assertThat(moveStaff(8, 3L, 5L)).containsExactly(3L, 5L);
        assertThat(published).singleElement().isInstanceOf(StaffTowersChanged.class);
        assertThat(users.findById(new UserId(8)).orElseThrow().staffTrade()).isPresent();

        assertThat(moveStaff(8, 5L, 3L)).containsExactly(3L, 5L);
        assertThat(published).hasSize(1);

        assertThat(moveStaff(8)).isEmpty();
        assertThat(users.findById(new UserId(8)).orElseThrow().roles())
                .containsExactly(RoleAssignment.societyWide(Role.STAFF, RUNWAL));
        assertThat(moveStaff(8, 7L)).containsExactly(7L);

        assertThatThrownBy(() -> moveStaff(7, 7L)).isInstanceOf(InvalidIdentityException.class);
        assertThat(roles.setStaffTowers(new SetStaffTowersCommand(1, 99, List.of(7L)))).isEmpty();
    }

    @Test
    void aTowerAdminMovesStaffOnlyInAndOutOfTheirOwnTowers() {
        addUser(6, "9000000006", UserStatus.ACTIVE, false, new RoleAssignment(Role.TOWER_ADMIN, RUNWAL, new TowerId(7)));
        addUser(8, "9000000008", UserStatus.ACTIVE, false, staffIn(3));
        addUser(9, "9000000009", UserStatus.ACTIVE, false, staffIn(7));
        addUser(10, "9000000010", UserStatus.ACTIVE, false, RoleAssignment.societyWide(Role.STAFF, RUNWAL));
        caller = 6;

        assertThat(moveStaff(8, 3L, 7L)).containsExactly(3L, 7L);
        assertThat(moveStaff(8, 3L)).containsExactly(3L);
        // not another tower, not "all" (also not by clearing the last tower), and not someone who works everywhere
        assertThatThrownBy(() -> moveStaff(8, 7L)).isInstanceOf(ActionNotAllowedException.class);
        assertThatThrownBy(() -> moveStaff(8, 3L, 5L)).isInstanceOf(ActionNotAllowedException.class);
        assertThatThrownBy(() -> moveStaff(9)).isInstanceOf(ActionNotAllowedException.class);
        assertThatThrownBy(() -> moveStaff(10, 7L)).isInstanceOf(ActionNotAllowedException.class);

        caller = 8;
        assertThatThrownBy(() -> moveStaff(8, 3L, 7L)).isInstanceOf(ActionNotAllowedException.class);
    }

    @Test
    void societyAdminCannotGrantSocietyAdmin() {
        long userId = loggedInUser();
        asAdmin();

        assertThatThrownBy(() -> roles.grant(new GrantRoleCommand(1, userId, "SOCIETY_ADMIN", null)))
                .isInstanceOf(ActionNotAllowedException.class)
                .hasMessage("Only the platform owner can grant the society admin role");
        assertThatThrownBy(() -> roles.revoke(new RevokeRoleCommand(1, 1, "SOCIETY_ADMIN", null)))
                .isInstanceOf(ActionNotAllowedException.class);
    }

    @Test
    void platformOwnerGrantsAndRevokesSocietyAdminInAnySociety() {
        long userId = loggedInUser();
        users.save(new AppUser(new UserId(5), PhoneNumber.parse("9000000005"), START, "Owner", UserStatus.ACTIVE,
                null, null, List.of(), true));
        caller = 5;

        UserView admin = roles.grant(new GrantRoleCommand(2, userId, "SOCIETY_ADMIN", null)).orElseThrow();
        assertThat(admin.roles()).contains(new RoleView("SOCIETY_ADMIN", 2, null));
        assertThat(published).last().isInstanceOfSatisfying(RoleGranted.class,
                granted -> assertThat(granted.grantedBy()).isEqualTo(new UserId(5)));

        assertThat(roles.revoke(new RevokeRoleCommand(2, userId, "SOCIETY_ADMIN", null)).orElseThrow().roles())
                .doesNotContain(new RoleView("SOCIETY_ADMIN", 2, null));
    }

    @Test
    void societyAdminStillGrantsTowerAdmin() {
        long userId = loggedInUser();
        asAdmin();

        assertThat(roles.grant(new GrantRoleCommand(1, userId, "TOWER_ADMIN", 7L)).orElseThrow().roles())
                .contains(new RoleView("TOWER_ADMIN", 1, 7L));
    }

    @Test
    void usersTurnWhatsAppUpdatesOnAndOff() {
        loggedInUser();

        UserView on = registrations.setWhatsAppUpdates(new SetWhatsAppUpdatesCommand(true, "mr")).orElseThrow();
        assertThat(on.whatsappUpdates()).isTrue();
        assertThat(on.language()).isEqualTo("mr");
        assertThat(users.stored.get(caller).whatsappUpdatesSince()).contains(START);

        UserView off = registrations.setWhatsAppUpdates(new SetWhatsAppUpdatesCommand(false, "mr")).orElseThrow();
        assertThat(off.whatsappUpdates()).isFalse();
        assertThat(users.stored.get(caller).whatsappConsentGivenAt()).contains(START);
        assertThatThrownBy(() -> registrations.setWhatsAppUpdates(new SetWhatsAppUpdatesCommand(true, "fr")))
                .isInstanceOf(InvalidIdentityException.class);
    }

    @Test
    void meIsTheLoggedInUser() {
        long userId = loggedInUser();

        assertThat(registrations.me()).hasValueSatisfying(u -> assertThat(u.id()).isEqualTo(userId));
    }

    @Test
    void staffGetTheirRole() {
        long userId = loggedInUser();
        asAdmin();

        UserView staff = roles.grant(new GrantRoleCommand(1, userId, "STAFF", 7L)).orElseThrow();
        assertThat(staff.status()).isEqualTo("ACTIVE");
        assertThat(staff.roles()).containsExactly(new RoleView("STAFF", 1, 7L));

        assertThat(roles.revoke(new RevokeRoleCommand(1, userId, "STAFF", 7L)).orElseThrow().roles()).isEmpty();
        assertThat(roles.grant(new GrantRoleCommand(1, 12345, "STAFF", null))).isEmpty();
    }

    /** A clock the test can move forward (OTP cooldowns). */
    private static final class MutableClock extends Clock {

        private Instant now;

        MutableClock(Instant start) {
            this.now = start;
        }

        void advance(Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return ZoneId.of("UTC");
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }
}
