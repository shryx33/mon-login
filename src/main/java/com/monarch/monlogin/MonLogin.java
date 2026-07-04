package com.monarch.monlogin;

import com.monarch.monlogin.command.LoginCommand;
import com.monarch.monlogin.command.MLoginCommand;
import com.monarch.monlogin.command.RegisterCommand;
import com.monarch.monlogin.database.DatabaseManager;
import com.monarch.monlogin.listener.AuthListener;
import com.monarch.monlogin.manager.AuthManager;
import com.monarch.monlogin.manager.ConfigManager;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.UUID;

public final class MonLogin extends JavaPlugin {
    private DatabaseManager databaseManager;
    private ConfigManager configManager;
    private AuthManager authManager;
    private AuthListener authListener;

    @Override
    public void onEnable() {
        getLogger().info("Bootstrapping mon-login by author monarch...");

        // Config setup
        this.configManager = new ConfigManager(this);
        this.configManager.init();

        // Database pool activation
        this.databaseManager = new DatabaseManager(this);
        this.databaseManager.init();

        this.authManager = new AuthManager(this);

        // Listeners setup
        this.authListener = new AuthListener(this);
        getServer().getPluginManager().registerEvents(authListener, this);

        // Registers executors
        getCommand("register").setExecutor(new RegisterCommand(this));
        getCommand("login").setExecutor(new LoginCommand(this));
        
        MLoginCommand mLoginCmd = new MLoginCommand(this);
        getCommand("mlogin").setExecutor(mLoginCmd);
        getCommand("mlogin").setTabCompleter(mLoginCmd);

        getLogger().info("Successfully initialized mon-login with full Java 21 support.");
    }

    @Override
    public void onDisable() {
        getLogger().info("Disabling database engines...");
        if (databaseManager != null) {
            databaseManager.close();
        }
        getLogger().info("mon-login operations safely concluded.");
    }

    public DatabaseManager getDatabaseManager() { return databaseManager; }
    public ConfigManager getConfigManager() { return configManager; }
    public AuthManager getAuthManager() { return authManager; }
    public AuthListener getAuthListener() { return authListener; }

    public boolean isBedrockPlayer(UUID uuid) {
        if (getServer().getPluginManager().isPluginEnabled("Floodgate")) {
            try {
                return org.geysermc.floodgate.api.FloodgateApi.getInstance().isFloodgatePlayer(uuid);
            } catch (NoClassDefFoundError | Exception ignored) {
            }
        }
        return false;
    }
}
