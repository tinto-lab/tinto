CREATE TABLE loyalty_programs (
    id         UUID PRIMARY KEY DEFAULT uuidv7(),
    vendor_id  UUID NOT NULL REFERENCES vendors(id) ON DELETE CASCADE,
    goal_count INT  NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
