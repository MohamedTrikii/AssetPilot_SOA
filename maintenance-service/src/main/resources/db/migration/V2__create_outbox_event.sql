-- Outbox transactionnelle (US-075) : événements écrits avec la donnée métier, publiés ensuite sur RabbitMQ
CREATE TABLE outbox_event (
    id            VARCHAR(36)  PRIMARY KEY,
    type          VARCHAR(100) NOT NULL,
    source        VARCHAR(100) NOT NULL,
    payload       TEXT         NOT NULL,
    trace_context VARCHAR(200),
    created_at    TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    published_at  TIMESTAMP(6) WITH TIME ZONE,
    attempts      INTEGER      NOT NULL DEFAULT 0,
    last_error    VARCHAR(500)
);

CREATE INDEX idx_outbox_event_pending ON outbox_event (published_at, created_at);
