# Feed login by sending a code on WhatsApp (design)

## Why

Real people cannot log in to runwalltdfakepromises.com today: their login code only goes to the server log, and only
the demo numbers (9000000001-4 with `OTP_DEMO_CODE`) work. The usual fix, Meta sending the code, needs an
authentication template, which needs Meta business verification, which needs a registered business. The feed has
none on purpose (a personal effort, tower politics). So the direction is reversed: the person sends a code *to* the
feed's WhatsApp number from their own WhatsApp. WhatsApp has already verified their number, so a message from it
proves the phone is theirs. Messages a person sends first need no template, no verification and cost nothing, and
the reply within 24 hours is free-form and free.

## Goals

- On the feed's login page, "Log in with WhatsApp" opens WhatsApp with a message already typed, e.g.
  `Log me in to runwalltdfakepromises.com: K7P2-9XQM`. The person taps Send; the page logs them in by itself within
  a few seconds. No phone number typed. On a computer, WhatsApp shows its QR code to continue on the phone.
- The result is the same as today's code login: a new number becomes a VERIFIED user (then registers for a flat as
  now); a known number gets its session. Same token, but 7 days instead of 30 (a phished "send this code" login cannot be revoked); renewing never extends it.
- WhatsApp replies to each login: success, or that the code has expired.

## Non-goals

- Seva. Login lives in the shared `identity` module, so Seva can switch this on later with its own webhook and
  config; this design only turns it on for the feed.
- Any other incoming messages: chat, questions or replies to moderation alerts are ignored.
- Removing the old code login: it stays as a secondary "Log in with a code" path (demo numbers, and admins who can
  read the server log).

## Anti-goals (a failure even if it works)

- **Anyone who is not Meta can make the server believe a message arrived.** Every incoming message must carry a
  valid `X-Hub-Signature-256` (HMAC-SHA256 of the raw body with the Meta app secret), checked in constant time.
  Without the secret configured, the webhook accepts nothing.
- A code that works twice, after 5 minutes, or in a browser other than the one that asked for it.
- The feed and Seva sharing a number, a token or a Meta app.
- A phone number, token, app secret or code in the repo, a log line (masked phones only) or the chat.
- The feed's anonymity rules weakened: nothing here touches posts or authors.

## Approaches

- **A. One tap with a prefilled WhatsApp message (chosen).** Described below.
- B. Type your number, then copy a code into WhatsApp by hand: the same trust, more typing, more mistakes.
- C. Wait for Meta business verification and send codes the usual way: blocked for the feed.

## How it works

1. **Ask.** `POST /identity/login/whatsapp` (public). The server makes a login request: a random secret request id
   (at least 128 bits, only for this browser) and a short code shown to the person (8 characters from an alphabet
   without look-alikes, e.g. `K7P2-9XQM`), valid 5 minutes. It answers with the request id, the code, the seconds
   it stays valid and the `https://wa.me/<feed number>?text=<prefilled message>` link.
2. **Send.** The person taps the link and sends the message from WhatsApp.
3. **Receive.** Meta posts the message to the webhook. After the signature check, the server reads the sender
   (`from`, digits with country code) and looks for a code in the text. A pending, unexpired, unused code: the
   request is confirmed for that phone (a new number becomes a VERIFIED user, as with code login), and WhatsApp
   replies "You're logged in to runwalltdfakepromises.com on the device that showed this code. If that wasn't
   you, ignore this message and tell the moderators." A code-shaped text that matches nothing: reply that it has
   expired and to tap "Log in with WhatsApp" again. Anything else: ignored. Meta may deliver a message twice; a used
   code does nothing the second time.
4. **Collect.** The page asks `GET /identity/login/whatsapp/{requestId}` every 2 seconds: pending, expired, or the
   session (token, expiry, user) exactly as code login returns it. The token is issued at this moment, for the
   confirmed user, and the request is then gone, so the session can be collected once.

Only Indian mobile numbers are accepted, as everywhere in the app (`PhoneNumber`); another sender gets a reply
saying so.

## Who is responsible for what

- **`notification`** owns everything Meta-specific, now in both directions: the webhook (Meta's `GET` verification
  with the verify token, and the signed `POST`), reading Meta's message format, and sending a free-form text reply
  (new, next to template messages). It hands each incoming text on through a new outbound port (sender phone,
  text) and gets back the reply to send, if any. It gains a REST controller, so the architecture rules it skipped
  for lack of an interfaces layer come back.
- **`identity`** owns the login: login requests, codes, expiry, single use, creating the VERIFIED user and issuing
  the token. It knows nothing about Meta.
- **`feed-app` `integration`** answers notification's incoming-message port by calling identity, the way
  `FeedPostAlerts` connects them for alerts.
- **Web app (feed build only):** "Log in with WhatsApp" as the main button, the code shown while it waits, and
  "Log in with a code" below for the old form. Seva's build is unchanged. Texts in en, hi and mr.

## Constraints

- Pending login requests live in the server's memory: they last 5 minutes and each site is one server. A restart
  drops them (the person taps again). At most 3 pending per address (Nginx's `X-Real-IP`, the way the feed already
  tells visitors apart for reports) and 500 in all; beyond either, asking answers "too many, try again shortly"
  (429). The per-address limit keeps one script from using up the 500 and locking everyone out, which matters on a
  site the builder may not like. Expired ones are cleared as they are met. *(Builder check; my call.)*
- The webhook is under the public login paths or gets its own public path in `feed-app`'s security config; it
  answers Meta quickly (well under Meta's timeout) and always 200 once the signature is valid, so Meta does not
  retry.
- The login number is the feed's one WhatsApp number, the same that sends the moderation alerts (phone number ID
  `1552893907913751`); replies go out through the same sender and token. Without the token, logins still work and
  the replies are only logged. *(My call.)*
- Replies come in the language the login page was in (en, hi or mr): the page sends its language with the request,
  which keeps it until the reply. *(My call; texts humanized, Hindi and Marathi reviewed by a native speaker.)*
- New env on the feed server only: `WHATSAPP_APP_SECRET` (Meta app, Settings, Basic), `WHATSAPP_VERIFY_TOKEN` (a
  random string we choose and type into Meta's webhook form), `WHATSAPP_LOGIN_NUMBER` (the feed's number in digits,
  for the wa.me link). Without them, WhatsApp login is off: asking answers "not available" and the page shows only
  the code form.
- `mvn clean verify` and the frontend tests and `build:sites` pass; the ArchUnit rules stay strict.

## The owner does in Meta (after deploy)

1. Copy the App secret (feed Meta app, App settings, Basic) into the feed server's env.
2. WhatsApp, Configuration, Webhook: callback URL `https://runwalltdfakepromises.com/api/<webhook path>`, verify
   token as in the env; then subscribe the `messages` field.
3. Likely: switch the Meta app from Development to Live, which asks for a privacy policy URL (the feed has one).
   Development apps may not receive messages from ordinary users.

## Risks

- **Someone tricks a person into sending the trickster's code** and is then logged in as that person. Every login
  of this kind has it. Limited by: one-time 5-minute codes bound to the asking browser, the prefilled text naming
  the site and saying "log me in", and the instant WhatsApp reply. Accepted.
- Meta has announced usernames that may hide a sender's phone number from businesses. If a message arrives without
  a phone number, the person is told to log in with a code; check Meta's current webhook format when building.
- A Meta app in Development mode may receive no messages from ordinary users (see above).

## Left to the builder

Endpoint and class names, the webhook path, the exact code alphabet and regex, response shapes and status codes
beyond those named, how the 2-second polling stops (on success, expiry or leaving the page), test shapes (follow
the existing identity and notification tests), and the web app texts' wording (then humanized and translated).
