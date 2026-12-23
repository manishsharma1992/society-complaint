-- The estimate the assignee gives the resident, and when a reminder about a waiting complaint went out.
ALTER TABLE complaint
    ADD COLUMN estimate      VARCHAR(20),
    ADD COLUMN estimated_at  TIMESTAMPTZ,
    ADD COLUMN reminded_at   TIMESTAMPTZ,
    ADD CONSTRAINT ck_complaint_estimate CHECK (
        (estimate IS NULL AND estimated_at IS NULL)
        OR (estimate IN ('THIRTY_MINUTES', 'ONE_HOUR', 'FIVE_HOURS', 'ONE_DAY') AND estimated_at IS NOT NULL));

-- Complaints already waiting when this goes live get no reminder, or all of them would go out at once.
UPDATE complaint SET reminded_at = now() WHERE status IN ('OPEN', 'ASSIGNED');
