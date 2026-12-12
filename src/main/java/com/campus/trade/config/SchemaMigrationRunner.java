package com.campus.trade.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.List;

/** Applies small, idempotent compatibility migrations after schema initialization. */
@Component
public class SchemaMigrationRunner implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(SchemaMigrationRunner.class);
    private final DataSource dataSource;

    public SchemaMigrationRunner(DataSource dataSource) { this.dataSource = dataSource; }

    @Override
    public void run(ApplicationArguments args) {
        List<ColumnMigration> migrations = List.of(
                new ColumnMigration("product", "image_url", "VARCHAR(255)"),
                new ColumnMigration("notification", "related_type", "VARCHAR(20)"),
                new ColumnMigration("notification", "related_id", "BIGINT"),
                new ColumnMigration("notification", "event_id", "VARCHAR(36)")
        );
        try (Connection connection = dataSource.getConnection(); Statement statement = connection.createStatement()) {
            for (ColumnMigration migration : migrations) {
                if (!tableExists(connection, migration.table())) {
                    log.info("Skipping {}.{} migration because table does not exist", migration.table(), migration.column());
                    continue;
                }
                if (!columnExists(connection, migration.table(), migration.column())) {
                    statement.executeUpdate("ALTER TABLE " + migration.table() + " ADD COLUMN " + migration.column() + " " + migration.definition());
                    log.info("Added {}.{} column", migration.table(), migration.column());
                }
            }
            if (tableExists(connection, "notification") && !indexExists(connection, "notification", "uk_notification_event_id")) {
                statement.executeUpdate("CREATE UNIQUE INDEX uk_notification_event_id ON notification(event_id)");
                log.info("Added notification event_id unique index");
            }
        } catch (Exception ex) {
            log.error("Failed to apply schema compatibility migrations", ex);
            throw new IllegalStateException("Failed to apply schema compatibility migrations", ex);
        }
    }

    private boolean tableExists(Connection connection, String table) throws Exception {
        try (ResultSet tables = connection.getMetaData().getTables(connection.getCatalog(), null, table, new String[]{"TABLE"})) {
            if (tables.next()) return true;
        }
        try (ResultSet tables = connection.getMetaData().getTables(connection.getCatalog(), null, table.toUpperCase(), new String[]{"TABLE"})) {
            return tables.next();
        }
    }

    private boolean columnExists(Connection connection, String table, String column) throws Exception {
        try (ResultSet columns = connection.getMetaData().getColumns(connection.getCatalog(), null, table, column)) {
            if (columns.next()) return true;
        }
        try (ResultSet columns = connection.getMetaData().getColumns(connection.getCatalog(), null, table.toUpperCase(), column.toUpperCase())) {
            return columns.next();
        }
    }

    private boolean indexExists(Connection connection, String table, String index) throws Exception {
        try (ResultSet indexes = connection.getMetaData().getIndexInfo(connection.getCatalog(), null, table, true, false)) {
            while (indexes.next()) if (index.equalsIgnoreCase(indexes.getString("INDEX_NAME"))) return true;
        }
        try (ResultSet indexes = connection.getMetaData().getIndexInfo(connection.getCatalog(), null, table.toUpperCase(), true, false)) {
            while (indexes.next()) if (index.equalsIgnoreCase(indexes.getString("INDEX_NAME"))) return true;
        }
        return false;
    }

    private record ColumnMigration(String table, String column, String definition) { }
}
