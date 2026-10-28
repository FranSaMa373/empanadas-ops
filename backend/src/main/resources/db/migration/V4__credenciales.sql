ALTER TABLE usuario
    ADD COLUMN password_hash text NOT NULL DEFAULT '';

ALTER TABLE usuario
    ALTER COLUMN password_hash DROP DEFAULT;

ALTER TABLE usuario
DROP COLUMN google_sub;