-- A sign-up may claim to be staff of the society: occupancy STAFF and no flat. Existing rows are unchanged.
ALTER TABLE app_user DROP CONSTRAINT IF EXISTS app_user_claim_occupancy_check;
ALTER TABLE app_user DROP CONSTRAINT ck_app_user_claim;
ALTER TABLE app_user ADD CONSTRAINT ck_app_user_claim CHECK (
    (claim_society_id IS NULL AND claim_flat_id IS NULL AND claim_occupancy IS NULL)
    OR (claim_society_id IS NOT NULL AND claim_flat_id IS NOT NULL AND claim_occupancy IN ('OWNER', 'TENANT'))
    OR (claim_society_id IS NOT NULL AND claim_flat_id IS NULL AND claim_occupancy = 'STAFF'));
