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

public class LoginCommand implements CommandExecutor {
    private final MonLogin plugin;

    public LoginCommand(MonLogin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player)) {
            sender.sendMessage("This command is exclusively usable by in-game players.");
            return true;
        }

        Player player = (Player) sender;
        UUID uuid = player.getUniqueId();

        if (plugin.getAuthManager().isAuthenticated(player)) {
            player.sendMessage(ChatColor.translateAlternateColorCodes('&', plugin.getConfigManager().getMessage("already-authenticated")));
            return true;
        }

        plugin.getAuthManager().isRegistered(player.getName()).thenAccept(registered -> {
            if (!registered) {
                plugin.getServer().getScheduler().runTask(plugin, () -> {
                    player.sendMessage(ChatColor.translateAlternateColorCodes('&', plugin.getConfigManager().getMessage("not-registered")));
                });
                return;
            }

            if (args.length != 1) {
                plugin.getServer().getScheduler().runTask(plugin, () -> {
                    player.sendMessage(ChatColor.translateAlternateColorCodes('&', plugin.getConfigManager().getMessage("login-usage")));
                });
                return;
            }

            String password = args[0];
            plugin.getAuthManager().getPlayerData(player.getName()).thenAccept(data -> {
                if (data == null) {
                    plugin.getServer().getScheduler().runTask(plugin, () -> {
                        player.sendMessage(ChatColor.RED + "Data lookup failed.");
                    });
                    return;
                }

                String computedHash = PasswordUtils.hashPassword(password, player.getName().toLowerCase());
                if (computedHash.equals(data.getPasswordHash())) {
                    plugin.getAuthManager().setAuthenticated(player, true);
                    
                    String ip = player.getAddress().getAddress().getHostAddress();
                    Location originalLoc = plugin.getAuthManager().getOriginalLocation(player);
                    if (originalLoc == null) {
                        originalLoc = data.getOriginalLocation();
                    }

                    plugin.getAuthManager().updateLoginSession(player.getName(), ip, originalLoc);

                    Location finalLoc = originalLoc;
                    plugin.getServer().getScheduler().runTask(plugin, () -> {
                        if (finalLoc != null) {
                            player.teleport(finalLoc);
                        }
                        player.sendMessage(ChatColor.translateAlternateColorCodes('&', plugin.getConfigManager().getMessage("login-success")));
                    });
                } else {
                    plugin.getServer().getScheduler().runTask(plugin, () -> {
                        player.sendMessage(ChatColor.translateAlternateColorCodes('&', plugin.getConfigManager().getMessage("incorrect-password")));
                    });
                }
            });
        });

        return true;
    }
}
