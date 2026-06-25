ALTER TABLE users ADD COLUMN name TEXT;

ALTER TABLE vendor_reviews ADD COLUMN reviewer_name TEXT NOT NULL DEFAULT 'Anonymous';
