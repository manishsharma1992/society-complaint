# WhatsApp Notifications Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Seva tells the raiser and assignee of a complaint about its changes on WhatsApp (opted-in users only), has
a WhatsApp login-code sender ready behind a switch, and lets only the platform owner appoint society admins.

**Architecture:** A new `notification` module (Generic context, no schema) packaged into `app` calls Meta's
WhatsApp Cloud API over `RestClient`. `integration` in `app` listens to complaint events after commit on another
thread, looks up the complaint (core) and the recipient (identity) and calls `NotificationService`. Identity stores
the opt-in and language.

**Tech Stack:** Java, Spring Boot (RestClient, `@Async`, `@TransactionalEventListener`), Flyway, JUnit 5,
ArchUnit, `MockRestServiceServer`, Angular + Transloco.

**Spec:** `docs/superpowers/specs/2026-12-04-whatsapp-notifications-design.md`

## Global Constraints

- `mvn clean verify` passes after every task, including every module's `ArchitectureTest` (check the test counts:
  surefire must report ArchUnit tests, not 0).
- Strict DDD/ArchUnit rules from the root `CLAUDE.md`: no Spring/JPA in `domain`, `@Transactional` only in
  application services, no new FreezingArchRule/`allowEmptyShould` to silence a rule.
- Secrets only from env: `WHATSAPP_ACCESS_TOKEN`, `WHATSAPP_PHONE_NUMBER_ID`. Empty token = nothing sent, log only.
- Graph API base `https://graph.facebook.com/v23.0`; `to` is the phone in digits without `+` (e.g. `9198...`).
- Template language codes `en`, `hi`, `mr`. Templates: `complaint_assigned`, `job_assigned`,
  `complaint_work_started`, `complaint_resolved`, `complaint_rejected`, `complaint_comment`, `login_code`.
- Every complaint template has one URL button whose dynamic suffix is the complaint id
  (`https://gardencityseva.com/complaints/{{1}}`).
- Phone numbers never leave identity through REST; only the in-process `integration` adapter reads them.
- Nobody is told about their own action. Only opted-in users (`whatsapp_updates_at` not null) get updates.
- The owner's personal number is never committed (no migration, no docs).
- A send failure never fails or slows the complaint change: async, caught, logged with masked phone.

## Review Focus

1. A title with newlines, tabs or 5+ spaces: Meta rejects such body params; collapse whitespace to single spaces
   (test in Task 5).
2. Meta down / 401 expired token / 4xx for a non-WhatsApp number: logged, no exception escapes (Task 5).
3. Assigner or commenter is the person who would be told (staff takes own job, resident comments on own
   complaint with no assignee): nobody is told (Task 6).
4. Recipient opted out, rejected or unknown user: skipped silently (Task 6).
5. Automatic assignment (no human caller, runs in its own transaction): the resident and staff still get
   messages (Task 6, event published from `AutoAssignmentService`).

---

### Task 1: Complaint events carry the society; core answers "who is involved"

**Files:**
- Modify: `core/src/main/java/com/mycity/runwal/complaint/domain/event/ComplaintAssigned.java`,
  `ComplaintWorkStarted.java`, `ComplaintCommented.java` (add `SocietyId societyId` as second component)
- Modify: `core/src/main/java/com/mycity/runwal/complaint/domain/model/complaint/Complaint.java` (pass `societyId`)
- Modify: every other constructor call of those three events (grep `new ComplaintAssigned(` etc., incl. tests)
- Create: `core/src/main/java/com/mycity/runwal/complaint/application/query/ComplaintParticipantsView.java`
- Modify: `core/src/main/java/com/mycity/runwal/complaint/application/service/ComplaintQueryService.java`
- Test: existing core domain test for the lifecycle; core application service test

**Interfaces:**
- Produces: `record ComplaintAssigned(ComplaintId complaintId, SocietyId societyId, UserId assignee, UserId assignedBy, Instant occurredOn)`;
  `record ComplaintWorkStarted(ComplaintId complaintId, SocietyId societyId, UserId startedBy, Instant occurredOn)`;
  `record ComplaintCommented(ComplaintId complaintId, SocietyId societyId, UserId author, int sequence, Instant occurredOn)`
- Produces: `record ComplaintParticipantsView(long complaintId, UserId raisedBy, UserId assignee /* null when unassigned */, String title)`
- Produces: `Optional<ComplaintParticipantsView> ComplaintQueryService.participants(SocietyId, ComplaintId)` —
  no caller check (Javadoc: "in-process only, for notices; never exposed over REST").

- [ ] **Step 1:** In the existing lifecycle domain test, assert `assignTo`, `startWork` and `addComment` events carry the complaint's `societyId`.
- [ ] **Step 2:** Run `mvn -pl core test -Dtest='*Complaint*Test'` → compile failure (no `societyId()`).
- [ ] **Step 3:** Add the component, pass `societyId` in `Complaint`, fix every call site.
- [ ] **Step 4:** Test `participants` returns raiser, assignee, title for an assigned complaint and `Optional.empty()` for an unknown id; implement via `ComplaintRepository.findById(societyId, id)`.
- [ ] **Step 5:** `mvn -pl core verify` → PASS (ArchitectureTest included).
- [ ] **Step 6:** Commit `"Complaint events carry the society; participants query for notices"`.

### Task 2: Only the platform owner appoints or removes a society admin

**Files:**
- Modify: `identity/src/main/java/com/mycity/runwal/identity/application/service/SocietyAdminCheck.java`
- Modify: `identity/src/main/java/com/mycity/runwal/identity/application/service/RoleService.java` (+ class Javadoc)
- Test: `identity/src/test/java/com/mycity/runwal/identity/application/service/IdentityServicesTest.java`

**Interfaces:**
- Produces: `AppUser SocietyAdminCheck.requirePlatformOwner(String action)` — stored user must be ACTIVE and
  `isPlatformOwner()`, else `ActionNotAllowedException("Only the platform owner can " + action)`.

- [ ] **Step 1:** Tests: `societyAdminCannotGrantSocietyAdmin` (throws `ActionNotAllowedException`),
  `platformOwnerGrantsSocietyAdminInAnySociety` (owner holds no role in that society; grant succeeds, `RoleGranted.grantedBy` = owner),
  `platformOwnerRevokesSocietyAdmin`, `societyAdminStillGrantsTowerAdminAndStaff`.
- [ ] **Step 2:** Run `mvn -pl identity test -Dtest=IdentityServicesTest` → the first two fail.
- [ ] **Step 3:** In `grant`/`revoke`: `role.role() == Role.SOCIETY_ADMIN ? requirePlatformOwner(...) : require(societyId, ...)`.
- [ ] **Step 4:** Run the tests → PASS; `mvn -pl identity verify` → PASS.
- [ ] **Step 5:** Commit `"Only the platform owner appoints or removes a society admin"`.

### Task 3: Identity stores the WhatsApp opt-in and language

**Files:**
- Create: `identity/src/main/java/com/mycity/runwal/identity/domain/model/user/Language.java` (`enum Language { EN, HI, MR }`, `static Language from(String code)`, `String code()`)
- Modify: `AppUser.java` (fields `Instant whatsappUpdatesAt` nullable, `Language language`; both constructors), `IdentityMapper.java`, `AppUserJpaEntity.java`
- Create: `identity/src/main/resources/db/migration/identity/V4__add_whatsapp_updates.sql`
- Create: `identity/src/main/java/com/mycity/runwal/identity/application/command/SetWhatsAppUpdatesCommand.java`
- Create: `identity/src/main/java/com/mycity/runwal/identity/application/query/ContactView.java`
- Modify: `RegistrationService.java` (or the service owning `me()`), `UserDirectoryService.java`, `UserView.java`, `interfaces/rest/MeController.java`, `UserResponse.java`
- Test: `IdentityDomainTest`, `IdentityServicesTest`, `IdentityPersistenceTest`, `IdentityControllersTest`

**Interfaces:**
- Produces (domain): `void AppUser.turnOnWhatsAppUpdates(Language language, Instant at)`, `void AppUser.turnOffWhatsAppUpdates()`,
  `Optional<Instant> AppUser.whatsappUpdatesSince()`, `Language AppUser.language()`.
- Produces (SQL): `ALTER TABLE app_user ADD COLUMN whatsapp_updates_at TIMESTAMPTZ; ADD COLUMN language VARCHAR(2) NOT NULL DEFAULT 'en';`
- Produces: `record SetWhatsAppUpdatesCommand(boolean on, String language)`;
  `Optional<UserView> RegistrationService.setWhatsAppUpdates(SetWhatsAppUpdatesCommand)` for the current user.
- Produces: `PUT /identity/me/whatsapp` body `{"on": true, "language": "mr"}` → 200 `UserResponse`; 400 on a language outside `en|hi|mr`.
- Produces: `UserResponse` gains `boolean whatsappUpdates`, `String language`.
- Produces: `record ContactView(String phone /* +91... */, String name /* may be null */, boolean whatsappUpdates, String language)`;
  `Optional<ContactView> UserDirectoryService.contactOf(UserId)` — no caller check, Javadoc "in-process only (integration); never over REST".

- [ ] **Step 1:** Domain tests: turning on sets time and language; turning off clears time and keeps language; new users start off and `EN`.
- [ ] **Step 2:** Run → fail. Implement domain + `Language`.
- [ ] **Step 3:** Persistence test round-trips both fields; add migration, entity columns, mapper.
- [ ] **Step 4:** Service + controller tests for `PUT /identity/me/whatsapp` (on with `mr`, off, bad language 400) and `contactOf`.
- [ ] **Step 5:** Implement; `mvn -pl identity verify` → PASS.
- [ ] **Step 6:** Commit `"Users can turn WhatsApp updates on and off, with a language"`.

### Task 4: `notification` module with its service

**Files:**
- Modify: root `pom.xml` (`<module>notification</module>` after `workforce`), `app/pom.xml` (depend on `notification`)
- Create: `notification/pom.xml` (deps as `workforce` minus JPA, Flyway, postgres, S3, oauth2; keep `shared`,
  `spring-boot-starter-webmvc` for `RestClient`, test: `architecture-rules`, `spring-boot-starter-test`)
- Create under `notification/src/main/java/com/mycity/runwal/notification/`:
  - `domain/model/notice/NoticeKind.java` — enum with the six complaint templates, `String template()` returning the names in Global Constraints
  - `domain/model/notice/Notice.java` — `@ValueObject record Notice(NoticeKind kind, long complaintId, List<String> params)`; constructor collapses whitespace in each param (`\s+` → single space, trimmed) and copies the list
  - `domain/model/notice/Recipient.java` — `@ValueObject record Recipient(String phone, String language)`; phone digits only, no `+`
  - `application/port/Recipients.java` — `Optional<Recipient> optedIn(UserId user)`
  - `application/port/WhatsApp.java` — `void sendTemplate(Recipient to, String template, List<String> bodyParams, String buttonParam)`
  - `application/service/NotificationService.java` — `@ApplicationService`
- Create: `notification/src/test/java/com/mycity/runwal/notification/ArchitectureTest.java` (copy workforce's, package `com.mycity.runwal.notification`), `NotificationTestApplication.java`
- Test: `notification/src/test/java/com/mycity/runwal/notification/application/service/NotificationServiceTest.java`, `domain/NoticeTest.java`

**Interfaces:**
- Produces: `void NotificationService.tell(UserId to, Notice notice)` — `recipients.optedIn(to)` empty → return; else
  `whatsApp.sendTemplate(recipient, notice.kind().template(), notice.params(), String.valueOf(notice.complaintId()))`.
- Produces: `void NotificationService.sendLoginCode(String phone, String code)` — strips `+`, language `en`,
  `sendTemplate(..., "login_code", List.of(code), code)`.

- [ ] **Step 1:** `NoticeTest`: `"Leaking\n\ttap   in   B2"` becomes `"Leaking tap in B2"`.
- [ ] **Step 2:** `NotificationServiceTest` with fakes: opted-in user → one send with template `complaint_resolved`, button `"42"`; not opted in → no send; `sendLoginCode("+919000000001","123456")` → to `919000000001`, template `login_code`.
- [ ] **Step 3:** Run `mvn -pl notification test` → fail; implement.
- [ ] **Step 4:** `mvn -pl notification verify` → PASS with ArchitectureTest reporting >0 tests. If a rule fails on an empty layer, add the real type it expects; never `allowEmptyShould`.
- [ ] **Step 5:** Commit `"Notification module: tell a user about a complaint on WhatsApp"`.

### Task 5: Meta Cloud API client and config

**Files:**
- Create: `notification/src/main/java/com/mycity/runwal/notification/infrastructure/client/CloudApiWhatsApp.java`
- Create: `notification/src/main/java/com/mycity/runwal/notification/infrastructure/client/LogOnlyWhatsApp.java`
- Create: `notification/src/main/java/com/mycity/runwal/notification/infrastructure/config/NotificationConfig.java`
- Modify: `app/src/main/resources/application.yml`
- Test: `notification/src/test/java/com/mycity/runwal/notification/infrastructure/client/CloudApiWhatsAppTest.java`

**Interfaces:**
- Consumes: `WhatsApp` port (Task 4).
- Produces: config keys
  ```yaml
  notification:
    whatsapp:
      access-token: ${WHATSAPP_ACCESS_TOKEN:}
      phone-number-id: ${WHATSAPP_PHONE_NUMBER_ID:}
      login-codes: ${WHATSAPP_LOGIN_CODES:false}
  ```
  `NotificationConfig` makes `CloudApiWhatsApp` when the token is set, else `LogOnlyWhatsApp` (logs template + masked phone, sends nothing).
- Produces: request `POST {base}/{phoneNumberId}/messages`, header `Authorization: Bearer <token>`, body:
  ```json
  {"messaging_product":"whatsapp","to":"919000000001","type":"template",
   "template":{"name":"complaint_resolved","language":{"code":"en"},
     "components":[{"type":"body","parameters":[{"type":"text","text":"Leaking tap"}]},
                   {"type":"button","sub_type":"url","index":"0","parameters":[{"type":"text","text":"42"}]}]}}
  ```

- [ ] **Step 1:** `CloudApiWhatsAppTest` with `MockRestServiceServer`: exact JSON body and bearer header above; a 401 response and an I/O error are caught (no exception, logs masked phone `+91******0001` style).
- [ ] **Step 2:** Run → fail; implement with `RestClient.Builder` (as `ResidencyClient` does). Log masked phone, never the token or the code.
- [ ] **Step 3:** `mvn -pl notification verify` → PASS.
- [ ] **Step 4:** Commit `"WhatsApp Cloud API client; log only without a token"`.

### Task 6: Integration: complaint events → notices, WhatsApp login codes

**Files:**
- Create: `app/src/main/java/com/mycity/runwal/integration/IdentityRecipients.java` (implements `Recipients` via `UserDirectoryService.contactOf`)
- Create: `app/src/main/java/com/mycity/runwal/integration/ComplaintNotices.java`
- Create: `app/src/main/java/com/mycity/runwal/integration/WhatsAppOtpSender.java`
- Modify: `app/src/main/java/com/mycity/runwal/SocietyApplication.java` (`@EnableAsync`)
- Modify: `identity/.../infrastructure/config/IdentitySecurityConfig.java` (`otpSender` bean `@ConditionalOnMissingBean(OtpSender.class)`)
- Test: `app/src/test/java/com/mycity/runwal/integration/ComplaintNoticesTest.java`, `WhatsAppOtpSenderTest` folded into it or `InProcessAddOnsTest` style

**Interfaces:**
- Consumes: Task 1 events and `participants`, Task 3 `contactOf`, Task 4 `tell`/`sendLoginCode`.
- `ComplaintNotices`: one `@Async @TransactionalEventListener(fallbackExecution = true)` method per event, each in try/catch logging like `AutoAssignOnShiftStart`:
  | Event | To (skip if equal to the actor) | Notice |
  |---|---|---|
  | `ComplaintAssigned` | raiser (actor `assignedBy`) | `COMPLAINT_ASSIGNED`, params `[title, assignee name or ""]` |
  | `ComplaintAssigned` | assignee (actor `assignedBy`) | `JOB_ASSIGNED`, `[title]` (place dropped from the spec: the button opens the complaint, which shows it) |
  | `ComplaintWorkStarted` | raiser (actor `startedBy`) | `COMPLAINT_WORK_STARTED`, `[title]` |
  | `ComplaintResolved` | raiser (actor `resolvedBy`) | `COMPLAINT_RESOLVED`, `[title]` |
  | `ComplaintRejected` | raiser (actor `rejectedBy`) | `COMPLAINT_REJECTED`, `[title, reason]` |
  | `ComplaintCommented` | author ≠ raiser → raiser; else assignee if present | `COMPLAINT_COMMENT`, `[title]` |
- `IdentityRecipients.optedIn`: contact present, `whatsappUpdates` true → `Recipient(phone without '+', language)`.
- `WhatsAppOtpSender implements OtpSender`, `@ConditionalOnProperty(name = "notification.whatsapp.login-codes", havingValue = "true")`; demo numbers keep the demo path (reuse `RandomOtpCodeSource::isDemo`).

- [ ] **Step 1:** `ComplaintNoticesTest` (call listener methods directly, fake `NotificationService` collaborators): each row of the table; staff assigning to self → raiser told, assignee not; raiser comments with no assignee → nobody; unknown complaint → nobody, no exception.
- [ ] **Step 2:** Run `mvn -pl app test -Dtest=ComplaintNoticesTest` → fail; implement.
- [ ] **Step 3:** Test the OTP bean choice: property unset → `LogOtpSender`; `true` → `WhatsAppOtpSender`.
- [ ] **Step 4:** `mvn clean verify` (whole build) → PASS.
- [ ] **Step 5:** Commit `"Tell raisers and assignees on WhatsApp; WhatsApp login codes behind a switch"`.

### Task 7: Web app: sign-up checkbox and Profile switch

**Files:**
- Modify: `frontend/src/app/core/session.ts` (user type: `whatsappUpdates?: boolean; language?: Lang`)
- Modify: `frontend/src/app/core/registrations.ts` or `api.ts` (add `setWhatsAppUpdates(on: boolean, language: Lang)` → `PUT identity/me/whatsapp`)
- Modify: `frontend/src/app/features/register/register.page.{ts,html}` (unticked checkbox; after a successful registration, call `setWhatsAppUpdates(true, currentLang)` if ticked)
- Modify: `frontend/src/app/features/profile/profile.page.ts` (switch bound to `whatsappUpdates`; one line explaining what is sent and that it can be turned off here)
- Modify: `frontend/public/i18n/{en,hi,mr}.json` (keys `whatsapp.optIn`, `whatsapp.explain`)

- [ ] **Step 1:** Add keys in all three languages (en: "Send me complaint updates on WhatsApp"; explain: "Only updates on complaints you raised or work on. Turn off here any time.").
- [ ] **Step 2:** Implement; follow `frontend/CLAUDE.md` (house components, accessibility: real `<input type="checkbox">`/switch with a label).
- [ ] **Step 3:** `cd frontend && npm test -- --watch=false && npx ng build` → PASS.
- [ ] **Step 4:** Commit `"Web app: opt in to WhatsApp updates at sign-up and in Profile"`.

### Task 8: Templates, deploy env and docs

**Files:**
- Create: `docs/whatsapp-templates.md` — the seven templates (category, en/hi/mr body text, button URL, sample values) to paste into WhatsApp Manager. Utility, short, no marketing words. Example en `complaint_resolved`: "Your complaint "{{1}}" is marked resolved. Please check and close it, or reopen it if it is not fixed." Hindi/Marathi marked "to be reviewed by a native speaker".
- Modify: `deploy/README.md` (env `WHATSAPP_ACCESS_TOKEN`, `WHATSAPP_PHONE_NUMBER_ID=1544419168744348`, `WHATSAPP_LOGIN_CODES=false`; how the platform owner grants a society admin with `curl -X POST .../api/identity/...roles` since there is no screen; the hand-run `UPDATE app_user SET platform_owner = ... WHERE phone = '<owner phone>'` with the number filled in only on the server)
- Modify: root `CLAUDE.md` (notification module in the table and structure; "Next step" item 3 → done/remaining; login codes wait for Meta business verification)

- [ ] **Step 1:** Write the three files.
- [ ] **Step 2:** `git grep` for the owner's phone number (ask the owner; never write it in a file) finds nothing.
- [ ] **Step 3:** `mvn clean verify` → PASS.
- [ ] **Step 4:** Commit `"Docs: WhatsApp templates, deploy env, CLAUDE.md"`.
