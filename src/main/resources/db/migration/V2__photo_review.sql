-- Photo review: Cloudinary's automatic check comes first, and a moderator decides the rest.

-- What Cloudinary's automatic check said, and when a moderator decided. A moderator's decision is final, so a late
-- automatic result never overrides it.
ALTER TABLE profile_photos
    ADD COLUMN automatic_check varchar(20) CHECK (automatic_check IN ('APPROVED', 'REJECTED')),
    ADD COLUMN reviewed_at     timestamptz;

CREATE INDEX profile_photos_review_queue_idx ON profile_photos (moderation_status, created_at);

-- Cloudinary can report its check before the app has confirmed the upload. The result waits here until then.
CREATE TABLE photo_automatic_checks (
    cloudinary_public_id varchar(255) PRIMARY KEY,
    result               varchar(20)  NOT NULL CHECK (result IN ('APPROVED', 'REJECTED')),
    checked_at           timestamptz  NOT NULL DEFAULT now()
);
