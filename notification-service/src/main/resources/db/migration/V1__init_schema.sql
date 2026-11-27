-- =====================================================================
-- Notification Service — base notificationdb
-- notifications    : notifications envoyées aux employés et au service IT
-- processed_events : événements déjà traités (consommation idempotente)
-- asset_holders    : employé qui détient chaque équipement, déduit des
--                    événements asset.equipment.assigned / returned
-- SQL portable PostgreSQL / H2 (mode local et tests).
-- =====================================================================

CREATE TABLE notifications (
    id            VARCHAR(36)  NOT NULL,
    recipient     VARCHAR(64)  NOT NULL,
    category      VARCHAR(20)  NOT NULL,
    event_id      VARCHAR(36)  NOT NULL,
    event_type    VARCHAR(80)  NOT NULL,
    title         VARCHAR(120) NOT NULL,
    message       VARCHAR(1000) NOT NULL,
    asset_id      VARCHAR(64),
    reference_id  VARCHAR(64),
    created_at    TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    read_at       TIMESTAMP(6) WITH TIME ZONE,
    CONSTRAINT pk_notifications PRIMARY KEY (id),
    CONSTRAINT ck_notifications_category CHECK (category IN ('MAINTENANCE', 'ASSIGNMENT'))
);

CREATE INDEX idx_notifications_recipient ON notifications (recipient, created_at);

CREATE TABLE processed_events (
    event_id      VARCHAR(36) NOT NULL,
    event_type    VARCHAR(80) NOT NULL,
    processed_at  TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_processed_events PRIMARY KEY (event_id)
);

CREATE TABLE asset_holders (
    asset_id       VARCHAR(64)  NOT NULL,
    employee_id    BIGINT       NOT NULL,
    employee_name  VARCHAR(120),
    updated_at     TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_asset_holders PRIMARY KEY (asset_id)
);
