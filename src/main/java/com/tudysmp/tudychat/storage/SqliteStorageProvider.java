package com.tudysmp.tudychat.storage;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

public final class SqliteStorageProvider implements StorageProvider {

    private final SqliteDatabase database;

    public SqliteStorageProvider(SqliteDatabase database) {
        this.database = database;
    }

    @Override
    public CompletableFuture<Void> init() {
        return database.run(conn -> {
            try (Statement st = conn.createStatement()) {
                st.executeUpdate("""
                        CREATE TABLE IF NOT EXISTS tudychat_players (
                            player_uuid     TEXT PRIMARY KEY,
                            mention_enabled INTEGER NOT NULL DEFAULT 1
                        )""");
            }
        });
    }

    @Override
    public CompletableFuture<Map<UUID, Boolean>> loadAll() {
        return database.supply(conn -> {
            Map<UUID, Boolean> map = new HashMap<>();
            try (Statement st = conn.createStatement();
                 ResultSet rs = st.executeQuery("SELECT player_uuid, mention_enabled FROM tudychat_players")) {
                while (rs.next()) {
                    try {
                        map.put(UUID.fromString(rs.getString("player_uuid")), rs.getInt("mention_enabled") != 0);
                    } catch (IllegalArgumentException ignored) {
                    }
                }
            }
            return map;
        });
    }

    @Override
    public CompletableFuture<Void> saveMentionState(UUID uuid, boolean enabled) {
        return database.run(conn -> {
            String sql = """
                    INSERT INTO tudychat_players (player_uuid, mention_enabled)
                    VALUES (?, ?)
                    ON CONFLICT(player_uuid) DO UPDATE SET mention_enabled = excluded.mention_enabled""";
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, uuid.toString());
                ps.setInt(2, enabled ? 1 : 0);
                ps.executeUpdate();
            }
        });
    }

    @Override
    public void shutdown() {
        database.close();
    }
}
