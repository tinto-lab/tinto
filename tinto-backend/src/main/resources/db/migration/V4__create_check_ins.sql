CREATE TABLE check_ins (
    id            UUID        PRIMARY KEY DEFAULT uuidv7(),
    user_id       UUID        NOT NULL REFERENCES users(id),
    cafe_id       TEXT        NOT NULL,
    qr_jti        TEXT        NOT NULL UNIQUE,
    checked_in_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    expires_at    TIMESTAMPTZ NOT NULL
);
