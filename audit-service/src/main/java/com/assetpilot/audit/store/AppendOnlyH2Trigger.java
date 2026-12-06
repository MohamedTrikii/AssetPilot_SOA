package com.assetpilot.audit.store;

import org.h2.api.Trigger;

import java.sql.Connection;
import java.sql.SQLException;

/** Trigger H2 (mode local et tests) : refuse UPDATE et DELETE sur audit_events. */
public class AppendOnlyH2Trigger implements Trigger {

    @Override
    public void fire(Connection conn, Object[] oldRow, Object[] newRow) throws SQLException {
        String operation = newRow == null ? "DELETE" : "UPDATE";
        throw new SQLException("audit_events est en ajout seul : " + operation + " interdit", "42501");
    }
}
