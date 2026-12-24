# Star ratings for staff work

Approved by the owner on 2026-12-24.

**Why:** residents say how well a staff member did, everyone sees the average, and the committee weighs it (with resolved
complaints and hours) when it decides bonuses.

- Once a complaint is resolved, the resident who raised it is asked "How well was this done?" on its page: 1 (very poor) to
  5 (excellent) stars and an optional comment. One rating per complaint, changeable for 7 days. Nobody rates their own work.
- The rating is about the staff member the complaint is assigned to.
- Everyone in the society sees the average and the number of ratings beside the staff member's name, from 5 ratings on:
  one angry rating must not define someone, and staff must not be able to tell who rated them.
- A single rating and its comment are seen by the resident who gave it and the admins, never by the staff member it is about.
- The staff report and its PDF show the average for the complaints resolved in the period, with the number of ratings. Admins
  see it from the first rating; staff see their own from the fifth.

**Approach:** part of the Complaint aggregate (three columns), with its own endpoint. Rejected: a separate Rating aggregate
(a rating has no life without its complaint) and putting it in the complaint's own response (staff and neighbours read that).

**Not included:** asking on WhatsApp. The "marked as fixed" message already brings the resident to the complaint's page; a new
text would need Meta's approval.
