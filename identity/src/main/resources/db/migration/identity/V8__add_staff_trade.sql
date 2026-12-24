-- What a staff member does (plumber, electrician, ...): a label shown beside their name, not a role.
ALTER TABLE app_user
    ADD COLUMN trade_society_id  BIGINT,
    ADD COLUMN trade             VARCHAR(20),
    ADD CONSTRAINT ck_app_user_trade CHECK (
        (trade_society_id IS NULL AND trade IS NULL)
        OR (trade_society_id IS NOT NULL
            AND trade IN ('PLUMBER', 'ELECTRICIAN', 'HOUSEKEEPING', 'SECURITY')));
