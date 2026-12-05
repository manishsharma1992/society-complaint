# Feed Moderation Alerts Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** When a post is submitted on the feed, the feed's own WhatsApp number alerts a fixed list of phones.

**Architecture:** `feed-app` reuses the `notification` module with its own env (token, phone number ID, alert
phones). `NotificationService` gains an alert to every configured phone; a `feed-app` integration listener calls it
after `PostSubmitted` commits, on another thread.

**Tech Stack:** Java, Spring Boot, `@Async` + `@TransactionalEventListener`, RestClient + MockRestServiceServer,
JUnit 5, AssertJ, Mockito, ArchUnit.

**Spec:** `docs/superpowers/specs/2026-12-05-feed-moderation-alerts-design.md`

## Global Constraints

- No phone number (other than test fakes like `919000000001`) or token in the repo, a log line or a commit; log
  phones masked only.
- The alert carries no author and no post text.
- Template name `feed_post_waiting`, language `en`, no body values, static URL button (so no button parameter).
- Env names: `WHATSAPP_ACCESS_TOKEN`, `WHATSAPP_PHONE_NUMBER_ID`, `WHATSAPP_ALERT_PHONES` (comma-separated).
- WhatsApp failing or slow never fails or delays submitting a post.
- `mvn clean verify` passes after every task, including the architecture tests (CLAUDE.md).
- Seva behaviour is unchanged: with `WHATSAPP_ALERT_PHONES` unset nobody is alerted.

## Review Focus

1. `WHATSAPP_ALERT_PHONES` with spaces, `+`, a trailing comma or an empty entry: each real number gets one alert,
   blanks are skipped (Task 1 test).
2. A template with no values and no button: the request to Meta has no `components` at all, not empty lists that
   Meta rejects (Task 1 test).
3. `feed-app` starting with notification on the classpath: a `Recipients` bean must exist or the app will not
   start; only the deploy's smoke test would catch it (Task 2 context test).
4. The alert listener runs after commit and off the request thread (`@Async` + `@EnableAsync` on `FeedApplication`).
5. Seva's complaint notices still send body values and the URL button exactly as before (existing client test).

---

### Task 1: Alerts in the notification module

**Files:**
- Modify: `notification/src/main/java/com/mycity/runwal/notification/domain/model/notice/NoticeKind.java`
- Modify: `notification/src/main/java/com/mycity/runwal/notification/application/service/NotificationService.java`
- Modify: `notification/src/main/java/com/mycity/runwal/notification/infrastructure/client/CloudApiWhatsAppClient.java`
- Modify: `notification/src/main/java/com/mycity/runwal/notification/infrastructure/config/NotificationConfig.java`
- Test: `notification/src/test/java/com/mycity/runwal/notification/application/service/NotificationServiceTest.java`
- Test: `notification/src/test/java/com/mycity/runwal/notification/infrastructure/client/CloudApiWhatsAppClientTest.java`

**Interfaces:**
- Produces: `NoticeKind.FEED_POST_WAITING` (template `feed_post_waiting`); constructor
  `NotificationService(Recipients recipients, WhatsApp whatsApp, List<String> alertPhones)`;
  `void NotificationService.alert(NoticeKind kind)`; property `notification.whatsapp.alert-phones`.
- `WhatsApp.sendTemplate(...)`: `buttonParam` may be `null` (no button component); an empty `bodyParams` means no
  body component.

- [ ] **Step 1: Write the failing tests**

In `NotificationServiceTest` (existing `service` field gets `List.of()` as alert phones; add a second service):

```java
@Test
void anAlertGoesToEveryAlertPhoneInEnglishWithoutValues() {
    NotificationService alerting = new NotificationService(user -> Optional.empty(),
            (to, template, params, button) -> sent.add(new Sent(to, template, params, button)),
            List.of(" +91 90000 00001", "", "919000000002 "));

    alerting.alert(NoticeKind.FEED_POST_WAITING);

    assertThat(sent).containsExactly(
            new Sent(new Recipient("919000000001", "en"), "feed_post_waiting", List.of(), null),
            new Sent(new Recipient("919000000002", "en"), "feed_post_waiting", List.of(), null));
}

@Test
void withoutAlertPhonesNobodyIsAlerted() {
    service.alert(NoticeKind.FEED_POST_WAITING);

    assertThat(sent).isEmpty();
}
```

In `CloudApiWhatsAppClientTest`, following `sendsTheTemplateWithBodyValuesAndTheButtonSuffix`:

```java
@Test
void aTemplateWithoutValuesOrButtonSendsNoComponents()
// expect POST /<phoneNumberId>/messages with JSON body (strict):
// {"messaging_product":"whatsapp","to":"919000000001","type":"template",
//  "template":{"name":"feed_post_waiting","language":{"code":"en"}}}
// call: client.sendTemplate(new Recipient("919000000001", "en"), "feed_post_waiting", List.of(), null)
```

- [ ] **Step 2: Run them to see them fail**

Run: `mvn -q -pl notification test`
Expected: compile errors (`FEED_POST_WAITING`, the 3-argument constructor, `alert`).

- [ ] **Step 3: Implement**

- `NoticeKind`: add `FEED_POST_WAITING` with Javadoc "To the feed's moderators: no params"; widen the enum's
  Javadoc from "what happened to a complaint" to "what someone is told".
- `NotificationService`: keep the alert phones as digits only (strip everything but `0-9`, drop empty entries);
  `alert(kind)` sends `kind.template()` with `List.of()` and button `null` to each, language `en`. Javadoc: "the
  alert phones agreed by asking for it; set on the server only".
- `CloudApiWhatsAppClient.sendTemplate`: build the `components` list from what is present (body only when
  `bodyParams` is non-empty, button only when `buttonParam != null`); leave the `components` key out when the list
  is empty.
- `NotificationConfig.notificationService`: add `@Value("${notification.whatsapp.alert-phones:}") String
  alertPhones`, split on `,`, pass the list.

- [ ] **Step 4: Run the tests**

Run: `mvn -q -pl notification verify`
Expected: BUILD SUCCESS (all notification tests, including the existing client test for complaint notices and the
ArchitectureTest).

- [ ] **Step 5: Commit**

```bash
git add notification
git commit -m "Notification: alert a fixed list of phones; templates without values or button"
```

### Task 2: Feed app sends the alert when a post is submitted

**Files:**
- Modify: `feed-app/pom.xml` (dependency `com.mycity.runwal:notification`, as in `app/pom.xml`)
- Modify: `feed-app/src/main/java/com/mycity/runwal/FeedApplication.java` (`@EnableAsync`, comment as in
  `SocietyApplication`)
- Modify: `feed-app/src/main/resources/application.yml` (block `notification.whatsapp` with `access-token:
  ${WHATSAPP_ACCESS_TOKEN:}`, `phone-number-id: ${WHATSAPP_PHONE_NUMBER_ID:}`, `alert-phones:
  ${WHATSAPP_ALERT_PHONES:}`; comment: the feed's own Meta app and number, never Seva's)
- Create: `feed-app/src/main/java/com/mycity/runwal/integration/FeedRecipients.java`
- Create: `feed-app/src/main/java/com/mycity/runwal/integration/FeedPostAlerts.java`
- Test: `feed-app/src/test/java/com/mycity/runwal/integration/FeedPostAlertsTest.java`

**Interfaces:**
- Consumes: `NotificationService.alert(NoticeKind)`, `NoticeKind.FEED_POST_WAITING` (Task 1);
  `com.mycity.runwal.feed.domain.event.PostSubmitted(PostId, SocietyId, Instant)`.
- Produces: `FeedRecipients implements Recipients` (always `Optional.empty()`: the feed has no per-user WhatsApp
  updates); `FeedPostAlerts.on(PostSubmitted)`.

- [ ] **Step 1: Write the failing tests**

```java
class FeedPostAlertsTest {
    @Test
    void aSubmittedPostAlertsTheModerators() {
        // NotificationService mocked; new FeedPostAlerts(notifications).on(new PostSubmitted(new PostId(...),
        //   new SocietyId(1), Instant.parse("2026-12-05T08:00:00Z")))
        // verify(notifications).alert(NoticeKind.FEED_POST_WAITING)
    }

    @Test
    void theFeedAppHasEverythingTheNotificationModuleNeeds() {
        // ApplicationContextRunner with FeedRecipients, FeedPostAlerts and the notification module's
        // configuration (component scan of com.mycity.runwal.notification), no WhatsApp properties:
        // context has a NotificationService and a FeedPostAlerts bean and started without failure
    }
}
```

Check how `PostId` is constructed in `feed` before writing the first test.

- [ ] **Step 2: Run them to see them fail**

Run: `mvn -q -pl feed-app -am test -Dtest=FeedPostAlertsTest -Dsurefire.failIfNoSpecifiedTests=false`
Expected: compile error (`FeedPostAlerts`, `FeedRecipients` missing).

- [ ] **Step 3: Implement**

- `FeedPostAlerts`: `@Component`, package-private, `@Async @TransactionalEventListener(fallbackExecution = true)
  void on(PostSubmitted event)` calling `notifications.alert(NoticeKind.FEED_POST_WAITING)`. Javadoc: after the
  commit and on another thread, so WhatsApp never slows or undoes a submission; carries neither author nor text.
- `FeedRecipients`: `@Component`, Javadoc "Notification's Recipients port in the feed app: nobody gets personal
  updates here, only the alert phones".
- pom, `@EnableAsync`, application.yml as listed under Files.

- [ ] **Step 4: Run the tests**

Run: `mvn -q -pl feed-app -am verify`
Expected: BUILD SUCCESS.

- [ ] **Step 5: Commit**

```bash
git add feed-app
git commit -m "Feed: alert the moderators on WhatsApp when a post is submitted"
```

### Task 3: Docs and the full build

**Files:**
- Modify: `deploy/README.md` (the WhatsApp paragraph: Seva's env as now; the feed's own env
  `WHATSAPP_ACCESS_TOKEN` (the feed's Meta app), `WHATSAPP_PHONE_NUMBER_ID=1552893907913751`,
  `WHATSAPP_ALERT_PHONES=+91...,+91...` (numbers only on the server); the `feed_post_waiting` template text from
  the spec, submitted in the feed's WhatsApp Manager)
- Modify: `CLAUDE.md` (the project-structure line `notification (Seva only, packaged into app)` and the stack /
  Next step WhatsApp lines: feed-app also packages `notification`, for moderation alerts only, with its own number)
- Modify: `feed/CLAUDE.md` (Moderation section: one line on the WhatsApp alert, pointing to the spec)

- [ ] **Step 1: Edit the three files as listed.**

- [ ] **Step 2: Full build**

Run: `mvn clean verify`
Expected: BUILD SUCCESS, all modules.

- [ ] **Step 3: Check nothing private went in**

Run: `git diff main --stat && git log -p main..HEAD | grep -E "\+91[0-9]{10}|EAA[A-Za-z0-9]{20}" | wc -l`
Expected: `0`.

- [ ] **Step 4: Commit**

```bash
git add deploy/README.md CLAUDE.md feed/CLAUDE.md
git commit -m "Docs: feed moderation alerts"
```
