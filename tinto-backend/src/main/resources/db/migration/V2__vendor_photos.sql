CREATE TABLE vendor_photos (
    id           UUID        PRIMARY KEY DEFAULT uuidv7(),
    vendor_id    UUID        NOT NULL REFERENCES vendors(id) ON DELETE CASCADE,
    storage_key  TEXT        NOT NULL,
    url          TEXT        NOT NULL,
    content_type TEXT        NOT NULL DEFAULT 'image/jpeg',
    file_size    BIGINT      NOT NULL DEFAULT 0,
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX ON vendor_photos(vendor_id, created_at);
