-- Add ON DELETE CASCADE to vendors and check_ins foreign keys referencing users
ALTER TABLE vendors
    DROP CONSTRAINT IF EXISTS vendors_owner_id_fkey,
    ADD CONSTRAINT vendors_owner_id_fkey
        FOREIGN KEY (owner_id)
        REFERENCES users(id)
        ON DELETE CASCADE;

ALTER TABLE check_ins
    DROP CONSTRAINT IF EXISTS check_ins_user_id_fkey,
    ADD CONSTRAINT check_ins_user_id_fkey
        FOREIGN KEY (user_id)
        REFERENCES users(id)
        ON DELETE CASCADE;
