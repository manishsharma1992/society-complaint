-- What the resident who raised a complaint thought of the work: 1 to 5 stars, with an optional comment.
ALTER TABLE complaint
    ADD COLUMN rating_stars    INTEGER,
    ADD COLUMN rating_comment  VARCHAR(500),
    ADD COLUMN rated_at        TIMESTAMPTZ,
    ADD CONSTRAINT ck_complaint_rating CHECK (
        (rating_stars IS NULL AND rating_comment IS NULL AND rated_at IS NULL)
        OR (rating_stars IS NOT NULL AND rating_stars BETWEEN 1 AND 5 AND rated_at IS NOT NULL));
