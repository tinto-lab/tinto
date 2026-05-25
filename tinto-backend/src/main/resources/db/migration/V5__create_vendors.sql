CREATE TABLE vendors (
    id             UUID             PRIMARY KEY DEFAULT uuidv7(),
    owner_id       UUID             NOT NULL REFERENCES users(id),
    name           TEXT             NOT NULL,
    instagram_url  TEXT,
    email          TEXT,
    phone_number   TEXT,
    latitude       DOUBLE PRECISION,
    longitude      DOUBLE PRECISION,
    country        TEXT,
    address        TEXT,
    created_at     TIMESTAMPTZ      NOT NULL DEFAULT now()
);
