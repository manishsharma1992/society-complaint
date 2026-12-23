# Raise rules, two residents per flat, time estimates, committee tags

Approved by Manish on 2026-12-23. Built as four separate steps, in this order.

## Why
Staff fix complaints, they do not raise them. A flat should not have an unlimited number of logins, and the platform
owner must see who registered from which flat. Residents should know when a complaint will be handled, and nobody
should leave one unanswered. Committee members should be recognisable.

## 1. Who raises complaints
- Flat complaint: only someone linked to that flat. Common area: only residents (RESIDENT role) of the society.
- So staff, and a hired manager who does not live there, cannot; an admin who lives there can.
- The server refuses (403); the web app hides Raise and guards `/raise`.

## 2. Two residents per flat
- `Flat` holds at most 2 members. A third is refused at sign-up and at approval (app and WhatsApp), before the user
  is made active. Pending sign-ups do not take a place. Applies in both apps (shared modules).
- Flats already over 2 stay as they are and are highlighted.
- Platform owner screen, per tower: flat, "n of 2", names, owner/tenant, Remove. No phone numbers.
- Remove unlinks the person from the flat and ends their resident access; their complaints stay.
- Names shown to the platform owner here are a new exception to "flat members only to the tower's admins" (CLAUDE.md).

## 3. Reminder and time estimate
- One reminder per complaint state, 15 minutes after: assigned with no time given (to the assignee), or raised and
  still unassigned (to the managers). One timer per complaint, never polling (Neon must sleep); restored at start-up.
- The assignee picks 30 minutes, 1 hour, 5 hours or 1 day in the app. The resident gets a WhatsApp message
  ("on hold for 5 hours") and sees the time on the complaint.
- "On hold" is wording only: no new status. The category's SLA deadline (`dueAt`) and the staff report do not change.
- New WhatsApp templates need Meta's approval; messages reach only people who turned updates on.

## 4. Committee tags
- CHAIRMAN, SECRETARY, TREASURER, COMMITTEE_MEMBER: a label on a user in a society, at most one each, set by the
  society admin. Not a `Role`: it gives no permission and is not in the token.
- Own colour plus the word, in en/hi/mr, beside the name wherever the app shows names.

## Approaches considered
- Tags as roles: rejected, roles carry permissions. Label chosen.
- Reminders by a job every few minutes: rejected, keeps Neon awake. One timer per complaint chosen.
- Estimate replacing the SLA deadline: rejected, staff could improve their own report.

## Left to the builder
Screen layout, colours, endpoint names, exact texts (Hindi and Marathi await native review).
