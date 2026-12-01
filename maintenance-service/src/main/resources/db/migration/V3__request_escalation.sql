-- Escalade des demandes non prises en charge (US-071) : date d'escalade, une seule par demande
ALTER TABLE maintenance_requests ADD COLUMN escalated_at TIMESTAMP(6) WITH TIME ZONE;
