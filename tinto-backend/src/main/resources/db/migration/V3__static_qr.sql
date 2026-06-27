ALTER TABLE vendors
    ADD COLUMN static_qr_enabled BOOLEAN NOT NULL DEFAULT false;

CREATE TABLE vendor_static_qr (
    vendor_id  UUID        PRIMARY KEY REFERENCES vendors(id) ON DELETE CASCADE,
    jti        TEXT        NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

ALTER TABLE loyalty_programs
    ADD COLUMN static_qr_cooldown_hours INT NOT NULL DEFAULT 0;
