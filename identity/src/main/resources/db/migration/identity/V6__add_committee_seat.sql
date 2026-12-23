-- A resident's place on a society's committee: a label shown beside their name, not a role.
ALTER TABLE app_user
    ADD COLUMN committee_society_id  BIGINT,
    ADD COLUMN committee_title       VARCHAR(20),
    ADD CONSTRAINT ck_app_user_committee CHECK (
        (committee_society_id IS NULL AND committee_title IS NULL)
        OR (committee_society_id IS NOT NULL
            AND committee_title IN ('CHAIRMAN', 'SECRETARY', 'TREASURER', 'COMMITTEE_MEMBER')));
