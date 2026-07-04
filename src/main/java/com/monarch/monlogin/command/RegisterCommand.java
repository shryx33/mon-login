package com.monarch.monlogin.command;

import com.monarch.monlogin.MonLogin;
import com.monarch.monlogin.util.PasswordUtils;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.UUID;

public class RegisterCommand implements CommandExecutor {
    private final MonLogin plugin;

    public RegisterCommand(MonLogin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player)) {
            sender.sendMessage("This executor interface can only process in-game client requests.");
            return true;
        }

        Player player = (Player) sender;
        if (plugin.getAuthManager().isAuthenticated(player)) {
            player.sendMessage(ChatColor.translateAlternateColorCodes('&', plugin.getConfigManager().getMessage("already-authenticated")));
            return true;
        }

        plugin.getAuthManager().isRegistered(player.getName()).thenAccept(registered -> {
            if (registered) {
                plugin.getServer().getScheduler().runTask(plugin, () -> {
                    player.sendMessage(ChatColor.translateAlternateColorCodes('&', plugin.getConfigManager().getMessage("already-registered")));
                });
                return;
            }

            if (args.length != 2) {
                plugin.getServer().getScheduler().runTask(plugin, () -> {
                    player.sendMessage(ChatColor.translateAlternateColorCodes('&', plugin.getConfigManager().getMessage("register-usage")));
                });
                return;
            }

            String pass1 = args[0];
            String pass2 = args[1];

            if (!pass1.equals(pass2)) {
                plugin.getServer().getScheduler().runTask(plugin, () -> {
                    player.sendMessage(ChatColor.translateAlternateColorCodes('&', plugin.getConfigManager().getMessage("passwords-dont-match")));
                });
                return;
            }

            int minLength = plugin.getConfig().getInt("security.min-password-length", 6);
            if (pass1.length() < minLength) {
                plugin.getServer().getScheduler().runTask(plugin, () -> {
                    player.sendMessage(ChatColor.translateAlternateColorCodes('&', plugin.getConfigManager().getMessage("password-too-short")
                            .replace("%min%", String.valueOf(minLength))));
                });
                return;
            }

            String ip = player.getAddress().getAddress().getHostAddress();
            plugin.getAuthManager().getIpCount(ip).thenAccept(count -> {
                int maxIps = plugin.getConfig().getInt("ip-limiter.max-accounts", 3);
                if (count >= maxIps) {
                    plugin.getServer().getScheduler().runTask(plugin, () -> {
                        player.sendMessage(ChatColor.translateAlternateColorCodes('&', plugin.getConfigManager().getMessage("ip-limit-reached")));
                    });
                    return;
                }

                String passwordHash = PasswordUtils.hashPassword(pass1, player.getName().toLowerCase());
                UUID uuid = player.getUniqueId();
                Location originalLoc = plugin.getAuthManager().getOriginalLocation(player);

                plugin.getAuthManager().registerPlayer(player.getName(), uuid, passwordHash, ip, originalLoc).thenAccept(success -> {
                    if (success) {
                        plugin.getAuthManager().setAuthenticated(player, true);
                        plugin.getAuthListener().getRegisteredCache().put(uuid, true);

                        plugin.getServer().getScheduler().runTask(plugin, () -> {
                            if (originalLoc != null) {
                                player.teleport(originalLoc);
                            }
                            player.sendMessage(ChatColor.translateAlternateColorCodes('&', plugin.getConfigManager().getMessage("register-success")));
                        });
                    } else {
                        plugin.getServer().getScheduler().runTask(plugin, () -> {
                            player.sendMessage(ChatColor.RED + "Database execution error during signup.");
                        });
                    }
                });
            });
        });

        return true;
    }
}
