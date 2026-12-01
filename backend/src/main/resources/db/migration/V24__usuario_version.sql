-- Optimistic locking for the owner's user management (S4): edits carry the version they saw.
ALTER TABLE usuario
    ADD COLUMN version bigint NOT NULL DEFAULT 0;
