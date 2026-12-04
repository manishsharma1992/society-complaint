# WhatsApp notifications and login codes (Garden City Seva)

Status: draft for approval, 2026-12-04

## Why
Both apps go public soon. Residents live in WhatsApp, not SMS, so Seva tells people about their complaints there
and sends login codes there. It must stay a personal, residents' effort, not a business: a spare Jio SIM in the
owner's name, no society SIM, no DLT entity. B2's tower politics make that a hard requirement.

## Goals
1. Complaint updates on WhatsApp to the people involved (list below), only for those who opted in.
2. Login codes on WhatsApp, once Meta allows it (business verification, see Constraints).
3. Only the platform owner (the owner's own number) can appoint or remove a society admin.

## Non-goals (now)
- The feed (runwalltdfakepromises.com): no WhatsApp, and never this number (it would link the two sites publicly).
- SMS fallback: it needs DLT, the same business-entity problem. Add only if residents cannot log in.
- Webhooks (delivery ticks, incoming replies, "STOP"): opt-out is a switch in the app.
- Admin over several societies: one society admin per society, any number of towers. Revisit when a second
  society joins.
- Logout changes: none.
- A message log, retries or an outbox table.

## Anti-goals (a failure even if it works)
- Anything on this number or Meta account that ties Seva to the feed.
- A message to someone who did not opt in, or a phone number shown to anyone new.
- Marketing in a utility template (Meta suspends numbers for it).

## Constraints
- Meta WhatsApp Cloud API, called directly over HTTPS (no reseller). Meta app "Garden City Seva".
  Test number: phone number ID 1555696727619307 (5 listed recipients only). Production (Jio):
  phone number ID 1544419168744348, WhatsApp Business Account 1863148831380868.
- Messages we start must use Meta-approved templates. Utility ~Rs 0.12-0.15 each + GST.
- Unverified business: at most 250 different recipients per 24 h, and **no authentication (login code)
  templates**. Login codes stay in the server log until the owner completes Meta business verification.
- Seva runs one JVM on a 1 GB server: no new service, no new infrastructure.
- Secrets from env only: `WHATSAPP_ACCESS_TOKEN` (permanent system-user token), `WHATSAPP_PHONE_NUMBER_ID`.
  Without the token, nothing is sent (log only), like the translate keys.

## Approaches considered
| | Approach | Trade-off | |
|---|---|---|---|
| A | New `notification` module packaged into `app`, Meta API called directly | Fits the one-JVM-per-site rule, no fees | **Picked** |
| B | Separate notification service | Second JVM does not fit 1 GB; no reason to split | Rejected |
| C | Reseller (Gupshup, AiSensy, ...) | Easier dashboard, but monthly fee + markup; same Meta account underneath | Rejected |

Login codes: owner picked **WhatsApp sends the code** (authentication template), accepting business verification
later. Rejected: resident sends a code to us (no verification needed, but unfamiliar), SMS (DLT).

## Design

### Who is told what (utility templates, each in en, hi and mr)
| Event | To | Template (params) |
|---|---|---|
| ComplaintAssigned | the resident who raised it | `complaint_assigned` (title, staff name) |
| ComplaintAssigned | the assignee | `job_assigned` (title, place: flat label or area) |
| ComplaintWorkStarted | the resident | `complaint_work_started` (title) |
| ComplaintResolved | the resident | `complaint_resolved` (title), asks them to check and close |
| ComplaintRejected | the resident | `complaint_rejected` (title, reason) |
| ComplaintCommented | raiser if someone else wrote, else the assignee | `complaint_comment` (title), no comment text |

Every template has a URL button to `https://gardencityseva.com/complaints/{id}`. Nobody is told about their own
action. Raised and closed send nothing (the raiser did it; auto-assignment follows a raise).
Login code: Meta's authentication template `login_code` with a copy-code button.

### Modules
- `notification` (new Maven module, Generic context, packaged in `app`; no schema, no Flyway):
  - `application.service.NotificationService`: `notify(UserId, NotificationKind, params, complaintId)` looks up the
    recipient through a port, skips if not opted in, sends; `sendLoginCode(phone, code)`.
  - ports: `Recipients` (phone, opted in, language for a `UserId`), `WhatsApp` (send a template).
  - `infrastructure.client.CloudApiWhatsApp`: Spring `RestClient` POST to
    `graph.facebook.com/v<n>/{phoneNumberId}/messages`. One attempt; failures logged, never thrown into the
    caller. `shortcut: no retry/outbox, add one if sends are lost in practice`.
  - Runs after commit and off the request thread (`@Async` on the listener), so Meta's latency or an outage never
    slows or fails a complaint change.
- `integration` (in `app`):
  - listener on the complaint events above: loads the complaint's raiser, assignee, title and place through a small
    core query that skips the caller access check (there is no caller), then calls `NotificationService`.
  - `IdentityRecipients` answers `Recipients` from identity.
  - `WhatsAppOtpSender` implements identity's `OtpSender`; chosen only when `notification.whatsapp.login-codes=true`
    (after Meta approves `login_code`), otherwise `LogOtpSender` stays.
- `identity`:
  - `app_user` gets `whatsapp_updates_at TIMESTAMPTZ NULL` (consent time; null = off) and `language`
    (`en`/`hi`/`mr`, default `en`). Domain methods `optInToWhatsApp(now)`, `optOutOfWhatsApp()`, `prefer(language)`.
  - Endpoint `PUT /identity/me/whatsapp` (on/off, language from the web app's current language).
  - Granting or revoking `SOCIETY_ADMIN` requires the stored user to be platform owner (not the token).
    Other roles stay with the society admin.
  - `platform_owner` moves to the owner's own number by one hand-run `UPDATE` on the Seva database after the owner
    signs up with it, not a committed migration, so the personal number stays out of git (demo user 1 loses it
    when the demo users are removed before launch).
- Frontend (`frontend/`):
  - Sign-up: an unticked checkbox "Send me complaint updates on WhatsApp" (three languages).
  - Profile: the same switch, with one line on what is sent and how to stop.
  - Manage roles: "Society admin" offered only to the platform owner.

### Privacy (DPDP)
Only the raiser and assignee get messages, about their own complaint. Phone numbers stay in identity; the
notification module gets them only to send. No comment text, no other residents' names beyond the assigned staff
member's name (already visible in the app). Consent time is stored; opting out takes effect on the next event.

### Meta setup the owner does (not code)
1. Submit the six utility templates in WhatsApp Manager, in en, hi and mr (texts in the plan).
2. Later: Meta business verification, then the `login_code` authentication template, then set
   `notification.whatsapp.login-codes=true`.
3. Put `WHATSAPP_ACCESS_TOKEN` and `WHATSAPP_PHONE_NUMBER_ID` in the Seva server's env.

### Tests
- Domain: opt-in/out and language on `AppUser`; owner-only society-admin grant.
- `CloudApiWhatsApp` against `MockRestServiceServer` (request body shape, failure logged not thrown).
- Integration listener: right recipient per event, nobody told about their own action, opted-out skipped.
- ArchUnit runs on the new module; `mvn clean verify` passes after each step.

## Builder's calls (made by me, correct if wrong)
- Template names and parameters above; exact wording comes in the plan, kept short and non-promotional.
- Language is the one the web app shows when the user turns updates on.
- Existing users start opted out; they turn it on in Profile.
- One attempt per message, no retry.

## Open risk
Meta may refuse production sends while the Meta app is unpublished. The first real send tells us; if so,
publishing the app (privacy policy URL, app review) becomes a step.
