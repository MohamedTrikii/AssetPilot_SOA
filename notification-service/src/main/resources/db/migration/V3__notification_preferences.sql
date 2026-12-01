-- Préférences de notification par destinataire (US-072) : application (cloche) et/ou email.
-- Un destinataire sans ligne garde les valeurs par défaut (voir PreferenceService).
CREATE TABLE notification_preferences (
    recipient      VARCHAR(64)  NOT NULL,
    in_app         BOOLEAN      NOT NULL,
    email          BOOLEAN      NOT NULL,
    email_address  VARCHAR(254),
    updated_at     TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_notification_preferences PRIMARY KEY (recipient)
);
