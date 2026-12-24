-- Security becomes tower security (day or night shift) and common area security; gardeners are new.
-- Which kind a guard with the old label is cannot be known, so the label is taken away and the admin chooses again
-- (nobody had it on the live site when this was written).
ALTER TABLE app_user DROP CONSTRAINT ck_app_user_trade;
UPDATE app_user SET trade_society_id = NULL, trade = NULL WHERE trade = 'SECURITY';
ALTER TABLE app_user
    ADD CONSTRAINT ck_app_user_trade CHECK (
        (trade_society_id IS NULL AND trade IS NULL)
        OR (trade_society_id IS NOT NULL
            AND trade IN ('PLUMBER', 'ELECTRICIAN', 'HOUSEKEEPING', 'TOWER_SECURITY_DAY', 'TOWER_SECURITY_NIGHT',
                          'COMMON_AREA_SECURITY', 'GARDENER')));
