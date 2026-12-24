# Monthly Tower Email Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** On the 1st of each month, email every tower that uses the complaints app its staff report and attendance PDFs for the previous month.

**Architecture:** `core` (Complaint Management) owns the job, because it owns the staff report. Shifts come from `workforce` and names from `identity` through ports answered in `app`'s `integration` package. A job has no signed-in user, so each context gets a method "for other contexts (no caller check)", like the existing `ShiftQueryService.staffOnDuty`. The PDF endpoint keeps its own check.

**Tech Stack:** Spring Boot 4.0.9 (`spring-boot-starter-mail`), `@Scheduled`, JPA/Flyway, jmustache, openhtmltopdf, JUnit 5, Testcontainers.

**Spec:** `docs/superpowers/specs/2026-12-24-monthly-tower-email-design.md`

## Global Constraints
- Cron `0 0 9 1-7 * *`, zone `Asia/Kolkata`; the report covers the previous calendar month in that zone.
- Only towers where `ComplaintsAddOn.isOnIn` is true and an address is set. No apex email.
- PDFs in English. No selfies, locations or phone numbers in them.
- Email addresses and the app password only in environment variables; never in code, tests, docs or log lines. Tests use `tower@example.org`.
- One tower at a time; no database connection held while talking to Gmail.
- ArchUnit rules stay strict: ports are interfaces, `@Transactional` only in `application.service`, records `*Query`/`*View`/`*Command`.
- `mvn clean verify` passes after every task.

## Review Focus
- A night shift ends on the next day: "Out" must show that day, or 8 pm to 8 am looks like nonsense. (Task 3)
- A shift runs over the end of the month: only the hours inside the month count, and both PDFs agree. (Tasks 1, 2)
- Nobody clocked out: the row says "No clock-out" and counts at most 16 hours. (Tasks 1, 3)
- Gmail refuses one tower's email: the others still go, and only the failed one is tried the next day. (Task 5)
- The job runs in January: it reports December of the year before. (Task 5)

---

### Task 1: Shifts and names without a signed-in user

**Files:**
- Create: `workforce/src/main/java/com/mycity/runwal/workforce/application/query/AttendanceQuery.java`, `AttendanceView.java`
- Modify: `workforce/.../application/service/ShiftQueryService.java`, `identity/.../application/service/UserDirectoryService.java`
- Modify: `app/src/main/java/com/mycity/runwal/integration/InProcessStaffHours.java`, `InProcessReportLabels.java`
- Test: `ShiftServicesTest.java`, `IdentityServicesTest.java`, `InProcessStaffTest.java`

**Interfaces:**
- Produces:
  - `record AttendanceQuery(long societyId, Instant from, Instant to)`
  - `record AttendanceView(long staffId, Instant startedAt, Instant endedAt, long minutesCounted, String review)`; `endedAt` null while open; `review` is `CONFIRMED`, `DISPUTED` or `NOT_REVIEWED`; `minutesCounted` is the time inside the period, 0 when disputed
  - `ShiftQueryService.attendance(AttendanceQuery): List<AttendanceView>`, oldest first, no caller check
  - `ShiftQueryService.hoursOfEveryone(ShiftHoursQuery): List<ShiftHoursView>`, no caller check; `hours` keeps its check and shares the counting
  - `UserDirectoryService.namesOf(UserNamesQuery): List<UserNameView>`, no caller check; `names` keeps its check and shares the lookup

- [ ] **Step 1: Write failing tests**
  - `ShiftServicesTest.attendanceListsEveryShiftWithItsReviewAndNeedsNoCaller`: one confirmed, one disputed, one unreviewed and one open shift; no actor set. Assert the four `review` values, `minutesCounted` 0 for the disputed one, `endedAt` null for the open one, and at most 960 minutes for it.
  - `ShiftServicesTest.aShiftOverTheEndOfThePeriodCountsOnlyTheTimeInside`: shift 20:00 to 08:00 IST across the period's end; assert `minutesCounted` 240, and that `hoursOfEveryone` gives the same 240.
  - `IdentityServicesTest.namesForAReportNeedNoCaller`: `namesOf` answers with no current user; someone without a role in the society is left out.
  - `InProcessStaffTest`: existing hours and names tests now stub `hoursOfEveryone` and `namesOf`.
- [ ] **Step 2: Run** `mvn -q -pl workforce,identity,app -am test`. Expected: compile errors for the new methods.
- [ ] **Step 3: Implement** the methods above. `InProcessStaffHours` calls `hoursOfEveryone` and `InProcessReportLabels.people` calls `namesOf`. This is safe because `StaffReportDocumentService.create` is their only user and checks `maySeeStaffReport` first; say so in both class comments.
- [ ] **Step 4: Run** the same command. Expected: PASS, 0 skipped.
- [ ] **Step 5: Commit** `feat: attendance and names for reports without a signed-in user`

### Task 2: Build a tower's two reports for a month

**Files:**
- Create in `core/.../application/port/`: `StaffAttendance.java`, `AttendancePrinter.java`
- Create in `core/.../application/query/`: `ShiftWorkedView.java`, `PrintedAttendanceView.java`, `TowerReportsView.java`
- Create: `app/.../integration/InProcessStaffAttendance.java`
- Modify: `core/.../application/service/StaffReportService.java`, `StaffReportDocumentService.java`
- Test: `StaffReportDocumentServiceTest.java`, `InProcessStaffTest.java`

**Interfaces:**
- Consumes: `ShiftQueryService.attendance` from Task 1
- Produces:
  - `StaffAttendance.shiftsBetween(SocietyId, Instant from, Instant to): List<ShiftWorkedView>`
  - `record ShiftWorkedView(UserId staffId, Instant startedAt, Instant endedAt, long minutes, String review)`
  - `AttendancePrinter.print(PrintedAttendanceView): byte[]`
  - `record PrintedAttendanceView(String society, String tower, LocalDate firstDay, LocalDate lastDay, LocalDate madeOn, String madeBy, List<PersonView> people)` with nested `PersonView(String name, String trade, List<ShiftWorkedView> shifts, int daysPresent, long minutes)`
  - `record TowerReportsView(String tower, byte[] staffReport, byte[] attendance)`
  - `StaffReportService.reportForMailing(StaffPerformanceQuery): List<StaffPerformanceView>`, public, `@Transactional(readOnly = true)`, no caller check
  - `StaffReportDocumentService.monthFor(SocietyId, TowerId, YearMonth): Optional<TowerReportsView>`, no caller check; empty when there is nothing to report

- [ ] **Step 1: Write failing tests** in `StaffReportDocumentServiceTest`
  - `aMonthForATowerNeedsNoCallerAndHasTheTowersStaffOnly`: November, tower 7; staff rows are Person 30 and Person 32, `madeBy` is `Garden City Seva`; attendance has Person 30 only, because Person 32 has no shifts.
  - `attendanceTotalsMatchTheStaffReport`: a counted shift of 480 minutes and a disputed one on another day; attendance lists both, `minutes` 480, `daysPresent` 1, equal to the staff report's hours.
  - `aMonthWithoutShiftsOrComplaintsHasNoReports`: `monthFor(SOCIETY, tower 3, December)` is empty.
  - The existing tests for `create` must pass unchanged apart from the constructor.
- [ ] **Step 2: Run** `mvn -q -pl core -am test -Dtest=StaffReportDocumentServiceTest -Dsurefire.failIfNoSpecifiedTests=false`. Expected: compile errors.
- [ ] **Step 3: Implement.** Split `create` into its check plus a private method that both `create` and `monthFor` use, taking the performance reader and `madeBy`. `Row.view` hides a staff member's own rating below 5 ratings from that viewer; for the mailing there is no viewer, so it shows the rating, as for admins. The staff listed in attendance are those of the staff report who have a shift in the month, by name. `daysPresent` counts the different IST dates on which a shift that is not disputed started inside the month. There is nothing to report when no listed person has a shift and every row has `assigned`, `resolved` and `openNow` 0.
- [ ] **Step 4: Run** the same command, then `mvn -q -pl app -am test -Dtest=InProcessStaffTest -Dsurefire.failIfNoSpecifiedTests=false`. Expected: PASS.
- [ ] **Step 5: Commit** `feat: a tower's staff and attendance reports for a month`

### Task 3: Attendance PDF

**Files:**
- Create: `core/src/main/resources/staff-report/attendance.mustache`
- Modify: `core/src/main/resources/staff-report/labels_en.properties`, `core/.../infrastructure/media/PdfStaffReportPrinter.java`
- Test: `PdfStaffReportPrinterTest.java`

**Interfaces:**
- Consumes: `PrintedAttendanceView`, `AttendancePrinter` from Task 2
- Produces: `PdfStaffReportPrinter implements StaffReportPrinter, AttendancePrinter`; the drawing code is shared and stays `synchronized`

- [ ] **Step 1: Write failing tests**
  - `attendanceShowsEachShiftAndWhatCounts`: the HTML contains `Attendance: B2 Radiant`, `1 Dec`, `8:02 am`, `4:31 pm`, `8.5`, `Confirmed`, `Not reviewed yet`, `Disputed, not counted`, `24 days present`, and escapes `<Deshpande>`.
  - `aNightShiftShowsTheDayItEnded`: in 1 Dec 8:00 pm, out 2 Dec 8:05 am; contains `8:05 am (2 Dec)`.
  - `aShiftWithoutClockOutSaysSo`: contains `No clock-out`.
  - `aFullMonthOfAttendancePrints`: 12 people with 26 shifts each; write `target/attendance.pdf` to look at; the text contains the last person's name.
- [ ] **Step 2: Run** `mvn -q -pl core -am test -Dtest=PdfStaffReportPrinterTest -Dsurefire.failIfNoSpecifiedTests=false`. Expected: compile errors.
- [ ] **Step 3: Implement.** Same page style as `staff-report.mustache`, A4 portrait, one table per person that stays with its heading. Times in `Asia/Kolkata`, pattern `h:mm a` in lower case. Notes at the foot reuse `noteHours` and `noteTower`.
- [ ] **Step 4: Run** the same command. Expected: PASS. Look at `core/target/attendance.pdf` as a picture.
- [ ] **Step 5: Commit** `feat: attendance PDF`

### Task 4: Remember what was sent

**Files:**
- Create: `core/src/main/resources/db/migration/complaint/V8__create_monthly_report.sql`
- Create: `core/.../application/port/SentReports.java`
- Create in `core/.../infrastructure/persistence/`: `MonthlyReportJpaEntity.java`, `MonthlyReportJpaRepository.java`, `SentReportsAdapter.java`
- Test: `ComplaintPersistenceTest.java`

**Interfaces:**
- Produces: `SentReports.wasSent(SocietyId, TowerId, YearMonth): boolean` and `SentReports.markSent(SocietyId, TowerId, YearMonth, Instant at): void`
- Table `monthly_report(society_id BIGINT, tower_id BIGINT, month DATE, sent_at TIMESTAMPTZ NOT NULL, PRIMARY KEY (society_id, tower_id, month))`; `month` is the first day of the month

- [ ] **Step 1: Write failing test** `aSentReportIsRememberedPerTowerAndMonth`: after `markSent(1, 7, 2026-12)`, `wasSent` is true for it and false for tower 8 and for 2026-11.
- [ ] **Step 2: Run** `mvn -q -pl core -am test -Dtest=ComplaintPersistenceTest -Dsurefire.failIfNoSpecifiedTests=false`. Expected: compile errors.
- [ ] **Step 3: Implement** with an embedded key. Add the adapter to the test's `@Import`.
- [ ] **Step 4: Run** the same command. Expected: PASS, 0 skipped (Docker must be running).
- [ ] **Step 5: Commit** `feat: remember which monthly reports were sent`

### Task 5: Send them on the 1st

**Files:**
- Create: `core/.../application/command/SendMonthlyReportCommand.java`, `core/.../application/port/ReportMailer.java`, `core/.../application/query/ReportMailView.java`
- Create: `core/.../application/service/MonthlyReportService.java`
- Create in `core/.../infrastructure/messaging/`: `SmtpReportMailer.java`, `MonthlyReportJob.java`
- Create: `core/.../infrastructure/config/MonthlyReportProperties.java`
- Modify: `core/pom.xml` (add `spring-boot-starter-mail`), `core/.../infrastructure/config/ComplaintServiceConfig.java` (`@EnableConfigurationProperties`), `app/src/main/resources/application.yml`
- Test: `MonthlyReportServiceTest.java`, `SmtpReportMailerTest.java`, `MonthlyReportJobTest.java`

**Interfaces:**
- Consumes: `StaffReportDocumentService.monthFor`, `SentReports`, `ComplaintsAddOn.isOnIn`
- Produces:
  - `record SendMonthlyReportCommand(long societyId, long towerId, YearMonth month, String email)`
  - `MonthlyReportService.send(SendMonthlyReportCommand): boolean`, true when an email went out; not `@Transactional`
  - `ReportMailer.send(ReportMailView): void`, throws when the mail server does not take it
  - `record ReportMailView(String to, YearMonth month, TowerReportsView reports)`
  - `MonthlyReportProperties(Map<Long, Map<Long, String>> mailboxes)`, prefix `complaint.monthly-report`: society, then tower, then address

- [ ] **Step 1: Write failing tests**
  - `MonthlyReportServiceTest`: sends and marks as sent; does nothing when the tower is switched off, already sent, or has nothing to report; when the mailer throws, the exception goes on and nothing is marked.
  - `SmtpReportMailerTest`, with a `JavaMailSender` that captures the message: subject `B2 Radiant: staff and attendance report, December 2026`; from name `Garden City Seva`; two `application/pdf` attachments named `staff-report-2026-12.pdf` and `attendance-2026-12.pdf`.
  - `MonthlyReportJobTest`: with a clock at 2027-01-01T03:30:00Z the month is 2026-12; a blank address is skipped; when tower 7 throws, tower 8 is still tried and the log has the tower id but no address; without a mail user name nothing is sent.
- [ ] **Step 2: Run** `mvn -q -pl core -am test -Dtest='MonthlyReport*Test,SmtpReportMailerTest' -Dsurefire.failIfNoSpecifiedTests=false`. Expected: compile errors.
- [ ] **Step 3: Implement.** `MonthlyReportJob` has `@Scheduled(cron = "0 0 9 1-7 * *", zone = "Asia/Kolkata")` and handles each tower in its own try/catch. Log the exception's class only, because mail exceptions can contain the address. Configuration:

```yaml
spring:
  mail:
    host: smtp.gmail.com
    port: 587
    username: ${MAIL_USERNAME:}
    password: ${MAIL_PASSWORD:}
    properties:
      mail.smtp.auth: true
      mail.smtp.starttls.enable: true
      mail.smtp.starttls.required: true
      # JavaMail waits forever by default
      mail.smtp.connectiontimeout: 10000
      mail.smtp.timeout: 20000
      mail.smtp.writetimeout: 20000
complaint:
  monthly-report:
    mailboxes:
      1: # Runwal MyCity: tower id -> the committee's mailbox; unset means no email
        1: ${REPORT_EMAIL_A1:}
        2: ${REPORT_EMAIL_C1:}
        3: ${REPORT_EMAIL_A2:}
        4: ${REPORT_EMAIL_C2:}
        5: ${REPORT_EMAIL_A3:}
        6: ${REPORT_EMAIL_C3:}
        7: ${REPORT_EMAIL_B2:}
        8: ${REPORT_EMAIL_C4:}
        9: ${REPORT_EMAIL_B1:}
        10: ${REPORT_EMAIL_A4:}
```

- [ ] **Step 4: Run** the same command, then `mvn -q clean verify`. Expected: PASS, 0 skipped.
- [ ] **Step 5: Commit** `feat: monthly report email to each tower that uses the app`

### Task 6: Try it end to end, and document it

**Files:**
- Modify: `CLAUDE.md` (one bullet under "Other design rules"), `deploy/complaint.env.example`, `deploy/README.md`

- [ ] **Step 1:** Run the app locally on the sample database, with a local SMTP catcher in place of Gmail and the job's time set a minute ahead by a temporary override, not committed. Check: one email, for B2 only; both PDFs open; hours per person are equal in both and match a direct database count; a second run sends nothing.
- [ ] **Step 2:** Document `MAIL_USERNAME`, `MAIL_PASSWORD` and `REPORT_EMAIL_<tower code>` with empty values, how to create a Gmail app password, and how to stop the emails (unset `MAIL_PASSWORD` and `MAIL_USERNAME`, then restart).
- [ ] **Step 3: Run** `mvn -q clean verify`. Expected: PASS, 0 skipped.
- [ ] **Step 4: Commit** `docs: monthly tower email`

Deploying to Seva (backend only) and putting the real values on the server follow after the owner's go-ahead. Before the first
real run, send one test email to the owner's own mailbox by setting it as `REPORT_EMAIL_B2`, then switch to the tower's.

### Task 7: Addresses on the Settings screen (spec, "Step two")

**Files:** complaint `V9__create_monthly_report_mailbox.sql`; `domain/model/report/EmailAddress.java`; port `ReportMailboxes`;
`SetReportMailboxCommand`, `ListReportMailboxesQuery`, `ReportMailboxView`; `ReportMailboxService`; `ReportMailboxesAdapter` with its
JPA entity and repository; `ReportMailboxController`; frontend `features/settings/report-mailbox.ts`, `core/complaints.ts`, three
language files. Remove `MonthlyReportProperties` and `REPORT_EMAIL_*`.

**Interfaces:**
- `GET /complaint/societies/{id}/report-mailboxes` -> `[{towerId, email}]`; `PUT .../report-mailboxes/{towerId}` `{email}` -> the same
  list; a blank address removes it. Society admin only (403), malformed address or unknown tower 422.
- `MonthlyReportService.toSend(YearMonth): List<SendMonthlyReportCommand>`; `MonthlyReportJob` loops over it.

- [ ] Failing tests: `EmailAddressTest` (malformed, line break, two addresses), `ReportMailboxServiceTest` (only the society admin reads
  or changes; blank removes; unknown tower refused), `ReportMailboxControllerTest`, `ComplaintPersistenceTest.reportMailboxes...`,
  `MonthlyReportServiceTest.toSend...`, `MonthlyReportJobTest` without properties, frontend `report-mailbox.spec.ts` (asks before saving).
- [ ] Implement; `mvn -q clean verify`, `ng test`, both site builds; look at the screen at 320, 402, 1366 and 1920.
- [ ] Commit `feat: each tower's report address on the Settings screen`
