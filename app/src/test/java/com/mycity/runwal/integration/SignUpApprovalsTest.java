package com.mycity.runwal.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import com.mycity.runwal.identity.application.command.ApproveFromPhoneCommand;
import com.mycity.runwal.identity.application.query.ContactView;
import com.mycity.runwal.identity.application.query.UserView;
import com.mycity.runwal.identity.application.query.WaitingSignUpQuery;
import com.mycity.runwal.identity.application.service.FlatFullException;
import com.mycity.runwal.identity.application.service.RegistrationService;
import com.mycity.runwal.identity.application.service.UserDirectoryService;
import com.mycity.runwal.identity.domain.event.RegistrationSubmitted;
import com.mycity.runwal.identity.domain.model.user.FlatClaim;
import com.mycity.runwal.identity.domain.model.user.Occupancy;
import com.mycity.runwal.identity.domain.model.user.StaffClaim;
import com.mycity.runwal.notification.application.port.IncomingMessages;
import com.mycity.runwal.notification.application.service.NotificationService;
import com.mycity.runwal.notification.domain.model.notice.Reply;
import com.mycity.runwal.notification.domain.model.notice.ReplyButton;
import com.mycity.runwal.residency.application.query.GetFlatQuery;
import com.mycity.runwal.residency.application.service.ResidencyQueryService;
import com.mycity.runwal.shared.id.FlatId;
import com.mycity.runwal.shared.id.SocietyId;
import com.mycity.runwal.shared.id.UserId;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;

/** The message about a sign-up, and what its buttons do. */
class SignUpApprovalsTest {

    private static final SocietyId SOCIETY = new SocietyId(1);
    private static final String ADMIN = "919000000001";
    private static final UserView ASHA = new UserView(100, "+919000000007", "Asha Patil", "PENDING", List.of(), null,
            null, false, false, "en");
    private static final WaitingSignUpQuery WAITING = new WaitingSignUpQuery(1, 100, 667L);
    private static final ApproveFromPhoneCommand APPROVE = new ApproveFromPhoneCommand(ADMIN, 1, 100, 667);

    private final RegistrationService registrations = mock(RegistrationService.class);
    private final UserDirectoryService users = mock(UserDirectoryService.class);
    private final ResidencyQueryService residency = mock(ResidencyQueryService.class);
    private final NotificationService notifications = mock(NotificationService.class);
    private final SignUpAlerts alerts = new SignUpAlerts(registrations, users, residency, notifications);
    private final SignUpApprovals approvals = new SignUpApprovals(registrations, residency);

    private static final RegistrationSubmitted SUBMITTED = new RegistrationSubmitted(new UserId(100),
            new FlatClaim(SOCIETY, new FlatId(667), Occupancy.OWNER), Instant.parse("2026-12-19T08:00:00Z"));

    private void adminReads(String language) {
        given(registrations.reviewer(ADMIN, SOCIETY))
                .willReturn(Optional.of(new ContactView("+" + ADMIN, "Admin", true, language)));
        given(residency.flatLabel(new GetFlatQuery(1, 667))).willReturn(Optional.of("B2-503"));
    }

    @Test
    void everyReviewerIsToldWhoSignedUpForWhichFlat() {
        given(users.contactOf(new UserId(100)))
                .willReturn(Optional.of(new ContactView("+919000000007", "Asha Patil", false, "en")));
        given(residency.flatLabel(new GetFlatQuery(1, 667))).willReturn(Optional.of("B2-503"));
        given(registrations.reviewers(SOCIETY)).willReturn(List.of(new UserId(1), new UserId(5)));

        alerts.on(SUBMITTED);

        for (long reviewer : new long[] {1, 5}) {
            verify(notifications).tellOfSignUp(new UserId(reviewer), "Asha Patil", "B2-503", "+919000000007",
                    "signup:ask:1:100:667");
        }
    }

    @Test
    void aStaffSignUpSaysStaffInsteadOfAFlatInEachReviewersLanguage() {
        given(users.contactOf(new UserId(100)))
                .willReturn(Optional.of(new ContactView("+919000000008", "Ramesh Patil", false, "en")));
        given(users.contactOf(new UserId(1))).willReturn(Optional.of(new ContactView("+919000000001", "A", true, "mr")));
        given(users.contactOf(new UserId(5))).willReturn(Optional.of(new ContactView("+919000000005", "B", true, "en")));
        given(registrations.reviewers(SOCIETY)).willReturn(List.of(new UserId(1), new UserId(5)));

        alerts.on(new RegistrationSubmitted(new UserId(100), new StaffClaim(SOCIETY), Instant.parse("2026-12-19T08:00:00Z")));

        verify(notifications).tellOfSignUp(new UserId(1), "Ramesh Patil", "कर्मचारी", "+919000000008", "signup:ask:1:100:0");
        verify(notifications).tellOfSignUp(new UserId(5), "Ramesh Patil", "Staff", "+919000000008", "signup:ask:1:100:0");
    }

    @Test
    void aStaffTapSendsTheReviewerToTheAppToChooseTowers() {
        adminReads("en");
        given(registrations.waiting(new WaitingSignUpQuery(1, 101, null)))
                .willReturn(Optional.of(new UserView(101, "+919000000008", "Ramesh Patil", "PENDING", List.of(), null,
                        null, false, false, "en")));

        for (String value : List.of("signup:ask:1:101:0", "signup:yes:1:101:0")) {
            assertThat(approvals.replyToTap(ADMIN, value)).contains(new Reply("Ramesh Patil signed up as staff. Choose the"
                    + " towers they work in: tap Open in app, or in Seva go to Profile, Manage, Sign-ups.", List.of()));
        }
        verify(registrations, never()).approveFromPhone(any());
    }

    @Test
    void aFailingAlertIsNotThrown() {
        given(users.contactOf(any())).willThrow(new IllegalStateException("db"));

        assertThatCode(() -> alerts.on(SUBMITTED)).doesNotThrowAnyException();
    }

    @Test
    void approveOnlyAsks() {
        adminReads("en");
        given(registrations.waiting(WAITING)).willReturn(Optional.of(ASHA));

        assertThat(approvals.replyToTap(ADMIN, "signup:ask:1:100:667")).contains(
                new Reply("Approve Asha Patil for flat B2-503?", List.of(
                        new ReplyButton("signup:yes:1:100:667", "Yes, approve"),
                        new ReplyButton("signup:no:1:100:667", "Cancel"))));
        verify(registrations, never()).approveFromPhone(any());
    }

    @Test
    void yesApprovesAndTheSecondTimeSaysItIsDecided() {
        adminReads("en");
        given(registrations.approveFromPhone(APPROVE)).willReturn(Optional.of(ASHA), Optional.empty());

        assertThat(approvals.replyToTap(ADMIN, "signup:yes:1:100:667"))
                .contains(new Reply("Approved. Asha Patil can now use Seva.", List.of()));
        assertThat(approvals.replyToTap(ADMIN, "signup:yes:1:100:667"))
                .contains(new Reply("This sign-up is no longer waiting.", List.of()));
    }

    @Test
    void aFullFlatIsNotApproved() {
        adminReads("en");
        given(registrations.approveFromPhone(APPROVE)).willThrow(new FlatFullException("full"));

        assertThat(approvals.replyToTap(ADMIN, "signup:yes:1:100:667"))
                .contains(new Reply("Not approved: flat B2-503 already has two residents.", List.of()));
    }

    @Test
    void cancelChangesNothing() {
        adminReads("en");
        given(registrations.waiting(WAITING)).willReturn(Optional.of(ASHA));

        assertThat(approvals.replyToTap(ADMIN, "signup:no:1:100:667"))
                .contains(new Reply("Not approved. The sign-up is still waiting.", List.of()));
        verify(registrations, never()).approveFromPhone(any());
    }

    @Test
    void someoneWhoMayNotApproveGetsNoAnswer() {
        given(registrations.reviewer(any(), any())).willReturn(Optional.empty());

        assertThat(approvals.replyToTap("919123456789", "signup:yes:1:100:667")).isEmpty();
        verify(registrations, never()).approveFromPhone(any());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "Approve", "signup:yes:1:100", "signup:drop:1:100:667", "signup:yes:1:-5:667",
            "signup:yes:1:99999999999999999999:667"})
    void aValueThatIsNotOursIsIgnored(String value) {
        assertThat(approvals.replyToTap(ADMIN, value)).isEmpty();
        verifyNoInteractions(registrations);
    }

    @ParameterizedTest
    @ValueSource(strings = {"en", "hi", "mr"})
    void buttonTitlesFitWhatsApp(String language) {
        adminReads(language);
        given(registrations.waiting(WAITING)).willReturn(Optional.of(ASHA));

        Reply reply = approvals.replyToTap(ADMIN, "signup:ask:1:100:667").orElseThrow();
        assertThat(reply.text()).contains("Asha Patil", "B2-503");
        assertThat(reply.buttons()).allSatisfy(b -> assertThat(b.title()).hasSizeBetween(1, 20));
    }

    @Test
    void typedTextsGetNoAnswer() {
        assertThat(approvals.replyTo(ADMIN, "Approve")).isEmpty();
    }

    /** The notification module, as the app's scan finds it. */
    @Configuration
    @ComponentScan("com.mycity.runwal.notification")
    static class NotificationModule {
    }

    @Test
    void sevaHasEverythingTheNotificationModuleNeeds() {
        new ApplicationContextRunner()
                .withBean(UserDirectoryService.class, () -> users)
                .withBean(RegistrationService.class, () -> registrations)
                .withBean(ResidencyQueryService.class, () -> residency)
                .withUserConfiguration(NotificationModule.class, IdentityRecipients.class, SignUpApprovals.class)
                .run(app -> {
                    assertThat(app).hasNotFailed();
                    assertThat(app).hasSingleBean(IncomingMessages.class);
                });
    }
}
