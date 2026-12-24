-- The towers the staff member worked in at clock-in, so a tower's monthly report still has them after they leave.
-- Tower ids belong to Residency: no foreign key. Empty: all towers. NULL: a shift from before this was kept.
ALTER TABLE shift ADD COLUMN tower_ids BIGINT[];
