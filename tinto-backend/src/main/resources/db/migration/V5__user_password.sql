-- Email/password accounts: store a BCrypt hash. NULL for OAuth (GOOGLE/APPLE) rows.
-- Email accounts use provider = 'EMAIL', provider_id = lowercased email, so the
-- existing UNIQUE (provider, provider_id) index enforces email uniqueness for
-- EMAIL accounts. No global email-unique constraint by design (would break rows
-- where the same person used both Google and Apple).
ALTER TABLE users ADD COLUMN password_hash TEXT;
