# Approving sign-ups from WhatsApp (Garden City Seva, short design)

Status: approved by the owner on 2026-12-19.

**Why.** A new resident waits until an admin happens to open the Sign-ups screen. The owner wants a WhatsApp message
for each sign-up, and to approve it right there.

**Goal.** When someone signs up, every society admin and the platform owner gets a WhatsApp message with the
person's name, flat and phone number, and can approve in the chat after one confirmation.

**Non-goals.** Rejecting in the chat (it needs a written reason: done in the app). Alerting tower admins. Answering
typed messages. Reminders. Telling the resident about the decision. Anything on the feed.

**Anti-goals (a failure even if it works).**
- Someone who is not an admin at that moment approves a sign-up, e.g. from a forwarded message.
- A single wrong tap lets a person in.
- Someone is approved but not linked to their flat.
- A name or phone number of a sign-up ends up in a log line.
- A slow or failed WhatsApp call delays or breaks a sign-up.

## What they see
```
New sign-up at Garden City Seva.          (1) template, to each admin
Name: Asha Patil
Flat: B2-503
Phone: +919876543210
Please check the details before approving.
[ Approve ]   [ Open in app ]

Approve Asha Patil for flat B2-503?       (2) reply to Approve
[ Yes, approve ]   [ Cancel ]

Approved. Asha Patil can now use Seva.    (3) reply to Yes, approve
```
Cancel: "Not approved. The sign-up is still waiting." Already decided, or the person has since signed up for another
flat: "This sign-up is no longer waiting." Open in app goes to `https://gardencityseva.com/signups`.

## Approaches
| | Approach | Trade-off | |
|---|---|---|---|
| A | Buttons in the chat, with a confirmation | Seva must receive messages from Meta: more code and a one-time setup | **Picked by the owner** |
| B | One button that opens the Sign-ups screen | Smallest, but leaves WhatsApp and may need a login | Not picked |
| C | A link that approves without login | Anyone it is forwarded to could approve | Ruled out |

## Decided by the owner
The message shows name, flat and phone number. Approving asks for a confirmation. Society admins and the platform
owner are both told and can both approve.

## Design
1. **Who may decide (`identity`).** The platform owner may now see, approve and reject sign-ups, as the society admin
   can; the web app offers them the Sign-ups screen. Granting roles does not change.
2. **Alert (`app`, `notification`).** `integration` listens for `RegistrationSubmitted` after the commit,
   asynchronously, like `ComplaintNotices`. It asks Identity who may approve for that society and Residency for the
   flat's label. One message per person, even when they hold both roles, in their own language.
3. **Opt-in.** Only admins whose WhatsApp updates switch (Profile) is on. Its explanation changes to mention
   sign-ups for those who approve them.
4. **Template** `signup_waiting`, category Utility, in `en`, `hi`, `mr`: three body values, a quick-reply button
   Approve and a fixed-URL button. The WhatsApp client learns to send a quick-reply value and a message with buttons.
5. **Webhook.** Seva opens the existing `/notification/whatsapp/webhook` to Meta. It already checks Meta's signature,
   our own phone number ID and repeated deliveries; it learns to read button taps. Typed texts are still ignored.
6. **Each tap is checked again.** The sender's number must belong to an ACTIVE society admin of that society, or the
   ACTIVE platform owner, in the database at that moment; anyone else gets no answer. A button carries only the
   society, user and flat IDs, and all three must match a sign-up that is still waiting, so an old message cannot
   approve a newer sign-up for another flat. Only Yes, approve changes anything.
7. **Linking the flat (`residency`).** Today this needs a logged-in society admin, which a WhatsApp tap does not have
   (nor does a platform owner who is not society admin). `ApprovedResidentLinker` gets its own Residency method for an
   approval already decided by Identity, not reachable over REST. Approvals in the app use it too.
8. **Privacy policy** (three languages): a sign-up's name, flat and phone number go to the society's admins on
   WhatsApp (Meta).
9. `CLAUDE.md`, `docs/whatsapp-templates.md` and `deploy/README.md` are updated to match.

## Tests
- Identity: platform owner can approve; resident, tower admin, a removed admin and an unknown number cannot.
- Taps: Approve alone changes nothing; confirm approves; a second confirm, a changed flat and a repeated delivery do
  nothing more.
- Approving by WhatsApp links the flat (the whole path, without a logged-in user).
- Webhook: a tap with a bad signature is refused; typed texts still get no answer.
- A failing WhatsApp call does not break the sign-up.

## Rollout
1. A native speaker approves the Hindi and Marathi texts (template, replies, switch, privacy policy).
2. Submit the templates. If Meta files them as Marketing, stop and decide again.
3. Owner: put `WHATSAPP_APP_SECRET` and `WHATSAPP_VERIFY_TOKEN` in Seva's `complaint.env`.
4. Deploy the backend, then the web app.
5. Owner: in Seva's Meta app register `https://gardencityseva.com/api/notification/whatsapp/webhook` with that verify
   token and subscribe to `messages`. The app may have to be switched to Live.
6. Owner: turn on WhatsApp updates in Profile, then try it with a second phone.

To undo: unsubscribe the webhook. Alerts still arrive and Open in app still works; approving stays in the app.

## Known limits
- The message stays in the admin's WhatsApp, with the person's phone number, after the decision.
- Other admins are not told when someone has decided; they find out when they tap.
- Whoever holds an admin's unlocked phone can approve, as in the app.

## Left to the builder
Names of classes and methods, the format of the button values, and the final wording before the language review.
