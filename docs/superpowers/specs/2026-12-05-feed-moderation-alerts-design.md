# Feed moderation alerts on WhatsApp (short design)

**Why.** Posts on runwalltdfakepromises.com wait in the moderation queue until a society admin happens to look.
The owner and the secretary (both society admins on the feed) want a WhatsApp message the moment a post is
submitted, so they can approve or reject it quickly.

**Goal.** When a post is submitted for review, the feed's own WhatsApp number sends a short alert to a fixed list
of phone numbers, with a button that opens the moderation queue.

**Non-goals.** Login codes on the feed (a later step: the person sends a code to the number, which needs a
webhook). Alerts for reports, hidden posts or anything else. A WhatsApp switch on the feed site.

**Anti-goals (a failure even if it works).**
- The feed sends from the Garden City Seva number or with its token, or anything else links the two sites.
- The alert carries the author or the post's text; the author never leaves the `feed` schema (see feed/CLAUDE.md).
- A phone number or token is written into the repo, a log line or this chat.
- A failed or slow WhatsApp call delays or breaks submitting a post.

**Approaches considered.**
- A. **Fixed list of numbers in the feed server's env (chosen by the owner).** Smallest build; changing who gets
  alerts means editing one line and restarting.
- B. Every society admin who switched alerts on in the feed app. No server edits for new moderators, but needs the
  switch on the feed site and the consent record. Not needed for two people.

**Design.**
- `feed-app` includes the existing `notification` module, configured with the feed's own Meta app: env
  `WHATSAPP_ACCESS_TOKEN`, `WHATSAPP_PHONE_NUMBER_ID=1552893907913751` and the new `WHATSAPP_ALERT_PHONES`
  (comma-separated, e.g. `+9198...,+9198...`) in the feed server's `/etc/society-complaint/complaint.env`. No token:
  messages are only logged, as on Seva.
- `notification` gains a template `feed_post_waiting` (English only) and
  `NotificationService.alert(...)`, which sends that template to every configured alert phone. The template has no
  variables and a static URL button, so the WhatsApp client must leave out the button component when there is no
  button value.
- `feed-app` `integration` listens for `PostSubmitted` after the commit, asynchronously (as Seva's
  `ComplaintNotices`), and calls the alert. The feed app has no per-user WhatsApp updates, so it answers the
  `Recipients` port with nobody.
- Template (category Utility, language English): body "A new post is waiting for review. Open the moderation
  queue to approve or reject it."; button Visit website, static URL
  `https://runwalltdfakepromises.com/feed/moderation`, text "Open moderation".

**Left to the builder.** Names of the new property, method and listener; how the phone list is parsed and
validated (ignore blanks, log masked numbers only); test shape, following the Seva notification tests.

**Risk.** A template with no variables may be filed by Meta as Marketing (dearer, a few rupees a month at this
volume). If Meta rejects it, add the time submitted as `{{1}}`.
