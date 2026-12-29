# Staff towers screen

Approved by the owner on 2026-12-29.

**Why:** a plumber was approved for B2 only but works in six towers. Towers could be picked only while approving a sign-up;
afterwards only a database change could correct them.

- `/staff-towers` (Profile -> Manage, Seva only) lists the staff with their towers; "Change" opens the tower chips.
- The society admin changes any tower or picks "All towers". A tower admin sees everyone but adds and takes away only the
  towers they manage, and cannot change someone who works in all towers.
- At least one tower stays: ending someone's staff access is not what this screen is for.
- After a change, waiting complaints are offered to free staff at once. Jobs already given stay with them.
- A shift keeps the towers it started with, so reports for earlier shifts do not change.
- Taking a tower away signs the person out once: their login token claims more than is stored (`RevokedAccessValidator`).

**Approach:** one `PUT .../users/{userId}/towers` with the whole list, one transaction and one event (`StaffTowersChanged`).
Rejected: calling the existing grant and revoke per tower (a dropped connection leaves it half done, and the trade label is
lost when the last role goes before the new one comes) and opening those calls to tower admins (they also give admin roles).

**Limit:** the last save wins if two admins change the same person at the same time.
