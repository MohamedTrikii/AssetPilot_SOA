-- Read models (projections CQRS) du Reporting Service (US-077).
-- Ils ne sont jamais la source de vérité : on peut tout vider et tout reconstruire en
-- rejouant le journal d'audit (Audit.ReplayEvents).

-- Statistiques par équipement
CREATE TABLE equipment_stats (
    asset_id                 VARCHAR(120) NOT NULL PRIMARY KEY,
    name                     VARCHAR(200),
    holder_employee_id       BIGINT,
    holder_name              VARCHAR(200),
    assignment_count         INTEGER      NOT NULL DEFAULT 0,
    failure_count            INTEGER      NOT NULL DEFAULT 0,
    completed_interventions  INTEGER      NOT NULL DEFAULT 0,
    last_activity_at         TIMESTAMP(6) WITH TIME ZONE
);

-- Une ligne par demande de maintenance (panne) : base des KPI d'intervention
CREATE TABLE maintenance_requests (
    request_id     VARCHAR(64)  NOT NULL PRIMARY KEY,  -- UUID du Maintenance Service
    asset_id       VARCHAR(120),
    status         VARCHAR(20)  NOT NULL,
    created_at     TIMESTAMP(6) WITH TIME ZONE,
    scheduled_at   TIMESTAMP(6) WITH TIME ZONE,
    resolved_at    TIMESTAMP(6) WITH TIME ZONE,
    escalated      BOOLEAN      NOT NULL DEFAULT FALSE
);
CREATE INDEX idx_maintenance_requests_asset ON maintenance_requests (asset_id);

-- Dernière garantie connue de chaque équipement
CREATE TABLE warranty_status (
    asset_id         VARCHAR(120) NOT NULL PRIMARY KEY,
    equipment_name   VARCHAR(200),
    contract_number  VARCHAR(120),
    provider         VARCHAR(200),
    coverage_type    VARCHAR(40),
    end_date         DATE
);
CREATE INDEX idx_warranty_status_end_date ON warranty_status (end_date);

-- Occupation des licences logicielles (événements license.*, US-078)
CREATE TABLE license_usage (
    license_id    VARCHAR(64)  NOT NULL PRIMARY KEY,
    product_name  VARCHAR(200) NOT NULL,
    seats_total   INTEGER      NOT NULL DEFAULT 0,
    seats_used    INTEGER      NOT NULL DEFAULT 0,
    expires_on    DATE,
    updated_at    TIMESTAMP(6) WITH TIME ZONE
);

-- Événements déjà projetés : un événement reçu deux fois (RabbitMQ puis replay) n'est compté qu'une fois
CREATE TABLE processed_events (
    event_id      VARCHAR(64)  NOT NULL PRIMARY KEY,
    processed_at  TIMESTAMP(6) WITH TIME ZONE NOT NULL
);

-- État des projections (une seule ligne)
CREATE TABLE projection_status (
    id                    INTEGER      NOT NULL PRIMARY KEY,
    events_applied        BIGINT       NOT NULL DEFAULT 0,
    last_event_at         TIMESTAMP(6) WITH TIME ZONE,
    last_rebuild_at       TIMESTAMP(6) WITH TIME ZONE,
    last_rebuild_events   BIGINT       NOT NULL DEFAULT 0
);
INSERT INTO projection_status (id) VALUES (1);
