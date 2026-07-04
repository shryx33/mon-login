package com.monarch.monlogin.listener;

import com.monarch.monlogin.MonLogin;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.player.*;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class AuthListener implements Listener {
    private final MonLogin plugin;
    private final Map<UUID, Boolean> registeredCache = new ConcurrentHashMap<>();

    public AuthListener(MonLogin plugin) {
        this.plugin = plugin;
    }

    public Map<UUID, Boolean> getRegisteredCache() {
        return registeredCache;
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPlayerJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        UUID uuid = player.getUniqueId();

        // Safe Geyser/Floodgate Bedrock Auto-Auth Check
        if (plugin.isBedrockPlayer(uuid)) {
            plugin.getAuthManager().setAuthenticated(player, true);
            player.sendMessage(ChatColor.translateAlternateColorCodes('&', plugin.getConfigManager().getMessage("bedrock-auto-login")));
            return;
        }

        // Safe Premium-Session Auto-Auth Check
        String ip = player.getAddress().getAddress().getHostAddress();
        plugin.getAuthManager().getPlayerData(player.getName()).thenAccept(data -> {
            if (data != null) {
                registeredCache.put(uuid, true);
                long sessionTimeoutMs = plugin.getConfig().getLong("session.timeout-minutes", 10080) * 60 * 1000;
                boolean sessionEnabled = plugin.getConfig().getBoolean("session.enabled", true);
                boolean ipMatches = data.getIpAddress().equalsIgnoreCase(ip);
                boolean withinTimeout = (System.currentTimeMillis() - data.getLastLogin()) < sessionTimeoutMs;

                if (sessionEnabled && ipMatches && withinTimeout) {
                    plugin.getAuthManager().setAuthenticated(player, true);
                    plugin.getServer().getScheduler().runTask(plugin, () -> {
                        player.sendMessage(ChatColor.translateAlternateColorCodes('&', plugin.getConfigManager().getMessage("premium-auto-login")));
                        
                        // Safety fallback location restoration
                        Location fallbackLoc = data.getOriginalLocation();
                        if (fallbackLoc != null) {
                            player.teleport(fallbackLoc);
                        }
                    });
                    return;
                }
            } else {
                registeredCache.put(uuid, false);
            }

            // Unauthenticated player lockdown sequence
            plugin.getServer().getScheduler().runTask(plugin, () -> {
                plugin.getAuthManager().setAuthenticated(player, false);
                plugin.getAuthManager().saveOriginalLocation(player, player.getLocation());

                Location loginSpawn = plugin.getConfigManager().getLoginSpawn();
                if (loginSpawn != null) {
                    player.teleport(loginSpawn);
                }

                startActionbarTask(player);
                startTimeoutTask(player);
            });
        });
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onPlayerQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        UUID uuid = player.getUniqueId();
        registeredCache.remove(uuid);
        plugin.getAuthManager().setAuthenticated(player, false);
    }

    private void startActionbarTask(Player player) {
        new BukkitRunnable() {
            @Override
            public void run() {
                if (!player.isOnline() || plugin.getAuthManager().isAuthenticated(player)) {
                    this.cancel();
                    return;
                }

                boolean registered = registeredCache.getOrDefault(player.getUniqueId(), false);
                String messageKey = registered ? "actionbar-login-prompt" : "actionbar-register-prompt";
                String rawMessage = plugin.getConfigManager().getMessage(messageKey);
                String coloredMsg = ChatColor.translateAlternateColorCodes('&', rawMessage);

                // Pure cross-version action bar compatible packet sender (Legacy 1.8 up to latest 1.21+)
                player.spigot().sendMessage(net.md_5.bungee.api.ChatMessageType.ACTION_BAR,
                        net.md_5.bungee.api.chat.TextComponent.fromLegacyText(coloredMsg));
            }
        }.runTaskTimer(plugin, 0L, 20L);
    }

    private void startTimeoutTask(Player player) {
        int timeoutSeconds = plugin.getConfig().getInt("security.timeout-seconds", 60);
        new BukkitRunnable() {
            int ticks = 0;
            @Override
            public void run() {
                if (!player.isOnline()) {
                    this.cancel();
                    return;
                }
                if (plugin.getAuthManager().isAuthenticated(player)) {
                    this.cancel();
                    return;
                }
                if (ticks >= timeoutSeconds) {
                    player.kickPlayer(ChatColor.translateAlternateColorCodes('&', plugin.getConfigManager().getMessage("login-timeout")));
                    this.cancel();
                    return;
                }
                ticks++;
            }
        }.runTaskTimer(plugin, 0L, 20L);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPlayerMove(PlayerMoveEvent event) {
        Player player = event.getPlayer();
        if (!plugin.getAuthManager().isAuthenticated(player)) {
            Location from = event.getFrom();
            Location to = event.getTo();
            if (to == null || from.getX() != to.getX() || from.getZ() != to.getZ() || from.getY() != to.getY()) {
                event.setTo(from.setDirection(to.getDirection())); // Allows visual look around but isolates coordinates
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onChat(AsyncPlayerChatEvent event) {
        Player player = event.getPlayer();
        if (!plugin.getAuthManager().isAuthenticated(player)) {
            event.setCancelled(true);
            player.sendMessage(ChatColor.translateAlternateColorCodes('&', plugin.getConfigManager().getMessage("authenticate-first")));
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onCommand(PlayerCommandPreprocessEvent event) {
        Player player = event.getPlayer();
        if (!plugin.getAuthManager().isAuthenticated(player)) {
            String message = event.getMessage().toLowerCase();
            if (!message.startsWith("/login") && !message.startsWith("/register")) {
                event.setCancelled(true);
                player.sendMessage(ChatColor.translateAlternateColorCodes('&', plugin.getConfigManager().getMessage("authenticate-first")));
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onBlockPlace(BlockPlaceEvent event) {
        if (!plugin.getAuthManager().isAuthenticated(event.getPlayer())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onBlockBreak(BlockBreakEvent event) {
        if (!plugin.getAuthManager().isAuthenticated(event.getPlayer())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onEntityDamage(EntityDamageEvent event) {
        if (event.getEntity() instanceof Player) {
            Player player = (Player) event.getEntity();
            if (!plugin.getAuthManager().isAuthenticated(player)) {
                event.setCancelled(true);
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onEntityDamageByEntity(EntityDamageByEntityEvent event) {
        if (event.getDamager() instanceof Player) {
            Player player = (Player) event.getDamager();
            if (!plugin.getAuthManager().isAuthenticated(player)) {
                event.setCancelled(true);
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onInteract(PlayerInteractEvent event) {
        if (!plugin.getAuthManager().isAuthenticated(event.getPlayer())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onItemDrop(PlayerDropItemEvent event) {
        if (!plugin.getAuthManager().isAuthenticated(event.getPlayer())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onItemPickup(PlayerAttemptPickupItemEvent event) {
        if (!plugin.getAuthManager().isAuthenticated(event.getPlayer())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onInventoryOpen(InventoryOpenEvent event) {
        if (event.getPlayer() instanceof Player) {
            Player player = (Player) event.getPlayer();
            if (!plugin.getAuthManager().isAuthenticated(player)) {
                event.setCancelled(true);
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onInventoryClick(InventoryClickEvent event) {
        if (event.getWhoClicked() instanceof Player) {
            Player player = (Player) event.getWhoClicked();
            if (!plugin.getAuthManager().isAuthenticated(player)) {
                event.setCancelled(true);
            }
        }
    }
}
