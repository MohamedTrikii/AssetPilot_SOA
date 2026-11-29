-- Messagerie employé <-> service IT attachée aux interventions (US-069)
CREATE TABLE intervention_messages (
    id               VARCHAR(36)   NOT NULL,
    intervention_id  VARCHAR(64)   NOT NULL,
    asset_id         VARCHAR(64),
    author           VARCHAR(64)   NOT NULL,
    author_name      VARCHAR(120),
    body             VARCHAR(2000) NOT NULL,
    created_at       TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_intervention_messages PRIMARY KEY (id)
);

CREATE INDEX idx_intervention_messages_thread ON intervention_messages (intervention_id, created_at);

-- Nouvelle catégorie de notification : MESSAGE
ALTER TABLE notifications DROP CONSTRAINT ck_notifications_category;
ALTER TABLE notifications ADD CONSTRAINT ck_notifications_category
    CHECK (category IN ('MAINTENANCE', 'ASSIGNMENT', 'MESSAGE'));
