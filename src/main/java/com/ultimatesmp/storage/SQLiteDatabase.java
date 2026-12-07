package com.ultimatesmp.storage;

import com.ultimatesmp.UltimateSMPCorePlugin;
import com.ultimatesmp.model.AuctionClaim;
import com.ultimatesmp.model.AuctionListing;
import com.ultimatesmp.model.BountyEntry;
import com.ultimatesmp.model.PlayerAccount;
import com.ultimatesmp.model.VirtualSpawner;
import org.bukkit.entity.EntityType;

import java.io.File;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;

public class SQLiteDatabase {

    private final UltimateSMPCorePlugin plugin;
    private final ExecutorService dbExecutor;
    private Connection connection;

    public SQLiteDatabase(UltimateSMPCorePlugin plugin) {
        this.plugin = plugin;
        this.dbExecutor = Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "UltimateSMP-SQLite");
            t.setDaemon(true);
            return t;
        });
    }

    public void init() throws Exception {
        if (!plugin.getDataFolder().exists()) {
            plugin.getDataFolder().mkdirs();
        }
        File dbFile = new File(plugin.getDataFolder(), "ultimatesmp.db");
        Class.forName("org.sqlite.JDBC");
        connection = DriverManager.getConnection("jdbc:sqlite:" + dbFile.getAbsolutePath());

        try (Statement stmt = connection.createStatement()) {
            stmt.execute("PRAGMA journal_mode=WAL;");
            stmt.execute("PRAGMA synchronous=NORMAL;");
            stmt.execute("""
                CREATE TABLE IF NOT EXISTS balances (
                    uuid TEXT PRIMARY KEY,
                    username TEXT NOT NULL,
                    balance DOUBLE NOT NULL DEFAULT 0.0
                );
            """);
            stmt.execute("""
                CREATE TABLE IF NOT EXISTS auctions (
                    id TEXT PRIMARY KEY,
                    seller_uuid TEXT NOT NULL,
                    seller_name TEXT NOT NULL,
                    item_base64 TEXT NOT NULL,
                    price DOUBLE NOT NULL,
                    created_at BIGINT NOT NULL,
                    expires_at BIGINT NOT NULL
                );
            """);
            stmt.execute("""
                CREATE TABLE IF NOT EXISTS auction_claims (
                    id TEXT PRIMARY KEY,
                    player_uuid TEXT NOT NULL,
                    claim_type TEXT NOT NULL,
                    amount DOUBLE NOT NULL,
                    item_base64 TEXT,
                    created_at BIGINT NOT NULL
                );
            """);
            stmt.execute("""
                CREATE TABLE IF NOT EXISTS virtual_spawners (
                    location_key TEXT PRIMARY KEY,
                    world TEXT NOT NULL,
                    x INT NOT NULL,
                    y INT NOT NULL,
                    z INT NOT NULL,
                    entity_type TEXT NOT NULL,
                    stack_count INT NOT NULL,
                    owner_uuid TEXT NOT NULL,
                    storage_data TEXT NOT NULL
                );
            """);
            stmt.execute("""
                CREATE TABLE IF NOT EXISTS bounties (
                    target_uuid TEXT PRIMARY KEY,
                    target_name TEXT NOT NULL,
                    amount DOUBLE NOT NULL,
                    setter_name TEXT NOT NULL,
                    updated_at BIGINT NOT NULL
                );
            """);
            stmt.execute("""
                CREATE TABLE IF NOT EXISTS server_data (
                    data_key TEXT PRIMARY KEY,
                    data_value TEXT NOT NULL
                );
            """);
        }
    }

    public void shutdown() {
        dbExecutor.shutdown();
        try {
            if (!dbExecutor.awaitTermination(5, TimeUnit.SECONDS)) {
                dbExecutor.shutdownNow();
            }
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        }
        if (connection != null) {
            try {
                connection.close();
            } catch (SQLException ex) {
                plugin.getLogger().log(Level.WARNING, "Failed to close SQLite connection", ex);
            }
        }
    }

    // ==========================================
    // Balances
    // ==========================================

    public synchronized Map<UUID, PlayerAccount> loadAllAccounts() {
        Map<UUID, PlayerAccount> accounts = new HashMap<>();
        String sql = "SELECT uuid, username, balance FROM balances";
        try (PreparedStatement ps = connection.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                UUID uuid = UUID.fromString(rs.getString("uuid"));
                accounts.put(uuid, new PlayerAccount(uuid, rs.getString("username"), rs.getDouble("balance")));
            }
        } catch (SQLException ex) {
            plugin.getLogger().log(Level.SEVERE, "Error loading accounts", ex);
        }
        return accounts;
    }

    public CompletableFuture<Void> saveAccountAsync(PlayerAccount account) {
        UUID uuid = account.getUuid();
        String name = account.getUsername();
        double bal = account.getBalance();
        account.setDirty(false);
        return CompletableFuture.runAsync(() -> writeAccountsBatch(List.of(new AccountSnap(uuid, name, bal))), dbExecutor);
    }

    public CompletableFuture<Void> saveAccountsBatchAsync(List<PlayerAccount> accounts) {
        if (accounts.isEmpty()) return CompletableFuture.completedFuture(null);
        List<AccountSnap> snaps = new ArrayList<>(accounts.size());
        for (PlayerAccount acc : accounts) {
            snaps.add(new AccountSnap(acc.getUuid(), acc.getUsername(), acc.getBalance()));
            acc.setDirty(false);
        }
        return CompletableFuture.runAsync(() -> writeAccountsBatch(snaps), dbExecutor);
    }

    public void saveAccountsBatchSync(List<PlayerAccount> accounts) {
        if (accounts.isEmpty() || connection == null) return;
        List<AccountSnap> snaps = new ArrayList<>(accounts.size());
        for (PlayerAccount acc : accounts) {
            snaps.add(new AccountSnap(acc.getUuid(), acc.getUsername(), acc.getBalance()));
            acc.setDirty(false);
        }
        writeAccountsBatch(snaps);
    }

    private synchronized void writeAccountsBatch(List<AccountSnap> snaps) {
        String sql = """
            INSERT INTO balances (uuid, username, balance) VALUES (?, ?, ?)
            ON CONFLICT(uuid) DO UPDATE SET username = excluded.username, balance = excluded.balance;
        """;
        try {
            connection.setAutoCommit(false);
            try (PreparedStatement ps = connection.prepareStatement(sql)) {
                for (AccountSnap snap : snaps) {
                    ps.setString(1, snap.uuid.toString());
                    ps.setString(2, snap.username);
                    ps.setDouble(3, snap.balance);
                    ps.addBatch();
                }
                ps.executeBatch();
            }
            connection.commit();
        } catch (SQLException ex) {
            plugin.getLogger().log(Level.SEVERE, "Error writing account batch", ex);
            try { connection.rollback(); } catch (SQLException ignored) {}
        } finally {
            try { connection.setAutoCommit(true); } catch (SQLException ignored) {}
        }
    }

    // ==========================================
    // Auctions & Claims
    // ==========================================

    public synchronized List<AuctionListing> loadAllAuctions() {
        List<AuctionListing> list = new ArrayList<>();
        String sql = "SELECT id, seller_uuid, seller_name, item_base64, price, created_at, expires_at FROM auctions";
        try (PreparedStatement ps = connection.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(new AuctionListing(
                        rs.getString("id"),
                        UUID.fromString(rs.getString("seller_uuid")),
                        rs.getString("seller_name"),
                        rs.getString("item_base64"),
                        rs.getDouble("price"),
                        rs.getLong("created_at"),
                        rs.getLong("expires_at")
                ));
            }
        } catch (SQLException ex) {
            plugin.getLogger().log(Level.SEVERE, "Error loading auctions", ex);
        }
        return list;
    }

    public CompletableFuture<Void> insertAuctionAsync(AuctionListing listing) {
        return CompletableFuture.runAsync(() -> {
            String sql = """
                INSERT INTO auctions (id, seller_uuid, seller_name, item_base64, price, created_at, expires_at)
                VALUES (?, ?, ?, ?, ?, ?, ?);
            """;
            synchronized (this) {
                try (PreparedStatement ps = connection.prepareStatement(sql)) {
                    ps.setString(1, listing.getId());
                    ps.setString(2, listing.getSellerUuid().toString());
                    ps.setString(3, listing.getSellerName());
                    ps.setString(4, listing.getItemBase64());
                    ps.setDouble(5, listing.getPrice());
                    ps.setLong(6, listing.getCreatedAt());
                    ps.setLong(7, listing.getExpiresAt());
                    ps.executeUpdate();
                } catch (SQLException ex) {
                    plugin.getLogger().log(Level.SEVERE, "Failed to insert auction", ex);
                }
            }
        }, dbExecutor);
    }

    public CompletableFuture<Void> deleteAuctionAsync(String id) {
        return CompletableFuture.runAsync(() -> {
            synchronized (this) {
                try (PreparedStatement ps = connection.prepareStatement("DELETE FROM auctions WHERE id = ?;")) {
                    ps.setString(1, id);
                    ps.executeUpdate();
                } catch (SQLException ex) {
                    plugin.getLogger().log(Level.SEVERE, "Failed to delete auction", ex);
                }
            }
        }, dbExecutor);
    }

    public synchronized List<AuctionClaim> loadAllClaims() {
        List<AuctionClaim> list = new ArrayList<>();
        String sql = "SELECT id, player_uuid, claim_type, amount, item_base64, created_at FROM auction_claims";
        try (PreparedStatement ps = connection.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(new AuctionClaim(
                        rs.getString("id"),
                        UUID.fromString(rs.getString("player_uuid")),
                        AuctionClaim.ClaimType.valueOf(rs.getString("claim_type")),
                        rs.getDouble("amount"),
                        rs.getString("item_base64"),
                        rs.getLong("created_at")
                ));
            }
        } catch (SQLException ex) {
            plugin.getLogger().log(Level.SEVERE, "Failed to load claims", ex);
        }
        return list;
    }

    public CompletableFuture<Void> insertClaimAsync(AuctionClaim claim) {
        return CompletableFuture.runAsync(() -> {
            String sql = """
                INSERT INTO auction_claims (id, player_uuid, claim_type, amount, item_base64, created_at)
                VALUES (?, ?, ?, ?, ?, ?);
            """;
            synchronized (this) {
                try (PreparedStatement ps = connection.prepareStatement(sql)) {
                    ps.setString(1, claim.getId());
                    ps.setString(2, claim.getPlayerUuid().toString());
                    ps.setString(3, claim.getType().name());
                    ps.setDouble(4, claim.getAmount());
                    ps.setString(5, claim.getItemBase64());
                    ps.setLong(6, claim.getCreatedAt());
                    ps.executeUpdate();
                } catch (SQLException ex) {
                    plugin.getLogger().log(Level.SEVERE, "Failed to insert claim", ex);
                }
            }
        }, dbExecutor);
    }

    public CompletableFuture<Void> deleteClaimAsync(String id) {
        return CompletableFuture.runAsync(() -> {
            synchronized (this) {
                try (PreparedStatement ps = connection.prepareStatement("DELETE FROM auction_claims WHERE id = ?;")) {
                    ps.setString(1, id);
                    ps.executeUpdate();
                } catch (SQLException ex) {
                    plugin.getLogger().log(Level.SEVERE, "Failed to delete claim", ex);
                }
            }
        }, dbExecutor);
    }

    // ==========================================
    // Virtual Stacked Spawners
    // ==========================================

    public synchronized Map<String, VirtualSpawner> loadAllSpawners() {
        Map<String, VirtualSpawner> map = new HashMap<>();
        String sql = "SELECT location_key, world, x, y, z, entity_type, stack_count, owner_uuid, storage_data FROM virtual_spawners";
        try (PreparedStatement ps = connection.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                try {
                    EntityType type = EntityType.valueOf(rs.getString("entity_type"));
                    VirtualSpawner spawner = new VirtualSpawner(
                            rs.getString("location_key"),
                            rs.getString("world"),
                            rs.getInt("x"),
                            rs.getInt("y"),
                            rs.getInt("z"),
                            type,
                            rs.getInt("stack_count"),
                            UUID.fromString(rs.getString("owner_uuid"))
                    );
                    spawner.deserializeDrops(rs.getString("storage_data"));
                    spawner.setDirty(false);
                    map.put(spawner.getLocationKey(), spawner);
                } catch (IllegalArgumentException ignored) {
                }
            }
        } catch (SQLException ex) {
            plugin.getLogger().log(Level.SEVERE, "Failed to load virtual spawners", ex);
        }
        return map;
    }

    public CompletableFuture<Void> saveSpawnersBatchAsync(List<VirtualSpawner> spawners) {
        if (spawners.isEmpty()) return CompletableFuture.completedFuture(null);
        List<SpawnerSnap> snaps = snapshotSpawners(spawners);
        return CompletableFuture.runAsync(() -> writeSpawnersBatch(snaps), dbExecutor);
    }

    public void saveSpawnersBatchSync(List<VirtualSpawner> spawners) {
        if (spawners.isEmpty() || connection == null) return;
        writeSpawnersBatch(snapshotSpawners(spawners));
    }

    private List<SpawnerSnap> snapshotSpawners(List<VirtualSpawner> spawners) {
        List<SpawnerSnap> snaps = new ArrayList<>(spawners.size());
        for (VirtualSpawner s : spawners) {
            snaps.add(new SpawnerSnap(
                    s.getLocationKey(), s.getWorldName(), s.getX(), s.getY(), s.getZ(),
                    s.getEntityType().name(), s.getStackCount(), s.getOwnerUuid().toString(),
                    s.serializeDrops()
            ));
            s.setDirty(false);
        }
        return snaps;
    }

    private synchronized void writeSpawnersBatch(List<SpawnerSnap> snaps) {
        String sql = """
            INSERT INTO virtual_spawners (location_key, world, x, y, z, entity_type, stack_count, owner_uuid, storage_data)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
            ON CONFLICT(location_key) DO UPDATE SET
                stack_count = excluded.stack_count,
                storage_data = excluded.storage_data;
        """;
        try {
            connection.setAutoCommit(false);
            try (PreparedStatement ps = connection.prepareStatement(sql)) {
                for (SpawnerSnap s : snaps) {
                    ps.setString(1, s.locationKey);
                    ps.setString(2, s.world);
                    ps.setInt(3, s.x);
                    ps.setInt(4, s.y);
                    ps.setInt(5, s.z);
                    ps.setString(6, s.entityType);
                    ps.setInt(7, s.stackCount);
                    ps.setString(8, s.ownerUuid);
                    ps.setString(9, s.storageData);
                    ps.addBatch();
                }
                ps.executeBatch();
            }
            connection.commit();
        } catch (SQLException ex) {
            plugin.getLogger().log(Level.SEVERE, "Failed to save virtual spawners batch", ex);
            try { connection.rollback(); } catch (SQLException ignored) {}
        } finally {
            try { connection.setAutoCommit(true); } catch (SQLException ignored) {}
        }
    }

    public CompletableFuture<Void> deleteSpawnerAsync(String locationKey) {
        return CompletableFuture.runAsync(() -> {
            synchronized (this) {
                try (PreparedStatement ps = connection.prepareStatement("DELETE FROM virtual_spawners WHERE location_key = ?;")) {
                    ps.setString(1, locationKey);
                    ps.executeUpdate();
                } catch (SQLException ex) {
                    plugin.getLogger().log(Level.SEVERE, "Failed to delete spawner", ex);
                }
            }
        }, dbExecutor);
    }

    // ==========================================
    // Bounties
    // ==========================================

    public synchronized Map<UUID, BountyEntry> loadAllBounties() {
        Map<UUID, BountyEntry> map = new HashMap<>();
        String sql = "SELECT target_uuid, target_name, amount, setter_name, updated_at FROM bounties";
        try (PreparedStatement ps = connection.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                UUID uuid = UUID.fromString(rs.getString("target_uuid"));
                map.put(uuid, new BountyEntry(
                        uuid,
                        rs.getString("target_name"),
                        rs.getDouble("amount"),
                        rs.getString("setter_name"),
                        rs.getLong("updated_at")
                ));
            }
        } catch (SQLException ex) {
            plugin.getLogger().log(Level.SEVERE, "Failed to load bounties", ex);
        }
        return map;
    }

    public CompletableFuture<Void> upsertBountyAsync(BountyEntry entry) {
        UUID uuid = entry.getTargetUuid();
        String name = entry.getTargetName();
        double amount = entry.getAmount();
        String setter = entry.getLastSetterName();
        long updated = entry.getUpdatedAt();

        return CompletableFuture.runAsync(() -> {
            String sql = """
                INSERT INTO bounties (target_uuid, target_name, amount, setter_name, updated_at)
                VALUES (?, ?, ?, ?, ?)
                ON CONFLICT(target_uuid) DO UPDATE SET
                    target_name = excluded.target_name,
                    amount = excluded.amount,
                    setter_name = excluded.setter_name,
                    updated_at = excluded.updated_at;
            """;
            synchronized (this) {
                try (PreparedStatement ps = connection.prepareStatement(sql)) {
                    ps.setString(1, uuid.toString());
                    ps.setString(2, name);
                    ps.setDouble(3, amount);
                    ps.setString(4, setter);
                    ps.setLong(5, updated);
                    ps.executeUpdate();
                } catch (SQLException ex) {
                    plugin.getLogger().log(Level.SEVERE, "Failed to save bounty", ex);
                }
            }
        }, dbExecutor);
    }

    public CompletableFuture<Void> deleteBountyAsync(UUID targetUuid) {
        return CompletableFuture.runAsync(() -> {
            synchronized (this) {
                try (PreparedStatement ps = connection.prepareStatement("DELETE FROM bounties WHERE target_uuid = ?;")) {
                    ps.setString(1, targetUuid.toString());
                    ps.executeUpdate();
                } catch (SQLException ex) {
                    plugin.getLogger().log(Level.SEVERE, "Failed to delete bounty", ex);
                }
            }
        }, dbExecutor);
    }

    // ==========================================
    // Server Data (Spawn, etc.)
    // ==========================================

    public synchronized String getServerData(String key) {
        String sql = "SELECT data_value FROM server_data WHERE data_key = ?;";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, key);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getString("data_value");
                }
            }
        } catch (SQLException ex) {
            plugin.getLogger().log(Level.SEVERE, "Failed to get server_data " + key, ex);
        }
        return null;
    }

    public CompletableFuture<Void> setServerDataAsync(String key, String value) {
        return CompletableFuture.runAsync(() -> {
            String sql = """
                INSERT INTO server_data (data_key, data_value) VALUES (?, ?)
                ON CONFLICT(data_key) DO UPDATE SET data_value = excluded.data_value;
            """;
            synchronized (this) {
                try (PreparedStatement ps = connection.prepareStatement(sql)) {
                    ps.setString(1, key);
                    ps.setString(2, value);
                    ps.executeUpdate();
                } catch (SQLException ex) {
                    plugin.getLogger().log(Level.SEVERE, "Failed to save server_data " + key, ex);
                }
            }
        }, dbExecutor);
    }

    private record AccountSnap(UUID uuid, String username, double balance) {
    }

    private record SpawnerSnap(String locationKey, String world, int x, int y, int z,
                               String entityType, int stackCount, String ownerUuid, String storageData) {
    }
}
