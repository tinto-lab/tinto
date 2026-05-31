CREATE TABLE loyalty_cards (
    id          UUID PRIMARY KEY DEFAULT uuidv7(),
    customer_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    vendor_id   UUID NOT NULL REFERENCES vendors(id) ON DELETE CASCADE,
    program_id  UUID NOT NULL REFERENCES loyalty_programs(id) ON DELETE CASCADE,
    stamp_count INT  NOT NULL DEFAULT 0,
    status      TEXT NOT NULL DEFAULT 'active' CHECK (status IN ('active', 'redeemable', 'redeemed')),
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX ON loyalty_cards(customer_id, vendor_id, status);
