-- Schema from docs/Gaze_MVP_Architecture.md, section 6.
-- AuthHub owns identities and passwords; users only links to them.

CREATE TABLE users (
    id              uuid PRIMARY KEY,
    authhub_user_id varchar(255) NOT NULL UNIQUE,
    email           varchar(320),
    phone_number    varchar(20),
    account_status  varchar(20)  NOT NULL DEFAULT 'ACTIVE'
        CHECK (account_status IN ('ACTIVE', 'PAUSED', 'SUSPENDED', 'BANNED')),
    role            varchar(20)  NOT NULL DEFAULT 'USER' CHECK (role IN ('USER', 'MODERATOR', 'SUPER_ADMIN')),
    is_verified     boolean      NOT NULL DEFAULT false,
    created_at      timestamptz  NOT NULL DEFAULT now(),
    updated_at      timestamptz  NOT NULL DEFAULT now(),
    deleted_at      timestamptz
);

-- Most columns are nullable because onboarding fills the profile in steps
CREATE TABLE profiles (
    id                    uuid PRIMARY KEY,
    user_id               uuid        NOT NULL UNIQUE REFERENCES users (id),
    first_name            varchar(50),
    birth_date            date,
    gender                varchar(30),
    interested_in         varchar(30),
    bio                   varchar(500),
    city                  varchar(100),
    country               varchar(100),
    latitude              numeric(9, 6) CHECK (latitude BETWEEN -90 AND 90),
    longitude             numeric(9, 6) CHECK (longitude BETWEEN -180 AND 180),
    max_distance_km       integer CHECK (max_distance_km > 0),
    age_preference_min    integer CHECK (age_preference_min >= 18),
    age_preference_max    integer,
    lifestyle_preferences jsonb,
    education             varchar(100),
    relationship_goal     varchar(50),
    version               bigint      NOT NULL DEFAULT 0,
    created_at            timestamptz NOT NULL DEFAULT now(),
    updated_at            timestamptz NOT NULL DEFAULT now(),
    CHECK (age_preference_min <= age_preference_max),
    CHECK ((latitude IS NULL) = (longitude IS NULL))
);

CREATE TABLE profile_photos (
    id                   uuid PRIMARY KEY,
    user_id              uuid         NOT NULL REFERENCES users (id),
    cloudinary_public_id varchar(255) NOT NULL UNIQUE,
    image_url            text         NOT NULL,
    display_order        integer      NOT NULL,
    is_primary           boolean      NOT NULL DEFAULT false,
    moderation_status    varchar(20)  NOT NULL DEFAULT 'PENDING'
        CHECK (moderation_status IN ('PENDING', 'APPROVED', 'REJECTED')),
    created_at           timestamptz  NOT NULL DEFAULT now()
);
CREATE INDEX profile_photos_user_idx ON profile_photos (user_id, display_order);
CREATE UNIQUE INDEX profile_photos_one_primary_idx ON profile_photos (user_id) WHERE is_primary;

CREATE TABLE swipes (
    id             uuid PRIMARY KEY,
    swiper_user_id uuid        NOT NULL REFERENCES users (id),
    target_user_id uuid        NOT NULL REFERENCES users (id),
    swipe_type     varchar(20) NOT NULL CHECK (swipe_type IN ('LIKE', 'PASS', 'SUPER_LIKE')),
    created_at     timestamptz NOT NULL DEFAULT now(),
    UNIQUE (swiper_user_id, target_user_id),
    CHECK (swiper_user_id <> target_user_id)
);
CREATE INDEX swipes_daily_limit_idx ON swipes (swiper_user_id, created_at);
CREATE INDEX swipes_admirers_idx ON swipes (target_user_id, created_at) WHERE swipe_type <> 'PASS';

-- The smaller id always goes in user_one_id, so a pair can be stored in only one way
CREATE TABLE matches (
    id           uuid PRIMARY KEY,
    user_one_id  uuid        NOT NULL REFERENCES users (id),
    user_two_id  uuid        NOT NULL REFERENCES users (id),
    match_status varchar(20) NOT NULL DEFAULT 'ACTIVE' CHECK (match_status IN ('ACTIVE', 'UNMATCHED', 'BLOCKED')),
    matched_at   timestamptz NOT NULL DEFAULT now(),
    UNIQUE (user_one_id, user_two_id),
    CHECK (user_one_id < user_two_id)
);
CREATE INDEX matches_user_two_idx ON matches (user_two_id);

CREATE TABLE conversations (
    id         uuid PRIMARY KEY,
    match_id   uuid        NOT NULL UNIQUE REFERENCES matches (id),
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE messages (
    id              uuid PRIMARY KEY,
    conversation_id uuid        NOT NULL REFERENCES conversations (id),
    sender_id       uuid        NOT NULL REFERENCES users (id),
    message_text    text        NOT NULL,
    message_type    varchar(20) NOT NULL DEFAULT 'TEXT',
    created_at      timestamptz NOT NULL DEFAULT now(),
    delivered_at    timestamptz,
    read_at         timestamptz
);
-- Supports keyset paging: WHERE conversation_id = ? AND (created_at, id) < (?, ?)
CREATE INDEX messages_history_idx ON messages (conversation_id, created_at DESC, id DESC);

CREATE TABLE subscriptions (
    id                uuid PRIMARY KEY,
    user_id           uuid        NOT NULL REFERENCES users (id),
    platform          varchar(20) NOT NULL CHECK (platform IN ('GOOGLE_PLAY', 'APP_STORE')),
    subscription_type varchar(50) NOT NULL,
    status            varchar(20) NOT NULL,
    started_at        timestamptz NOT NULL,
    expires_at        timestamptz NOT NULL,
    auto_renew        boolean     NOT NULL DEFAULT false,
    created_at        timestamptz NOT NULL DEFAULT now(),
    updated_at        timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX subscriptions_user_idx ON subscriptions (user_id, expires_at);

CREATE TABLE boosts (
    id           uuid PRIMARY KEY,
    user_id      uuid        NOT NULL REFERENCES users (id),
    activated_at timestamptz NOT NULL DEFAULT now(),
    expires_at   timestamptz NOT NULL,
    source       varchar(30) NOT NULL
);
CREATE INDEX boosts_user_idx ON boosts (user_id, expires_at);

CREATE TABLE reports (
    id               uuid PRIMARY KEY,
    reporter_user_id uuid        NOT NULL REFERENCES users (id),
    target_user_id   uuid        NOT NULL REFERENCES users (id),
    reason           varchar(50) NOT NULL,
    description      text,
    status           varchar(20) NOT NULL DEFAULT 'OPEN',
    created_at       timestamptz NOT NULL DEFAULT now(),
    updated_at       timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX reports_queue_idx ON reports (status, created_at);
CREATE INDEX reports_target_idx ON reports (target_user_id);

CREATE TABLE blocked_users (
    id              uuid PRIMARY KEY,
    blocker_user_id uuid        NOT NULL REFERENCES users (id),
    blocked_user_id uuid        NOT NULL REFERENCES users (id),
    created_at      timestamptz NOT NULL DEFAULT now(),
    UNIQUE (blocker_user_id, blocked_user_id),
    CHECK (blocker_user_id <> blocked_user_id)
);
CREATE INDEX blocked_users_blocked_idx ON blocked_users (blocked_user_id);

CREATE TABLE notifications (
    id         uuid PRIMARY KEY,
    user_id    uuid         NOT NULL REFERENCES users (id),
    type       varchar(50)  NOT NULL,
    title      varchar(200) NOT NULL,
    body       text         NOT NULL,
    is_read    boolean      NOT NULL DEFAULT false,
    created_at timestamptz  NOT NULL DEFAULT now()
);
CREATE INDEX notifications_inbox_idx ON notifications (user_id, created_at DESC, id DESC);

CREATE TABLE admin_audit_logs (
    id            uuid PRIMARY KEY,
    admin_user_id uuid         NOT NULL REFERENCES users (id),
    action        varchar(100) NOT NULL,
    entity_type   varchar(50)  NOT NULL,
    entity_id     uuid         NOT NULL,
    metadata      jsonb,
    created_at    timestamptz  NOT NULL DEFAULT now()
);
CREATE INDEX admin_audit_logs_entity_idx ON admin_audit_logs (entity_type, entity_id, created_at);

CREATE FUNCTION refuse_change() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    RAISE EXCEPTION '% is append-only', TG_TABLE_NAME;
END;
$$;
CREATE TRIGGER admin_audit_logs_append_only
    BEFORE UPDATE OR DELETE OR TRUNCATE ON admin_audit_logs
    FOR EACH STATEMENT EXECUTE FUNCTION refuse_change();
