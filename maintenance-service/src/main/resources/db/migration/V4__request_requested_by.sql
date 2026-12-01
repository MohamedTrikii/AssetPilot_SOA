-- Auteur des demandes (US-070) : le portail employé liste les demandes qu'un employé a déclarées
ALTER TABLE maintenance_requests ADD COLUMN requested_by VARCHAR(64);
CREATE INDEX idx_maintenance_requests_requested_by ON maintenance_requests (requested_by, created_at);
