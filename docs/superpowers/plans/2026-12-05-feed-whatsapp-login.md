# Feed WhatsApp Login Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** People log in to the feed by sending a one-time code to the feed's WhatsApp number from their own WhatsApp.

**Architecture:** `identity` owns login requests (an in-memory aggregate), their codes, limits and sessions;
`notification` owns everything Meta-specific (signed webhook, reading messages, free-form replies) and hands each
incoming text to a port; `feed-app` `integration` answers that port with identity; `app` answers it with nothing.
The feed web app gets a "Log in with WhatsApp" button that polls until the login is confirmed.

**Tech Stack:** Java, Spring Boot (MVC, RestClient, Jackson), HMAC-SHA256 (`javax.crypto`), JUnit 5, AssertJ,
Mockito, MockMvc, MockRestServiceServer, ArchUnit; Angular, Transloco, Vitest.

**Spec:** `docs/superpowers/specs/2026-12-05-feed-whatsapp-login-design.md`

## Global Constraints

- Every webhook `POST` needs a valid `X-Hub-Signature-256: sha256=<hex>` (HMAC-SHA256 of the raw body with
  `notification.whatsapp.app-secret`), compared in constant time; with no secret configured nothing is accepted.
- Codes: 8 characters from `ABCDEFGHJKMNPQRSTUVWXYZ23456789`, shown as `XXXX-XXXX`, valid 5 minutes, single use;
  matched in a message case-insensitively, with or without the hyphen or a space in the middle.
- Request id: at least 128 random bits (`SecureRandom`), URL-safe; only the browser that asked knows it.
- Limits: at most 3 pending requests per client address (`HttpServletRequest.getRemoteAddr()`, real behind Nginx
  as in `PublicFeedController`) and 500 in all; beyond either, 429 via the existing `TooManyCodesException`.
- A new number becomes a VERIFIED user exactly as in `OtpLoginService.verify`; sessions last
  `OtpLoginService.SESSION_VALIDITY`; the token is issued when the browser collects, once.
- Only Indian mobiles (`PhoneNumber.parse("+" + from)`); others get a reply saying so.
- Prefilled message: `Log me in to <site>: <code>`; `<site>` from `identity.whatsapp-login.site`
  (`runwalltdfakepromises.com` in `feed-app`). Off unless `identity.whatsapp-login.number`
  (`WHATSAPP_LOGIN_NUMBER`) is set: asking answers 503.
- Replies (English; hi and mr written in the same plain style, marked for native review), `<site>` substituted:
  - confirmed: `You're logged in to <site> on the device that showed this code. If that wasn't you, ignore this message and tell the moderators.`
  - unknown, used or expired code: `That login code has expired or was already used. Tap "Log in with WhatsApp" again on <site>.`
  - not an Indian mobile: `Only Indian mobile numbers can log in to <site>.`
  Confirmed replies use the request's language; the other two are English. Messages without a code get no reply.
- Never log a phone unmasked, a code, a request id, a token or the app secret.
- `mvn clean verify`, `npm test` and `npm run build:sites` (in `frontend/`) pass after the last task; ArchUnit stays
  strict (CLAUDE.md).

## Review Focus

1. A forged webhook (no signature, a wrong one, a signature over a different body, or the secret unset) confirms
   nothing and gets 403 (Task 2 tests).
2. A code used twice, after 5 minutes, or collected with another request id: refused (Task 1 tests).
3. Seva (`app`) still starts with the webhook controller on its classpath, and answers its webhook with refusal
   (Task 3 context test).
4. One address cannot use up the 500 (Task 1 test: the 4th request from one address is refused while another
   address still gets one).
5. Meta delivering the same message twice, a status-only webhook (no `messages`), and a code inside other text
   (`hi, Log me in ...: k7p2 9xqm thanks`) all behave as the spec says (Task 2 and Task 1 tests).

---

### Task 1: Login requests in identity

**Files:**
- Create: `identity/src/main/java/com/mycity/runwal/identity/domain/model/whatsapplogin/WhatsAppLogin.java`
  (aggregate root), `WhatsAppLoginRepository.java` (domain repository), `LoginCode.java` (value object: parse a code
  out of a text, format `XXXX-XXXX`)
- Create: `identity/src/main/java/com/mycity/runwal/identity/infrastructure/persistence/WhatsAppLoginRepositoryAdapter.java`
  (in memory; `// shortcut: one server per site; persist if the site ever runs on two`)
- Create: `identity/src/main/java/com/mycity/runwal/identity/application/service/WhatsAppLoginService.java`,
  `WhatsAppLoginUnavailableException.java`
- Create: `identity/src/main/java/com/mycity/runwal/identity/application/command/StartWhatsAppLoginCommand.java`
  (`String language, String address`), `application/query/WhatsAppLoginStartedView.java`
  (`String requestId, String code, long expiresInSeconds, String link`), `application/query/WhatsAppLoginStatusView.java`
  (`String status /* PENDING, EXPIRED, LOGGED_IN */, SessionView session /* null unless LOGGED_IN */`)
- Create: `identity/src/main/java/com/mycity/runwal/identity/application/port/LoginCodeSource.java` (random code and
  request id; `infrastructure.security.SecureRandomLoginCodeSource` implements it)
- Modify: `identity/src/main/java/com/mycity/runwal/identity/interfaces/rest/LoginController.java`
  (`POST /login/whatsapp` body `{language}`, `GET /login/whatsapp/{requestId}`),
  `IdentityApiExceptionHandler.java` (unavailable -> 503)
- Test: `identity/src/test/java/com/mycity/runwal/identity/domain/WhatsAppLoginTest.java`,
  `application/service/WhatsAppLoginServiceTest.java`, `interfaces/rest/IdentityControllersTest.java`

**Interfaces:**
- Produces: `WhatsAppLoginStartedView WhatsAppLoginService.start(StartWhatsAppLoginCommand)`;
  `WhatsAppLoginStatusView WhatsAppLoginService.collect(String requestId)`;
  `Optional<String> WhatsAppLoginService.confirm(String fromDigits, String text)` (the reply to send, if any);
  properties `identity.whatsapp-login.number`, `identity.whatsapp-login.site`.
- REST: `POST /identity/login/whatsapp` -> 201 `{requestId, code, expiresInSeconds, link}` / 429 / 503;
  `GET /identity/login/whatsapp/{requestId}` -> 200 `{status, session?}` where `session` has the shape of
  `/identity/login/verify`'s response; an unknown id answers `EXPIRED`.
- `link` = `https://wa.me/<number>?text=<URL-encoded prefilled message>`.

- [ ] **Step 1: Write the failing tests** (names and what they assert; values from Global Constraints)
  - `WhatsAppLoginTest`: `aCodeConfirmsOnce` (second confirm refused); `aCodeExpiresAfterFiveMinutes`;
    `codesAreFoundInsideOtherText` (`"hi, Log me in to x: k7p2 9xqm thanks"` -> `K7P2-9XQM`; `"hello"` -> empty);
    `codesUseNoLookAlikes` (no `0 O 1 I L` in a generated code).
  - `WhatsAppLoginServiceTest` (fake repository, fixed clock, fake code source, fake token issuer as in the other
    identity service tests): `startGivesACodeAndAWhatsAppLink` (link text `Log me in to runwalltdfakepromises.com:
    K7P2-9XQM`, URL-encoded); `withoutANumberWhatsAppLoginIsUnavailable`; `oneAddressGetsThreeAtATime` (4th from
    the same address throws `TooManyCodesException`, another address still succeeds); `noMoreThan500Pending`;
    `aConfirmedLoginIsCollectedOnce` (collect -> `LOGGED_IN` with a session for the sender, then `EXPIRED`);
    `aNewNumberBecomesAVerifiedUser`; `theReplyIsInThePagesLanguage` (`mr` request -> Marathi confirmed text);
    `anUnknownCodeGetsTheExpiredReply`; `aMessageWithoutACodeGetsNoReply`; `aForeignNumberIsRefused`
    (`from = "14155550100"` -> not-Indian reply, nothing confirmed); `pendingUntilConfirmed`.
  - `IdentityControllersTest`: `startingAWhatsAppLogin` (201 + JSON fields), `collectingAPendingLogin`,
    `whatsAppLoginOffAnswers503`.
- [ ] **Step 2: Run them to see them fail**
  Run: `mvn -q -pl identity test` — Expected: compile errors for the new types.
- [ ] **Step 3: Implement** to the signatures above; `confirm` is `@Transactional` (it may create a user),
  `collect` issues the token through the existing `AccessTokenIssuer`. Expired requests are dropped when met
  (start, confirm, collect). Reply texts live in the application service, keyed by `Language`.
- [ ] **Step 4: Run the tests**
  Run: `mvn -q -pl identity verify` — Expected: BUILD SUCCESS, ArchitectureTest included.
- [ ] **Step 5: Commit** — `git commit -m "Identity: log in by sending a code on WhatsApp"`

### Task 2: Meta webhook and replies in notification

**Files:**
- Create: `notification/src/main/java/com/mycity/runwal/notification/interfaces/rest/WhatsAppWebhookController.java`
  (`GET` and `POST /whatsapp/webhook`; Meta's JSON read into the controller's own records)
- Create: `notification/src/main/java/com/mycity/runwal/notification/infrastructure/config/NotificationWebConfig.java`
  (path prefix `/notification`, as `IdentityWebConfig`)
- Create: `notification/src/main/java/com/mycity/runwal/notification/application/port/IncomingMessages.java`
  (`Optional<String> replyTo(String fromDigits, String text)`), `application/port/WebhookSignature.java`
  (`boolean isGenuine(byte[] body, String header)`), `infrastructure/security/HmacWebhookSignature.java`
- Create: `notification/src/main/java/com/mycity/runwal/notification/application/service/IncomingMessageService.java`
  (`void receive(String fromDigits, String text)`: asks the port, sends the reply with `WhatsApp.sendText`)
- Modify: `application/port/WhatsApp.java` (add `void sendText(Recipient to, String text)`),
  `infrastructure/client/CloudApiWhatsAppClient.java`, `infrastructure/messaging/LogOnlyWhatsApp.java`,
  `infrastructure/config/NotificationConfig.java` (app secret, verify token)
- Modify: `notification/src/test/java/com/mycity/runwal/notification/ArchitectureTest.java` (add back LAYER-01 and
  every NAME rule about controllers now that an interfaces layer exists; update the comment)
- Test: `infrastructure/client/CloudApiWhatsAppClientTest.java`, `infrastructure/security/HmacWebhookSignatureTest.java`,
  `interfaces/rest/WhatsAppWebhookControllerTest.java`, `application/service/IncomingMessageServiceTest.java`

**Interfaces:**
- Consumes: nothing from Task 1 (the port keeps notification free of identity).
- Produces: port `IncomingMessages`; `WhatsApp.sendText`; endpoint `/notification/whatsapp/webhook`; properties
  `notification.whatsapp.app-secret` (`WHATSAPP_APP_SECRET`), `notification.whatsapp.verify-token`
  (`WHATSAPP_VERIFY_TOKEN`).

- [ ] **Step 1: Write the failing tests**
  - Client: `sendsAFreeFormText` (strict JSON `{"messaging_product":"whatsapp","to":"919000000001","type":"text",
    "text":{"body":"Hi"}}`); a failed send is logged, not thrown (as the template tests).
  - Signature: `aSignatureOverTheBodyIsGenuine`, `aWrongOrMissingSignatureIsNot`, `aSignatureOverAnotherBodyIsNot`,
    `withoutASecretNothingIsGenuine`.
  - Controller (`MockMvc`, signature and service mocked): `metaVerifiesTheWebhook` (GET with `hub.mode=subscribe`,
    matching `hub.verify_token` -> 200 body = `hub.challenge`; wrong token or no configured token -> 403);
    `aSignedMessageIsHandedOn` (Meta's text-message JSON -> `receive("919000000001", "Log me in ...")`, 200);
    `anUnsignedPostIsRefused` (403, service never called); `statusUpdatesAreIgnored` (JSON with `statuses` only ->
    200, nothing called); `nonTextMessagesAreIgnored` (an image message -> 200, nothing called); `aMessageWithoutAPhoneIsIgnored` (no
    `from`, e.g. a username-only sender -> 200, nothing called; the spec's "use a code" reply is not possible without
    a number to answer).
  - Service: `theReplyGoesBackToTheSender` (port answers "ok" -> `sendText(new Recipient("919000000001","en"),"ok")`),
    `noReplyNoMessage`.
- [ ] **Step 2: Run them to see them fail** — `mvn -q -pl notification test` — Expected: compile errors.
- [ ] **Step 3: Implement.** The controller takes the raw body (`@RequestBody byte[]`) so the signature covers
  exactly what Meta sent, checks it before parsing, and answers 200 to every genuine post (Meta retries otherwise).
- [ ] **Step 4: Run the tests** — `mvn -q -pl notification verify` — Expected: BUILD SUCCESS incl. ArchitectureTest.
- [ ] **Step 5: Commit** — `git commit -m "Notification: Meta webhook for incoming messages, free-form replies"`

### Task 3: Wiring in both apps

**Files:**
- Create: `feed-app/src/main/java/com/mycity/runwal/integration/WhatsAppLoginMessages.java` (`IncomingMessages`
  answered by `WhatsAppLoginService.confirm`)
- Create: `app/src/main/java/com/mycity/runwal/integration/NoIncomingMessages.java` (Seva: no reply to anything)
- Modify: `feed-app/src/main/java/com/mycity/runwal/security/WebSecurityConfig.java` (permit
  `/notification/whatsapp/webhook`), `feed-app/src/main/resources/application.yml` (`app-secret`, `verify-token`,
  `identity.whatsapp-login.number: ${WHATSAPP_LOGIN_NUMBER:}`, `identity.whatsapp-login.site:
  runwalltdfakepromises.com`)
- Test: `feed-app/src/test/java/com/mycity/runwal/integration/WhatsAppLoginMessagesTest.java`,
  `feed-app/src/test/java/com/mycity/runwal/integration/FeedPostAlertsTest.java` (context test also needs the new
  port), `app/src/test/java/com/mycity/runwal/integration/NoIncomingMessagesTest.java`,
  `feed-app/src/test/java/com/mycity/runwal/security/WebSecurityConfigTest.java`

**Interfaces:**
- Consumes: `WhatsAppLoginService.confirm` (Task 1), `IncomingMessages` (Task 2).

- [ ] **Step 1: Write the failing tests:** `aLoginMessageIsConfirmedAndAnswered` (delegates, returns the reply);
  in both apps an `ApplicationContextRunner` with the notification module scanned plus the app's integration beans
  starts and has exactly one `IncomingMessages`; feed security: `theWebhookIsPublic` (POST without a token is not 401).
- [ ] **Step 2: Run** — `mvn -q -pl feed-app,app -am test -Dtest='WhatsAppLoginMessagesTest,NoIncomingMessagesTest,FeedPostAlertsTest,WebSecurityConfigTest' -Dsurefire.failIfNoSpecifiedTests=false` — Expected: compile errors.
- [ ] **Step 3: Implement** as listed.
- [ ] **Step 4: Run** the same command — Expected: BUILD SUCCESS.
- [ ] **Step 5: Commit** — `git commit -m "Feed: WhatsApp login wired in; Seva ignores incoming messages"`

### Task 4: Feed login page

**Files:**
- Modify: `frontend/src/app/core/session.ts` (`startWhatsAppLogin(language): Observable<WhatsAppLoginStarted>`,
  `whatsAppLoginStatus(requestId): Observable<WhatsAppLoginStatus>` storing the session when `LOGGED_IN`)
- Modify: `frontend/src/app/features/login/login.page.{ts,html,css}`: in the feed build (`!HAS_COMPLAINTS`, gated
  as the Seva-only texts are, so `build:sites` stays clean) a third step `'whatsapp'`: main button "Log in with
  WhatsApp"; then the code large, an "Open WhatsApp" link (`link`, new tab on desktop), a waiting line, polling every
  2 s until `LOGGED_IN` (go to `/`), `EXPIRED` (message + try again) or leaving the page; "Log in with a code" opens
  the existing phone step. A 503 hides the WhatsApp button for this visit.
- Modify: `frontend/public/i18n/{en,hi,mr}.json` (`login.whatsapp.*` texts; the feed's `login.phoneHelp` no longer
  promises an SMS)
- Test: `frontend/src/app/features/login/login.page.spec.ts` (create if missing, following the other page specs)

- [ ] **Step 1: Write the failing tests:** `feedLoginStartsWithWhatsApp` (button shown; click -> code and link
  shown); `aConfirmedLoginGoesHome` (status `LOGGED_IN` -> router to `/`); `anExpiredCodeOffersTryAgain`;
  `whatsAppUnavailableShowsTheCodeForm` (503).
- [ ] **Step 2: Run** — `cd frontend && npm test -- login` — Expected: failures.
- [ ] **Step 3: Implement.** Texts written plainly (humanizer rules), Hindi and Marathi marked for native review in
  the commit message.
- [ ] **Step 4: Run** — `cd frontend && npm test && npm run build:sites` — Expected: all pass.
- [ ] **Step 5: Commit** — `git commit -m "Feed login page: log in with WhatsApp"`

### Task 5: Docs and the full build

**Files:**
- Modify: `deploy/README.md` (feed WhatsApp paragraph: `WHATSAPP_APP_SECRET`, `WHATSAPP_VERIFY_TOKEN`,
  `WHATSAPP_LOGIN_NUMBER`; the owner's Meta steps from the spec with callback URL
  `https://runwalltdfakepromises.com/api/notification/whatsapp/webhook`, field `messages`, app Live)
- Modify: `CLAUDE.md` (Login line and the `notification` line: the feed logs in by WhatsApp message; the
  notification REST API is the webhook), `feed/CLAUDE.md` (one line under login or moderation pointing to the spec)

- [ ] **Step 1: Edit as listed.**
- [ ] **Step 2: Full build** — `mvn clean verify` and `cd frontend && npm test && npm run build:sites` — Expected:
  all pass.
- [ ] **Step 3: Nothing private** — `git log -p main..HEAD | grep -cE "\+91[0-9]{10}|EAA[A-Za-z0-9]{20}"` — Expected `0`.
- [ ] **Step 4: Commit** — `git commit -m "Docs: feed WhatsApp login"`
