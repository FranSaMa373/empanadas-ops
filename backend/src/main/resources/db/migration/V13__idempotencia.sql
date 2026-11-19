-- Idempotency keys (S18 item 16): "si una persona apreta 15 veces el boton de guardar compra
-- igualmente se deberia mandar una unica compra". Every command that creates or moves something
-- carries an Idempotency-Key (a UUID chosen by the client per submission). The row is written in
-- the SAME transaction as the command, so it exists only if the command committed: a failed
-- attempt leaves no key and the retry runs normally. A repeated key answers what is stored here.
--
-- No FK to usuario (modules own their tables); keys live 24 hours and a daily job deletes them.
CREATE TABLE idempotencia (
    clave       uuid        NOT NULL,
    usuario_id  bigint      NOT NULL,
    -- HTTP method + route template ("POST /api/compras/{id}/anular"): the same key on another
    -- endpoint is a client bug (422), not a replay.
    operacion   text        NOT NULL,
    -- SHA-256 (hex) of the concrete path and the canonical JSON of the body: same key, other
    -- purchase or other id = 422.
    hash_cuerpo text        NOT NULL,
    -- Known before running (the endpoint's @ResponseStatus), so it is written with the key.
    estado_http int         NOT NULL,
    -- The answer as sent the first time; null when there was no body (204).
    respuesta   jsonb,
    creada_en   timestamptz NOT NULL,
    -- Per user: a key only identifies a submission of the person who sent it. Concurrent
    -- duplicates wait on this index until the first one commits or rolls back.
    CONSTRAINT idempotencia_pk PRIMARY KEY (usuario_id, clave)
);

-- The daily cleanup deletes by age.
CREATE INDEX idempotencia_creada_en_idx ON idempotencia (creada_en);
