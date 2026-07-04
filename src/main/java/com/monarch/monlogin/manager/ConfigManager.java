package com.monarch.monlogin.manager;

import com.monarch.monlogin.MonLogin;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.file.FileConfiguration;

public class ConfigManager {
    private final MonLogin plugin;

    public ConfigManager(MonLogin plugin) {
        this.plugin = plugin;
    }

    public void init() {
        plugin.saveDefaultConfig();
        plugin.reloadConfig();
    }

    public String getMessage(String key) {
        return plugin.getConfig().getString("messages." + key, "&cWarning: Missing message key: " + key);
    }

    public Location getLoginSpawn() {
        FileConfiguration config = plugin.getConfig();
        if (!config.contains("spawn.world")) {
            return null;
        }

        String worldName = config.getString("spawn.world");
        World world = Bukkit.getWorld(worldName);
        if (world == null) {
            return null;
        }

        double x = config.getDouble("spawn.x");
        double y = config.getDouble("spawn.y");
        double z = config.getDouble("spawn.z");
        float yaw = (float) config.getDouble("spawn.yaw");
        float pitch = (float) config.getDouble("spawn.pitch");

        return new Location(world, x, y, z, yaw, pitch);
    }

    public void setLoginSpawn(Location loc) {
        FileConfiguration config = plugin.getConfig();
        config.set("spawn.world", loc.getWorld().getName());
        config.set("spawn.x", loc.getX());
        config.set("spawn.y", loc.getY());
        config.set("spawn.z", loc.getZ());
        config.set("spawn.yaw", loc.getYaw());
        config.set("spawn.pitch", loc.getPitch());
        plugin.saveConfig();
    }
}
