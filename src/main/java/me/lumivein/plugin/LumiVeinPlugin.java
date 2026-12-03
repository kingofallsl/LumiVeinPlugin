package me.lumivein.plugin;

import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * LumiVein main class: 3D Glowing Ores pack manager for Spigot, Paper, Purpur, Folia and Arclight.
 */
public final class LumiVeinPlugin extends JavaPlugin {

    private SchedulerAdapter scheduler;
    private PackManager packManager;
    private SparkleManager sparkleManager;
    private UpdateChecker updateChecker;
    private MenuManager menuManager;

    @Override
    public void onEnable() {
        saveDefaultConfig();

        scheduler = new SchedulerAdapter(this);
        packManager = new PackManager(this);
        sparkleManager = new SparkleManager(this);
        updateChecker = new UpdateChecker(this);
        menuManager = new MenuManager(this);

        PluginManager pluginManager = getServer().getPluginManager();
        pluginManager.registerEvents(new JoinListener(this), this);
        pluginManager.registerEvents(menuManager, this);

        LumiVeinCommand executor = new LumiVeinCommand(this);
        PluginCommand command = getCommand("lumivein");
        if (command != null) {
            command.setExecutor(executor);
            command.setTabCompleter(executor);
        }

        packManager.warnIfNotConfigured();

        // Players already online (for example after /reload).
        for (Player player : getServer().getOnlinePlayers()) {
            sparkleManager.start(player);
        }

        if (getConfig().getBoolean("update-checker.enabled", true)) {
            updateChecker.checkAsync().thenRun(updateChecker::logResult);
        }

        getLogger().info("LumiVein enabled. Folia mode: " + scheduler.isFolia());
    }

    @Override
    public void onDisable() {
        if (sparkleManager != null) {
            sparkleManager.stopAll();
        }
        if (packManager != null) {
            packManager.save();
        }
    }

    /** Reloads config.yml and clears caches. */
    public void reloadPlugin() {
        reloadConfig();
        sparkleManager.clearCache();
        packManager.warnIfNotConfigured();
        for (Player player : getServer().getOnlinePlayers()) {
            sparkleManager.start(player);
        }
    }

    public SchedulerAdapter getScheduler() {
        return scheduler;
    }

    public PackManager getPackManager() {
        return packManager;
    }

    public SparkleManager getSparkleManager() {
        return sparkleManager;
    }

    public UpdateChecker getUpdateChecker() {
        return updateChecker;
    }

    public MenuManager getMenuManager() {
        return menuManager;
    }
}
