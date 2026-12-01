-- Alertes d'expiration de garantie déjà envoyées (US-072) : une seule alerte par garantie et par date
-- de fin. Une garantie renouvelée (nouvelle date de fin) peut donc être signalée à nouveau.
CREATE TABLE warranty_alert (
    warranty_ref  VARCHAR(64)  NOT NULL,
    end_date      DATE         NOT NULL,
    asset_tag     VARCHAR(64)  NOT NULL,
    sent_at       TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_warranty_alert PRIMARY KEY (warranty_ref, end_date)
);
