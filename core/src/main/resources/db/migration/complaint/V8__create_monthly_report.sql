-- The monthly report emails that went out, so a tower gets each month once. month is its first day; tower_id belongs to
-- the Residency context, so it has no foreign key.
CREATE TABLE monthly_report (
    society_id  BIGINT       NOT NULL,
    tower_id    BIGINT       NOT NULL,
    month       DATE         NOT NULL,
    sent_at     TIMESTAMPTZ  NOT NULL,
    PRIMARY KEY (society_id, tower_id, month)
);
