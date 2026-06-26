CREATE TABLE users (
    id          UUID        PRIMARY KEY DEFAULT uuidv7(),
    email       TEXT        NOT NULL,
    provider    TEXT        NOT NULL,
    provider_id TEXT        NOT NULL,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (provider, provider_id)
);

-- Every user is implicitly a customer. This table records only elevated
-- roles (e.g. BUSINESS), granted via approval. Absence of a row means
-- the user has just the baseline customer experience.
CREATE TABLE user_roles (
    user_id    UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    role TEXT NOT NULL CHECK (role IN ('BUSINESS')),
    PRIMARY KEY (user_id, role)
);

CREATE TABLE vendors (
    id            UUID             PRIMARY KEY DEFAULT uuidv7(),
    owner_id      UUID             NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    name          TEXT             NOT NULL,
    instagram_url TEXT,
    email         TEXT,
    phone_number  TEXT,
    latitude      DOUBLE PRECISION NOT NULL,
    longitude     DOUBLE PRECISION NOT NULL,
    country       TEXT             NOT NULL,
    address       TEXT             NOT NULL,
    created_at    TIMESTAMPTZ      NOT NULL DEFAULT now()
);

CREATE TABLE loyalty_programs (
    id         UUID        PRIMARY KEY DEFAULT uuidv7(),
    vendor_id  UUID        NOT NULL REFERENCES vendors(id) ON DELETE CASCADE,
    goal_count INT         NOT NULL,
    is_active  BOOLEAN     NOT NULL DEFAULT true,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE loyalty_cards (
    id          UUID        PRIMARY KEY DEFAULT uuidv7(),
    customer_id UUID        NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    vendor_id   UUID        NOT NULL REFERENCES vendors(id) ON DELETE CASCADE,
    program_id  UUID        NOT NULL REFERENCES loyalty_programs(id) ON DELETE CASCADE,
    stamp_count INT         NOT NULL DEFAULT 0,
    status      TEXT        NOT NULL DEFAULT 'active' CHECK (status IN ('active', 'redeemable', 'redeemed')),
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX ON loyalty_cards(customer_id, vendor_id, status);

CREATE TABLE check_ins (
    id            UUID        PRIMARY KEY DEFAULT uuidv7(),
    user_id       UUID        NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    cafe_id       TEXT        NOT NULL,
    qr_jti        TEXT        NOT NULL UNIQUE,
    checked_in_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    expires_at    TIMESTAMPTZ NOT NULL
);

CREATE TABLE vendor_reviews (
    id          UUID        PRIMARY KEY DEFAULT uuidv7(),
    vendor_id   UUID        NOT NULL REFERENCES vendors(id) ON DELETE CASCADE,
    customer_id UUID        NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    rating      INT         NOT NULL CHECK (rating BETWEEN 1 AND 5),
    comment     TEXT,
    hidden_at   TIMESTAMPTZ,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX ON vendor_reviews(vendor_id, created_at DESC);

CREATE TABLE vendor_photos (
    id           UUID        PRIMARY KEY DEFAULT uuidv7(),
    vendor_id    UUID        NOT NULL REFERENCES vendors(id) ON DELETE CASCADE,
    storage_key  TEXT        NOT NULL,
    url          TEXT        NOT NULL,
    content_type TEXT        NOT NULL DEFAULT 'image/jpeg',
    file_size    BIGINT      NOT NULL DEFAULT 0,
    hidden_at    TIMESTAMPTZ,
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX ON vendor_photos(vendor_id, created_at);

-- User-reportable content (App Store Guideline 1.2): reviews and photos.
-- A single report hides the content immediately, pending manual moderation.
CREATE TABLE content_reports (
    id               UUID        PRIMARY KEY DEFAULT uuidv7(),
    reporter_user_id UUID        NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    content_type     TEXT        NOT NULL CHECK (content_type IN ('review', 'photo')),
    content_id       UUID        NOT NULL,
    reason           TEXT        NOT NULL,
    details          TEXT,
    created_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
    -- one report per user per piece of content (dedupe)
    UNIQUE (reporter_user_id, content_type, content_id)
);

CREATE INDEX ON content_reports(content_type, content_id);
