-- Ajout seul (US-076), version H2 (mode local et tests) : même règle que le trigger PostgreSQL.
CREATE TRIGGER audit_events_no_update BEFORE UPDATE ON audit_events
    FOR EACH ROW CALL 'com.assetpilot.audit.store.AppendOnlyH2Trigger';

CREATE TRIGGER audit_events_no_delete BEFORE DELETE ON audit_events
    FOR EACH ROW CALL 'com.assetpilot.audit.store.AppendOnlyH2Trigger';
