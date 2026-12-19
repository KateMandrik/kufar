package by.kufar.monitor.store;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;

public class SeenAdStore implements AutoCloseable {
    private final Connection connection;

    public SeenAdStore(Path databasePath) throws SQLException, IOException {
        Path parent = databasePath.toAbsolutePath().getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        connection = DriverManager.getConnection("jdbc:sqlite:" + databasePath.toAbsolutePath());
        try (Statement statement = connection.createStatement()) {
            statement.execute("""
                    CREATE TABLE IF NOT EXISTS seen_ads (
                        watch_id TEXT NOT NULL,
                        ad_id INTEGER NOT NULL,
                        seen_at TEXT NOT NULL,
                        sent INTEGER NOT NULL DEFAULT 0,
                        PRIMARY KEY (watch_id, ad_id)
                    )
                    """);
            statement.execute("""
                    CREATE TABLE IF NOT EXISTS watch_state (
                        watch_id TEXT PRIMARY KEY,
                        seeded INTEGER NOT NULL
                    )
                    """);
        }
    }

    public boolean isSeeded(String watchId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT seeded FROM watch_state WHERE watch_id = ?")) {
            statement.setString(1, watchId);
            try (ResultSet rs = statement.executeQuery()) {
                return rs.next() && rs.getInt(1) == 1;
            }
        }
    }

    public void markSeeded(String watchId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO watch_state(watch_id, seeded) VALUES(?, 1) "
                        + "ON CONFLICT(watch_id) DO UPDATE SET seeded = 1")) {
            statement.setString(1, watchId);
            statement.executeUpdate();
        }
    }

    public boolean isSeen(String watchId, long adId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT 1 FROM seen_ads WHERE watch_id = ? AND ad_id = ?")) {
            statement.setString(1, watchId);
            statement.setLong(2, adId);
            try (ResultSet rs = statement.executeQuery()) {
                return rs.next();
            }
        }
    }

    public void markSeen(String watchId, long adId, boolean sent) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO seen_ads(watch_id, ad_id, seen_at, sent) VALUES(?, ?, ?, ?) "
                        + "ON CONFLICT(watch_id, ad_id) DO UPDATE SET sent = excluded.sent")) {
            statement.setString(1, watchId);
            statement.setLong(2, adId);
            statement.setString(3, Instant.now().toString());
            statement.setInt(4, sent ? 1 : 0);
            statement.executeUpdate();
        }
    }

    @Override
    public void close() throws SQLException {
        connection.close();
    }
}
