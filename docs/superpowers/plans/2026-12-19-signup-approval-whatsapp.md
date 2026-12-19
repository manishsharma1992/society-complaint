# Sign-up approval on WhatsApp Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task.

**Goal:** Admins of Garden City Seva get a WhatsApp message for each sign-up and can approve it in the chat.

**Architecture:** Identity decides who may approve and does it, identified by the sender's phone number instead of a
login. `notification` learns to send and receive buttons. `app/integration` joins Identity, Residency and
`notification`.

**Tech Stack:** Java, Spring Boot, JPA, JUnit 5, Mockito, ArchUnit; Angular, Transloco.

**Spec:** `docs/superpowers/specs/2026-12-19-signup-approval-whatsapp-design.md`

## Global Constraints
- Contexts never see each other: only `com.mycity.runwal.integration` joins them.
- No name or phone number of a sign-up in a log line.
- The feed app behaves as before.
- Every new text in `en`, `hi`, `mr`; WhatsApp button titles are at most 20 characters.
- `mvn clean verify` passes at the end, architecture tests included.

## Review Focus
- A name with a line break or a tab: folded onto one line, or Meta refuses the message. (Task 3)
- A button value that is not ours, or with a number too large for a long: ignored, no error. (Task 4)
- An admin who lost the role or whose account is no longer active taps an old message: no answer. (Task 1)
- A foreign sender number, which is not a valid Indian mobile: no answer, no error. (Task 1)
- The person was turned down and signed up again for another flat: the old button does not approve it. (Task 1)

### Task 1: Identity: who may approve, and approving by phone number
**Files:** `identity`: `AppUserRepository`, `AppUserJpaRepository`, `AppUserRepositoryAdapter`, `SocietyAdminCheck`,
`RegistrationService`; tests `IdentityFakes`, `IdentityServicesTest`, the persistence test.

**Produces:**
- `AppUserRepository.findPlatformOwners(): List<AppUser>` (active ones)
- `SocietyAdminCheck.requireReviewer(SocietyId, String action): AppUser`, message
  "Only the society admin or the platform owner can ..."; used by `pending`, `approve`, `reject`
- `RegistrationService.reviewers(SocietyId): List<UserId>` (each person once)
- `RegistrationService.reviewer(String phoneDigits, SocietyId): Optional<ContactView>`
- `RegistrationService.waiting(SignUp): Optional<UserView>`
- `RegistrationService.approveFromPhone(String phoneDigits, SignUp): Optional<UserView>` (throws
  `ActionNotAllowedException` for anyone else; empty when that sign-up no longer waits)
- `application.command.SignUp(long societyId, long userId, long flatId)`

- [ ] Tests: platform owner approves and rejects; `reviewers` lists someone with both roles once; resident, tower
  admin, revoked admin, unknown and foreign numbers are refused; a sign-up for another flat is not approved; a second
  approval is empty.
- [ ] Implement; `mvn -pl identity -am test` for those classes passes.

### Task 2: Residency: linking and flat labels without a login
**Files:** `FlatMembershipService`, `ResidencyQueryService`, `ResidencyServicesTest`; `app` `ApprovedResidentLinker`
and its test.

**Produces:** `FlatMembershipService.addApprovedMember(AddFlatMemberCommand, UserId approvedBy): Optional<FlatView>`;
`ResidencyQueryService.flatLabel(GetFlatQuery): Optional<String>`. Neither asks `CurrentActor`.

- [ ] Tests: both work when `CurrentActor` throws; the linker calls `addApprovedMember` with the approver.
- [ ] Implement.

### Task 3: Notification: buttons out and taps in
**Files:** `notification`: `WhatsApp`, `CloudApiWhatsAppClient`, `LogOnlyWhatsApp`, `NotificationService`,
`IncomingMessages`, `IncomingMessageService`, `WhatsAppWebhookController`, `Notice`; new
`domain.model.notice.ReplyButton(String value, String title)` and `Reply(String text, List<ReplyButton> buttons)`.

**Produces:**
- `WhatsApp.sendTemplateWithReplyButton(Recipient, String template, List<String> bodyParams, String buttonValue)`
- `WhatsApp.sendReply(Recipient, Reply)`: plain text without buttons, interactive with them
- `NotificationService.tellOfSignUp(UserId to, String name, String flat, String phone, String approveValue)`,
  template `signup_waiting`
- `IncomingMessages.replyToTap(String fromDigits, String value): Optional<Reply>`, default empty (the feed)
- `IncomingMessageService.receiveTap(String fromDigits, String value)`

- [ ] Tests: exact JSON of both messages; both kinds of tap reach `receiveTap`; a repeated or unsigned tap does not.
- [ ] Implement.

### Task 4: Seva: alert and answer
**Files:** `app` `integration`: create `SignUpAlerts`, `SignUpApprovals`; delete `NoIncomingMessages`;
`WebSecurityConfig`, `application.yml`; tests.

Button values: `signup:ask|yes|no:<society>:<user>:<flat>`.

- [ ] Tests: each reviewer is told; a failure is not thrown; ask changes nothing and offers two buttons; yes
  approves; no changes nothing; a stranger gets no answer; typed text gets no answer; the webhook needs no token.
- [ ] Implement.

### Task 5: Web app: platform owner sees Sign-ups
**Files:** `roles.ts`, `app.routes.ts`, `shell.ts`, `profile.page.ts`, `help.page.ts`, Seva's three language files.

**Produces:** `Roles.reviewsSignUps` and the guard `signUpReviewerOnly`.

- [ ] Implement; unit tests and `npm run build:sites` pass.

### Task 6: Texts and docs
**Files:** `legal_texts_seva.py` and the pages built from it, `docs/whatsapp-templates.md`, `deploy/README.md`,
`deploy/complaint.env.example`, `CLAUDE.md`.

- [ ] Write; `mvn clean verify` passes; commit.
