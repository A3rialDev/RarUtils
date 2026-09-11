package net.rarsmp.rarutils.storage;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.service.DatabaseService;

import java.sql.Connection;
import java.sql.SQLException;

public final class JdbcConnections {

    @FunctionalInterface
    public interface SqlAction {
        void run(Connection connection) throws Exception;
    }

    @FunctionalInterface
    public interface SqlQuery<T> {
        T run(Connection connection) throws Exception;
    }

    private final DatabaseService database;
    private Connection sqliteConnection;
    private final boolean mysql;

    public JdbcConnections(RarUtils plugin) {
        this.database = plugin.getDatabaseService();
        this.mysql = database.isMysql();
    }

    public boolean isMysql() {
        return mysql;
    }

    public void connect() throws SQLException {
        if (!mysql) {
            sqliteConnection = database.openSqliteConnection();
        }
    }

    public void close() {
        if (sqliteConnection != null) {
            try {
                sqliteConnection.close();
            } catch (SQLException ignored) {
            }
            sqliteConnection = null;
        }
    }

    public boolean isOpen() {
        if (mysql) {
            return database.isMysqlPoolReady();
        }
        try {
            return sqliteConnection != null && !sqliteConnection.isClosed();
        } catch (SQLException ex) {
            return false;
        }
    }

    public void run(SqlAction action) throws Exception {
        if (mysql) {
            runWithRetry(action);
        } else {
            action.run(sqliteConnection);
        }
    }

    public <T> T query(SqlQuery<T> action) throws Exception {
        if (mysql) {
            return queryWithRetry(action);
        }
        return action.run(sqliteConnection);
    }

    private void runWithRetry(SqlAction action) throws Exception {
        try {
            database.withConnection(action);
        } catch (Exception ex) {
            if (!isStaleConnection(ex)) {
                throw ex;
            }
            database.withConnection(action);
        }
    }

    private <T> T queryWithRetry(SqlQuery<T> action) throws Exception {
        try {
            return database.queryConnection(action);
        } catch (Exception ex) {
            if (!isStaleConnection(ex)) {
                throw ex;
            }
            return database.queryConnection(action);
        }
    }

    private static boolean isStaleConnection(Throwable ex) {
        Throwable current = ex;
        while (current != null) {
            String name = current.getClass().getName();
            if (name.contains("CommunicationsException")
                    || name.contains("CJCommunicationsException")
                    || current instanceof SQLException sql && sql.getSQLState() != null
                    && sql.getSQLState().equals("08S01")) {
                return true;
            }
            String message = current.getMessage();
            if (message != null && (message.contains("wait_timeout")
                    || message.contains("Connection reset")
                    || message.contains("closed connection"))) {
                return true;
            }
            current = current.getCause();
        }
        return false;
    }
}
