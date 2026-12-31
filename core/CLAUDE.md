# Complaint Management context (`core`)

Loaded when working in `core/`; the root CLAUDE.md keeps the rules that apply everywhere.

- Waiting complaints (`core`): 15 minutes after a complaint is raised and still unassigned, or assigned with no answer, one
  reminder goes to the managers or the assignee (`Complaint.remindIfDue`, one in-memory timer per complaint in
  `ComplaintReminderTimers`, restored at start-up; never polled). Whoever works on it says how long it takes (30 minutes,
  1 hour, 5 hours, 1 day; `POST .../complaints/{cid}/estimate`) and the resident is told "on hold for ...". That is only
  wording: no status, and the SLA deadline (`dueAt`) does not move.
- Automatic assignment (`core`, a switch per society, on for Runwal MyCity): the society admin says which categories
  each staff member handles (`/complaint/societies/{id}/auto-assignment[/staff/{staffId}]`). When a complaint is
  raised, resolved or rejected, a shift starts, someone's towers change, or the setup changes, `AssignmentPlanner` gives the most urgent
  waiting complaints to free staff (on shift, no job assigned or in progress, the category, their towers): one job
  each, one transaction per complaint. Event-driven, never polled (Neon must be able to sleep). On shift comes
  from Workforce and staff towers from Identity, through ports answered in `integration`. Tower managers can be
  given categories too (lifts: City Lift's AMC technician has no app): they are "on call", so no shift, any number
  of jobs, only complaints in their own towers, and staff on shift come first. The history note
  "Assigned automatically" is translated by the web app; residents of an open complaint are told it waits.
- Staff report (`core`, `GET /complaint/societies/{id}/reports/staff`): per staff member, complaints raised in the
  period and assigned to them, complaints *resolved in the period* (count, median time to fix, share within SLA) plus their
  current backlog. Admins get it as a PDF too (`.../reports/staff/pdf?lang=`, `StaffReportDocumentService`): Mustache template
  and labels in `core/src/main/resources/staff-report`, printed by openhtmltopdf (LGPL; iText is AGPL and breaks Devanagari),
  with hours and names through ports answered in `integration`. The committee decides staff bonuses from it, so the numbers
  must mean exactly what its notes say. Society admin sees everyone, a tower admin only their tower, staff only themselves. The Angular screen
  joins it with shift hours from `workforce`; no cross-context call on the server. A shift counts for at most 16 h, a disputed one not at all.
- Star ratings (`core`, `PUT/GET .../complaints/{cid}/rating`): whoever raised a complaint rates the work once it is resolved,
  1 to 5 stars and an optional comment, changeable for 7 days. A single rating is seen only by them and the admins, never by
  the staff member it is about (even one who manages the tower), so it is not part of `ComplaintView`. The average
  (`GET .../staff-ratings`, `app-staff-stars`) shows beside the name to everyone in the society, from 5 ratings on
  (`StaffRating.MIN_RATINGS_TO_SHOW`). The staff report and its PDF have the average for the complaints resolved in the period.
- Monthly email (`core`, `MonthlyReportJob`): at 9 am on the 1st each tower that uses COMPLAINTS gets last month's staff report
  and attendance PDF (every shift, English) by Gmail; what failed is tried again daily up to the 7th (`monthly_report` remembers
  what was sent). Hours per person must equal the staff report's. Both PDFs also list who left ("Left"): a shift keeps the
  towers its staff member worked in (`shift.tower_ids`). Under 5 ratings the email says "Too few". The society admin sets each tower's address on the
  Settings screen (`/complaint/societies/{id}/report-mailboxes`; nobody else sees it, never logged). `MAIL_*` is env only. No signed-in user: the methods marked "no caller check".
