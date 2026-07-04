package com.monarch.monlogin.command;

import com.monarch.monlogin.MonLogin;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class MLoginCommand implements CommandExecutor, TabCompleter {
    private final MonLogin plugin;

    public MLoginCommand(MonLogin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("monlogin.admin")) {
            sender.sendMessage(ChatColor.translateAlternateColorCodes('&', plugin.getConfigManager().getMessage("no-permission")));
            return true;
        }

        if (args.length == 0) {
            showHelp(sender);
            return true;
        }

        String sub = args[0].toLowerCase();
        if (sub.equals("setspawn")) {
            if (!(sender instanceof Player)) {
                sender.sendMessage("Setting spawn-points requires active in-game entities.");
                return true;
            }

            Player player = (Player) sender;
            Location loc = player.getLocation();
            plugin.getConfigManager().setLoginSpawn(loc);
            player.sendMessage(ChatColor.GREEN + "Saved authorization boundary coordinate points successfully.");
            return true;

        } else if (sub.equals("unregister")) {
            if (args.length != 2) {
                sender.sendMessage(ChatColor.RED + "Usage: /mlogin unregister <username>");
                return true;
            }

            String targetName = args[1];
            plugin.getAuthManager().unregisterPlayer(targetName).thenAccept(success -> {
                if (success) {
                    plugin.getServer().getScheduler().runTask(plugin, () -> {
                        sender.sendMessage(ChatColor.GREEN + "Removed register profile for user: " + targetName);
                    });
                    
                    Player onlineTarget = plugin.getServer().getPlayerExact(targetName);
                    if (onlineTarget != null) {
                        plugin.getServer().getScheduler().runTask(plugin, () -> {
                            plugin.getAuthManager().setAuthenticated(onlineTarget, false);
                            plugin.getAuthListener().getRegisteredCache().put(onlineTarget.getUniqueId(), false);
                            onlineTarget.kickPlayer(ChatColor.RED + "An administrator removed your registration profile.");
                        });
                    }
                } else {
                    plugin.getServer().getScheduler().runTask(plugin, () -> {
                        sender.sendMessage(ChatColor.RED + "No registration found for: " + targetName);
                    });
                }
            });
            return true;
        }

        showHelp(sender);
        return true;
    }

    private void showHelp(CommandSender sender) {
        sender.sendMessage(ChatColor.GRAY + "--- " + ChatColor.GOLD + "MonLogin Administrator Options" + ChatColor.GRAY + " ---");
        sender.sendMessage(ChatColor.YELLOW + "/mlogin setspawn " + ChatColor.WHITE + "- Places login spawn boundaries at your present location.");
        sender.sendMessage(ChatColor.YELLOW + "/mlogin unregister <username> " + ChatColor.WHITE + "- Deletes accounts from database records (even offline users).");
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!sender.hasPermission("monlogin.admin")) {
            return Collections.emptyList();
        }

        if (args.length == 1) {
            List<String> completions = new ArrayList<>();
            completions.add("setspawn");
            completions.add("unregister");
            return completions;
        }

        return Collections.emptyList();
    }
}
