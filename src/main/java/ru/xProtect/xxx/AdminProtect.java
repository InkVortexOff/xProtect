package ru.xProtect.xxx;

import org.bukkit.plugin.java.JavaPlugin;

public class AdminProtect extends JavaPlugin {

    private AuthManager authManager;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        authManager = new AuthManager(this);
        getServer().getPluginManager().registerEvents(authManager, this);

        getCommand("pas").setExecutor(authManager);
        getCommand("admins-online").setExecutor(authManager);
        getCommand("admins-logs").setExecutor(authManager);

        getLogger().info("AdminProtect включён.");
        getLogger().info("Разработчик: xDev");
        getLogger().info("Специально для CoinsMC.");
    }

    @Override
    public void onDisable() {
        if (authManager != null) {
            authManager.saveLogs();
        }
        getLogger().info("AdminProtect выключен.");
        getLogger().info("Разработчик: xDev");
        getLogger().info("Специально для CoinsMC.");
    }
}
