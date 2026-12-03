-- Event Store du journal d'audit (US-076) : une ligne par événement métier, jamais modifiée.
-- sequence est attribuée par le service (précédente + 1) : la clé primaire et l'unicité de
-- previous_hash empêchent deux entrées de se rattacher au même maillon (pas de fourche).
CREATE TABLE audit_events (
    sequence       BIGINT                      NOT NULL PRIMARY KEY,
    event_id       VARCHAR(64)                 NOT NULL,
    event_type     VARCHAR(120)                NOT NULL,
    source         VARCHAR(80)                 NOT NULL,
    actor          VARCHAR(120),
    subject        VARCHAR(120),
    occurred_at    TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    recorded_at    TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    payload        TEXT                        NOT NULL,
    previous_hash  CHAR(64)                    NOT NULL,
    hash           CHAR(64)                    NOT NULL,
    CONSTRAINT uk_audit_events_event_id UNIQUE (event_id),
    CONSTRAINT uk_audit_events_previous_hash UNIQUE (previous_hash),
    CONSTRAINT uk_audit_events_hash UNIQUE (hash)
);

CREATE INDEX idx_audit_events_occurred_at ON audit_events (occurred_at);
CREATE INDEX idx_audit_events_type ON audit_events (event_type);
CREATE INDEX idx_audit_events_subject ON audit_events (subject);
