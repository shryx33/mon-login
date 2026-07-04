package com.monarch.monlogin.manager;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;

import java.util.UUID;

public class PlayerData {
    private final String username;
    private final UUID uuid;
    private final String passwordHash;
    private final String ipAddress;
    private final long lastLogin;
    private final boolean isPremium;
    private final String worldName;
    private final double x, y, z;
    private final float yaw, pitch;

    public PlayerData(String username, UUID uuid, String passwordHash, String ipAddress, long lastLogin, boolean isPremium,
                      String worldName, double x, double y, double z, float yaw, float pitch) {
        this.username = username;
        this.uuid = uuid;
        this.passwordHash = passwordHash;
        this.ipAddress = ipAddress;
        this.lastLogin = lastLogin;
        this.isPremium = isPremium;
        this.worldName = worldName;
        this.x = x;
        this.y = y;
        this.z = z;
        this.yaw = yaw;
        this.pitch = pitch;
    }

    public String getUsername() { return username; }
    public UUID getUuid() { return uuid; }
    public String getPasswordHash() { return passwordHash; }
    public String getIpAddress() { return ipAddress; }
    public long getLastLogin() { return lastLogin; }
    public boolean isPremium() { return isPremium; }

    public Location getOriginalLocation() {
        if (worldName == null) return null;
        World world = Bukkit.getWorld(worldName);
        if (world == null) return null;
        return new Location(world, x, y, z, yaw, pitch);
    }
}
