package com.mycity.runwal.identity.application.service;

import com.mycity.runwal.identity.application.query.StaffOfSocietyQuery;
import com.mycity.runwal.identity.application.query.StaffMemberView;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

import com.mycity.runwal.identity.application.query.StaffTowersView;
import com.mycity.runwal.identity.application.query.TowerAdminView;
import com.mycity.runwal.identity.application.query.UserNameView;
import com.mycity.runwal.identity.application.query.UserNamesQuery;
import com.mycity.runwal.identity.application.query.UsersWithRoleQuery;
import com.mycity.runwal.identity.domain.exception.InvalidIdentityException;
import com.mycity.runwal.identity.application.query.ContactView;
import com.mycity.runwal.identity.domain.model.user.AppUser;
import com.mycity.runwal.identity.domain.model.user.CommitteeSeat;
import com.mycity.runwal.identity.domain.model.user.CommitteeTitle;
import com.mycity.runwal.identity.domain.model.user.Language;
import com.mycity.runwal.identity.domain.model.user.PhoneNumber;
import com.mycity.runwal.identity.domain.model.user.Role;
import com.mycity.runwal.identity.domain.model.user.RoleAssignment;
import com.mycity.runwal.identity.domain.model.user.UserStatus;
import com.mycity.runwal.shared.id.SocietyId;
import com.mycity.runwal.shared.id.TowerId;
import com.mycity.runwal.shared.id.UserId;
import java.time.Instant;
import java.util.List;
import java.util.stream.LongStream;
import org.junit.jupiter.api.Test;

class UserDirectoryServiceTest {

    private static final SocietyId RUNWAL = new SocietyId(1);

    private final IdentityFakes.Users users = new IdentityFakes.Users();
    private long caller = 4;
    private final UserDirectoryService directory = new UserDirectoryService(users, () -> new UserId(caller));

    UserDirectoryServiceTest() {
        save(1, "Asha (Admin)", UserStatus.ACTIVE, RoleAssignment.societyWide(Role.SOCIETY_ADMIN, RUNWAL));
        save(2, "Ravi (B2 Admin)", UserStatus.ACTIVE, new RoleAssignment(Role.TOWER_ADMIN, RUNWAL, new TowerId(7)));
        save(3, "Suresh (Plumber)", UserStatus.ACTIVE, RoleAssignment.societyWide(Role.STAFF, RUNWAL));
        save(5, "Anil (Electrician)", UserStatus.ACTIVE, new RoleAssignment(Role.STAFF, RUNWAL, new TowerId(7)));
        save(4, "Meera (B2-503)", UserStatus.ACTIVE, RoleAssignment.societyWide(Role.RESIDENT, RUNWAL));
        save(6, "Other society", UserStatus.ACTIVE, RoleAssignment.societyWide(Role.RESIDENT, new SocietyId(2)));
        save(7, null, UserStatus.VERIFIED, null);
    }

    @Test
    void membersLookUpNamesOfTheirSocietyOnly() {
        List<UserNameView> names = directory.names(new UserNamesQuery(1, List.of(3L, 1L, 3L, 6L, 7L, 99L)));

        assertThat(names).containsExactlyInAnyOrder(new UserNameView(3, "Suresh (Plumber)", null, null, false, false),
                new UserNameView(1, "Asha (Admin)", null, null, true, false));
    }

    @Test
    void namesForAReportNeedNoCaller() {
        caller = 99; // nobody

        assertThat(directory.namesOf(new UserNamesQuery(1, List.of(3L)))).containsExactly(
                new UserNameView(3, "Suresh (Plumber)", null, null, false, false));
    }

    @Test
    void aReportNamesPeopleWhoLeftTheSociety() {
        save(8, "Kamal (Guard)", UserStatus.VERIFIED, null);

        assertThat(directory.namesOf(new UserNamesQuery(1, List.of(8L)))).extracting(UserNameView::name).containsExactly("Kamal (Guard)");
        assertThat(directory.names(new UserNamesQuery(1, List.of(8L)))).as("the app's own screens").isEmpty();
    }

    @Test
    void onlyTheSocietyAdminSeesWhoManagesWhichTower() {
        assertThatThrownBy(() -> directory.towerAdmins(RUNWAL)).isInstanceOf(ActionNotAllowedException.class);
        caller = 1;

        assertThat(directory.towerAdmins(RUNWAL)).containsExactly(
                new TowerAdminView(7, new UserNameView(2, "Ravi (B2 Admin)", null, null, false, true)));
    }

    @Test
    void adminsSeeWhichTowersStaffWorkIn() {
        assertThatThrownBy(() -> directory.staffTowers(RUNWAL)).isInstanceOf(ActionNotAllowedException.class);
        caller = 2;

        assertThat(directory.staffTowers(RUNWAL)).extracting(view -> view.user().id(), StaffTowersView::towerIds)
                .containsExactlyInAnyOrder(tuple(3L, List.of()), tuple(5L, List.of(7L)));
    }

    @Test
    void notYetApprovedUsersCannotLookUpNames() {
        caller = 7;

        assertThatThrownBy(() -> directory.names(new UserNamesQuery(1, List.of(1L))))
                .isInstanceOf(ActionNotAllowedException.class);
        caller = 6;
        assertThatThrownBy(() -> directory.names(new UserNamesQuery(1, List.of(1L))))
                .isInstanceOf(ActionNotAllowedException.class);
    }

    @Test
    void atMostHundredIdsAtATime() {
        List<Long> ids = LongStream.rangeClosed(1, 101).boxed().toList();

        assertThatThrownBy(() -> directory.names(new UserNamesQuery(1, ids)))
                .isInstanceOf(InvalidIdentityException.class);
    }

    @Test
    void adminsListStaffByName() {
        caller = 2;

        assertThat(directory.withRole(new UsersWithRoleQuery(1, "STAFF", null))).extracting(UserNameView::name)
                .containsExactly("Anil (Electrician)", "Suresh (Plumber)");
    }

    @Test
    void adminsFindAResidentByName() {
        caller = 1;

        assertThat(directory.withRole(new UsersWithRoleQuery(1, "RESIDENT", " meer "))).extracting(UserNameView::id)
                .containsExactly(4L);
        assertThat(directory.withRole(new UsersWithRoleQuery(1, "RESIDENT", "suresh"))).isEmpty();
    }

    @Test
    void onlyTheSocietyAdminListsTheCommittee() {
        users.findById(new UserId(4)).orElseThrow().joinCommittee(new CommitteeSeat(RUNWAL, CommitteeTitle.SECRETARY));
        caller = 1;
        assertThat(directory.committee(RUNWAL)).containsExactly(new UserNameView(4, "Meera (B2-503)", "SECRETARY", null, false, false));

        caller = 2;
        assertThatThrownBy(() -> directory.committee(RUNWAL)).isInstanceOf(ActionNotAllowedException.class);
    }

    @Test
    void residentsCannotListUsersByRole() {
        assertThatThrownBy(() -> directory.withRole(new UsersWithRoleQuery(1, "STAFF", null)))
                .isInstanceOf(ActionNotAllowedException.class);
    }

    @Test
    void otherContextsGetAContactWithoutACaller() {
        save(21, "Asha", UserStatus.ACTIVE, null);
        users.stored.get(21L).turnOnWhatsAppUpdates(Language.HI, Instant.parse("2026-12-04T08:00:00Z"));
        caller = 999;

        assertThat(directory.contactOf(new UserId(21)))
                .contains(new ContactView("+919876543221", "Asha", true, "hi"));
        assertThat(directory.contactOf(new UserId(404))).isEmpty();
    }

    private void save(long id, String name, UserStatus status, RoleAssignment role) {
        users.save(new AppUser(new UserId(id), PhoneNumber.parse("98765432" + String.format("%02d", id)),
                Instant.parse("2026-10-25T08:00:00Z"), name, status, null, null,
                role == null ? List.of() : List.of(role)));
    }

    @Test
    void otherContextsGetTheApprovedStaffAndWhereTheyWorkThenTheTowerManagers() {
        users.save(new AppUser(new UserId(8), PhoneNumber.parse("9876543208"), Instant.parse("2026-10-25T08:00:00Z"),
                "Kiran (B2 Admin and Electrician)", UserStatus.ACTIVE, null, null,
                List.of(new RoleAssignment(Role.STAFF, RUNWAL, new TowerId(7)),
                        new RoleAssignment(Role.TOWER_ADMIN, RUNWAL, new TowerId(7)))));
        assertThat(directory.staffOf(new StaffOfSocietyQuery(1))).containsExactlyInAnyOrder(
                new StaffMemberView(3, List.of(), false), new StaffMemberView(5, List.of(7L), false),
                new StaffMemberView(8, List.of(7L), false), new StaffMemberView(2, List.of(7L), true));
    }
}
