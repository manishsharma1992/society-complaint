# Staff report as a PDF, and choosing tower admins

Approved by Manish on 2026-12-24.

**Why:** the committee of a tower (chairman, secretary, treasurer) and the society admin decide staff bonuses on merit
from this report: who worked how many hours and resolved how many complaints, for a day up to a year.

## Decisions
- **Resolved** counts complaints by the day they were *resolved* (it used to be only those also raised in the period).
  "Assigned" stays: complaints raised in the period and given to the person. Screen and PDF use the same numbers.
- Periods: day, week, month, quarter, half-year, year (calendar) or own dates, at most 400 days.
- The PDF breaks the period down per staff member: by day up to a week, by week up to two months, else by month.
- Hours come from Workforce and cover the whole society; a tower's report says so. A tower's report lists the staff who
  work in that tower and anyone else with complaints there.
- Society admin: any tower or all. Tower admin: their tower. Staff see their own numbers on screen but get no PDF.
- Tower admins are chosen by the society admin on their own screen. It is the full role (assign, reject, review
  shifts), not just the report.
- Languages: that of the web app (en, hi, mr).

## Approaches
- **Mustache + openhtmltopdf (chosen):** LGPL; draws Devanagari correctly (tried with 1.2.4 and the Mukta font).
- Mustache + iText: AGPL or a paid licence, and without its paid add-on it breaks Hindi and Marathi words.
- Printing from the browser: no library, but no control over the result on phones.

## Not now
A list of every complaint, charts, sending it by email. Star ratings by residents follow as their own piece.
