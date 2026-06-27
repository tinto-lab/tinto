CREATE TABLE vendor_owners (
    vendor_id UUID NOT NULL REFERENCES vendors(id) ON DELETE CASCADE,
    user_id   UUID NOT NULL REFERENCES users(id)   ON DELETE CASCADE,
    PRIMARY KEY (vendor_id, user_id)
);

INSERT INTO vendor_owners (vendor_id, user_id)
SELECT id, owner_id FROM vendors WHERE owner_id IS NOT NULL;

ALTER TABLE vendors DROP COLUMN owner_id;
