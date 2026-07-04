package com.monarch.monlogin.manager;

import com.monarch.monlogin.MonLogin;
import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.sql.*;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CompletableFuture;

public class AuthManager {
    private final MonLogin plugin;
    private final Set<UUID> authenticatedPlayers = ConcurrentHashMap.newKeySet();
    private final Map<UUID, Location> originalLocations = new ConcurrentHashMap<>();

    public AuthManager(MonLogin plugin) {
        this.plugin = plugin;
    }

    public boolean isAuthenticated(Player player) {
        return authenticatedPlayers.contains(player.getUniqueId());
    }

    public void setAuthenticated(Player player, boolean auth) {
        if (auth) {
            authenticatedPlayers.add(player.getUniqueId());
        } else {
            authenticatedPlayers.remove(player.getUniqueId());
        }
    }

    public void saveOriginalLocation(Player player, Location loc) {
        originalLocations.put(player.getUniqueId(), loc);
    }

    public Location getOriginalLocation(Player player) {
        return originalLocations.remove(player.getUniqueId());
    }

    public CompletableFuture<Integer> getIpCount(String ip) {
        return CompletableFuture.supplyAsync(() -> {
            String sql = "SELECT COUNT(*) FROM mon_login_players WHERE ip_address = ?";
            try (Connection conn = plugin.getDatabaseManager().getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, ip);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        return rs.getInt(1);
                    }
                }
            } catch (SQLException e) {
                plugin.getLogger().severe("Failed to retrieve IP account counts: " + e.getMessage());
            }
            return 0;
        });
    }

    public CompletableFuture<Boolean> isRegistered(String username) {
        return CompletableFuture.supplyAsync(() -> {
            String sql = "SELECT 1 FROM mon_login_players WHERE LOWER(username) = ?";
            try (Connection conn = plugin.getDatabaseManager().getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, username.toLowerCase());
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next();
                }
            } catch (SQLException e) {
                plugin.getLogger().severe("Failed to check registration status: " + e.getMessage());
            }
            return false;
        });
    }

    public CompletableFuture<PlayerData> getPlayerData(String username) {
        return CompletableFuture.supplyAsync(() -> {
            String sql = "SELECT * FROM mon_login_players WHERE LOWER(username) = ?";
            try (Connection conn = plugin.getDatabaseManager().getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, username.toLowerCase());
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        return new PlayerData(
                                rs.getString("username"),
                                UUID.fromString(rs.getString("uuid")),
                                rs.getString("password_hash"),
                                rs.getString("ip_address"),
                                rs.getLong("last_login"),
                                rs.getBoolean("is_premium"),
                                rs.getString("world"),
                                rs.getDouble("x"),
                                rs.getDouble("y"),
                                rs.getDouble("z"),
                                rs.getFloat("yaw"),
                                rs.getFloat("pitch")
                        );
                    }
                }
            } catch (SQLException e) {
                plugin.getLogger().severe("Failed to read player database records: " + e.getMessage());
            }
            return null;
        });
    }

    public CompletableFuture<Boolean> registerPlayer(String username, UUID uuid, String passwordHash, String ip, Location originalLoc) {
        return CompletableFuture.supplyAsync(() -> {
            String sql = "INSERT INTO mon_login_players (username, uuid, password_hash, ip_address, last_login, is_premium, world, x, y, z, yaw, pitch) " +
                    "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
            try (Connection conn = plugin.getDatabaseManager().getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, username);
                ps.setString(2, uuid.toString());
                ps.setString(3, passwordHash);
                ps.setString(4, ip);
                ps.setLong(5, System.currentTimeMillis());
                ps.setBoolean(6, false);
                if (originalLoc != null) {
                    ps.setString(7, originalLoc.getWorld().getName());
                    ps.setDouble(8, originalLoc.getX());
                    ps.setDouble(9, originalLoc.getY());
                    ps.setDouble(10, originalLoc.getZ());
                    ps.setFloat(11, originalLoc.getYaw());
                    ps.setFloat(12, originalLoc.getPitch());
                } else {
                    ps.setNull(7, Types.VARCHAR);
                    ps.setNull(8, Types.DOUBLE);
                    ps.setNull(9, Types.DOUBLE);
                    ps.setNull(10, Types.DOUBLE);
                    ps.setNull(11, Types.FLOAT);
                    ps.setNull(12, Types.FLOAT);
                }
                ps.executeUpdate();
                return true;
            } catch (SQLException e) {
                plugin.getLogger().severe("Registration database write failed: " + e.getMessage());
            }
            return false;
        });
    }

    public CompletableFuture<Void> updateLoginSession(String username, String ip, Location originalLoc) {
        return CompletableFuture.runAsync(() -> {
            String sql = "UPDATE mon_login_players SET ip_address = ?, last_login = ?, world = ?, x = ?, y = ?, z = ?, yaw = ?, pitch = ? WHERE LOWER(username) = ?";
            try (Connection conn = plugin.getDatabaseManager().getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, ip);
                ps.setLong(2, System.currentTimeMillis());
                if (originalLoc != null) {
                    ps.setString(3, originalLoc.getWorld().getName());
                    ps.setDouble(4, originalLoc.getX());
                    ps.setDouble(5, originalLoc.getY());
                    ps.setDouble(6, originalLoc.getZ());
                    ps.setFloat(7, originalLoc.getYaw());
                    ps.setFloat(8, originalLoc.getPitch());
                } else {
                    ps.setNull(3, Types.VARCHAR);
                    ps.setNull(4, Types.DOUBLE);
                    ps.setNull(5, Types.DOUBLE);
                    ps.setNull(6, Types.DOUBLE);
                    ps.setNull(7, Types.FLOAT);
                    ps.setNull(8, Types.FLOAT);
                }
                ps.setString(9, username.toLowerCase());
                ps.executeUpdate();
            } catch (SQLException e) {
                plugin.getLogger().severe("Updating player session record failed: " + e.getMessage());
            }
        });
    }

    public CompletableFuture<Boolean> unregisterPlayer(String username) {
        return CompletableFuture.supplyAsync(() -> {
            String sql = "DELETE FROM mon_login_players WHERE LOWER(username) = ?";
            try (Connection conn = plugin.getDatabaseManager().getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, username.toLowerCase());
                int rows = ps.executeUpdate();
                return rows > 0;
            } catch (SQLException e) {
                plugin.getLogger().severe("Unregistration record removal failed: " + e.getMessage());
            }
            return false;
        });
    }
}
