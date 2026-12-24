# Monthly report email to each tower

Design approved by the owner on 2026-12-24.

**Why:** a tower's committee should see every month who worked and what got done, without anyone having to log in and
download it. It also shows a tower that has just joined that the app is worth keeping.

## What happens
- On the 1st of each month at 9 am (India time), every tower that uses the complaints app gets one email about the previous
  month, from the Garden City Seva Gmail account to the tower committee's mailbox.
- "Uses the complaints app" is the existing COMPLAINTS switch per tower. Today that is B2 only; another tower starts getting
  the email once the society admin switches it on.
- Attached, in English: the existing staff report PDF for the tower, and a new attendance PDF.
- The attendance PDF lists, per staff member who covers the tower, each shift: date, in, out, hours, and whether it is
  confirmed, not reviewed yet or disputed. Below that: days present and total hours.
- A month with no shifts and no complaint work for the tower sends nothing.
- If sending fails, it is tried again at 9 am on the following days, up to the 7th. A report that was sent is not sent again.

## Rules for the numbers
Bonuses are decided from these reports, so the total hours per person in the attendance PDF equal those in the staff report:
- A disputed shift is listed but counts 0 hours and is not a day present. A shift not reviewed yet counts.
- A shift counts for at most 16 hours. One that runs over midnight at the end of the month counts only the hours inside the
  month.
- A shift is not tied to a tower: someone who covers several towers shows all their hours in each. The PDF says so.

## Not included
- An email for the society's apex body. Added once all ten towers use the app.
- Choosing language or dates on a screen; a "send now" button. (Choosing addresses: see "Step two" below.)
- Selfies, locations and phone numbers never go into the email or the PDFs.

## Constraints
- The repository is public: addresses and the Gmail app password live only in the server's `complaint.env`, and are not logged.
- One JVM on a 1 GB server: one tower at a time, no new service.
- Neon must be able to sleep: a fixed time on seven days a month, no polling.

## Approaches
| | Approach | Trade-off | |
|---|---|---|---|
| A | PDFs attached, sent through Gmail (SMTP, app password) | Free; the mailbox needs no login; Gmail's limits are far above 10 a month | **Picked** |
| B | Email with a link to the report | Nothing leaves the app, but a shared mailbox has no Seva login | Rejected |
| C | Email service (Amazon SES and the like) | Better delivery at volume; another account and domain setup for 10 emails | Rejected |

## My calls
- The report says it was made by "Garden City Seva", since no person asked for it.
- "Complaint work" means what the staff report counts: complaints assigned to staff. A month with only unassigned complaints
  and no shifts sends nothing.
- If the server stops between Gmail accepting the email and the app noting it, that email can arrive twice. Accepted.
- Without the Gmail password on the server the job does nothing except write one line in the log.

## Before it goes live (owner)
Turn on 2-Step Verification for the Gmail account, create an app password, and put it with the tower addresses into
`complaint.env` on the Seva server.

## Step two: tower addresses on a screen
Asked for by the owner on 2026-12-24. Approved the same day.

**Why:** a committee changes its mailbox, or a new tower joins, and the society admin should not need the server for that.

- On the Settings screen, where complaints are switched on or off per tower, each tower that uses the complaints app gets a
  field "Monthly report goes to" with its address. Empty means no email.

  ```
  B2 Radiant                                   Complaints [on]
    Monthly report goes to  [ committee@example.org      ] [Save]
  A3 Orion                                     Complaints [off]
  ```
- Only the society admin sees and changes the addresses. Tower admins, staff and residents never get them from the server.
- The reports hold staff names and hours, so a wrong address is a leak: the address must be well formed, and saving asks
  "Send B2 Radiant's staff reports to ...?" first.
- Kept in the database by Complaint Management, which sends the emails: table `monthly_report_mailbox` (society, tower, email,
  changed by, changed at). `GET` and `PUT /complaint/societies/{id}/report-mailboxes[/{towerId}]`. Never logged.
- The screen replaces `REPORT_EMAIL_<tower code>`: one place to look, not two. The owner types B2's address in once after the
  deploy. The Gmail account and its password stay in `complaint.env`; a password does not belong on a screen.

| Approach | Trade-off | |
|---|---|---|
| Field on the Settings screen, address in the database | One more table and endpoint; no server access needed | **Picked** |
| Screen that overrides `complaint.env` | Keeps both, but nobody can tell which address is in force | Rejected |
| Send to the tower admins' own addresses | No setting, but the app does not hold email addresses of people and should not start | Rejected |

## Step three: people who left, and few ratings (approved by the owner on 2026-12-24)

**Why:** the committee decides bonuses from this report. Whoever left before the 1st was missing with all their hours, and
an average from one or two ratings gives away who rated.

**Approaches.** (A, chosen) Each shift remembers the towers its staff member worked in at clock-in. (B) Identity keeps a
history of staff roles: more to build, and it lists people who never worked that month.

- `workforce.shift.tower_ids` (V3): empty means all towers, null a shift from before this. It comes from the login token.
- The staff report PDF (emailed and downloaded) and the attendance PDF list today's staff of the tower, whoever was given
  its complaints, and whoever worked a shift for it in the period. The Staff Report screen does not change.
- Whoever no longer works in the society keeps their name (Identity gives it to reports without asking for a role) and has
  "Left" in the Work column: their trade went with the role. An admin with complaints of their own has not left.
- Someone who changed towers is in both reports with all their hours; the note about hours already says so.
- In the email, 1 to 4 ratings in the month show "Too few", with a note; the screen and the downloaded PDF keep the
  average, since admins can see each rating in the app anyway.
