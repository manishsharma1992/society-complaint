-- Where each tower's monthly report goes, set by the society admin; no row = no email. tower_id belongs to the Residency
-- context and changed_by to Identity, so they have no foreign keys.
CREATE TABLE monthly_report_mailbox (
    society_id  BIGINT        NOT NULL,
    tower_id    BIGINT        NOT NULL,
    email       VARCHAR(254)  NOT NULL,
    changed_by  BIGINT        NOT NULL,
    changed_at  TIMESTAMPTZ   NOT NULL,
    PRIMARY KEY (society_id, tower_id)
);
