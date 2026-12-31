# Workforce context (`workforce`)

Loaded when working in `workforce/`; the root CLAUDE.md keeps the rules that apply everywhere.

- Shift evidence (`workforce`): clocking in and out needs a live front-camera selfie (never from the gallery) and
  sends the phone's location at that moment. Locations come from the browser, not photo metadata (the app strips
  EXIF). The server checks the location against the society's site (`workforce.sites.<id>` in application.yml:
  Runwal MyCity 19.186062, 73.074812, 300 m); outside or missing is flagged for review, never refused. Selfie keys
  `shifts/{societyId}/{staffId}/{issuedAtMillis}-{uuid}.jpg` must be the staff member's own and at most 10 minutes
  old. Tower admins and the society admin confirm or dispute ended shifts by comparing the selfies (no automatic
  face matching); nobody reviews their own shift. Selfies and coordinates are deleted 90 days after the shift
  started (nightly job); times, site checks and reviews stay. Nginx allows `geolocation` and `camera` for self.
