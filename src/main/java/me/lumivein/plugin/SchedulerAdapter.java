package me.lumivein.plugin;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;

/**
 * Scheduler wrapper that uses Folia's region schedulers when available
 * and falls back to the classic Bukkit scheduler on Spigot, Paper, Purpur and Arclight.
 */
public final class SchedulerAdapter {

    /** Cancellable handle returned by every scheduled task. */
    public interface TaskHandle {
        void cancel();
    }

    private final Plugin plugin;
    private final boolean folia;

    public SchedulerAdapter(Plugin plugin) {
        this.plugin = plugin;
        this.folia = detectFolia();
    }

    private static boolean detectFolia() {
        try {
            Class.forName("io.papermc.paper.threadedregions.RegionizedServer");
            return true;
        } catch (ClassNotFoundException ex) {
            return false;
        }
    }

    public boolean isFolia() {
        return folia;
    }

    public TaskHandle runGlobalLater(Runnable runnable, long delayTicks) {
        if (folia) {
            return FoliaBridge.globalLater(plugin, runnable, delayTicks);
        }
        BukkitTask task = Bukkit.getScheduler().runTaskLater(plugin, runnable, Math.max(0L, delayTicks));
        return task::cancel;
    }

    public TaskHandle runEntityLater(Entity entity, Runnable runnable, long delayTicks) {
        if (folia) {
            return FoliaBridge.entityLater(plugin, entity, runnable, delayTicks);
        }
        BukkitTask task = Bukkit.getScheduler().runTaskLater(plugin, runnable, Math.max(0L, delayTicks));
        return task::cancel;
    }

    public TaskHandle runEntityTimer(Entity entity, Runnable runnable, long delayTicks, long periodTicks) {
        if (folia) {
            return FoliaBridge.entityTimer(plugin, entity, runnable, delayTicks, periodTicks);
        }
        BukkitTask task = Bukkit.getScheduler().runTaskTimer(plugin, runnable,
                Math.max(0L, delayTicks), Math.max(1L, periodTicks));
        return task::cancel;
    }

    public void runAsync(Runnable runnable) {
        if (folia) {
            FoliaBridge.async(plugin, runnable);
            return;
        }
        Bukkit.getScheduler().runTaskAsynchronously(plugin, runnable);
    }

    /** Returns true if the current thread may touch the blocks at this location. */
    public boolean ownsLocation(Location location) {
        return !folia || FoliaBridge.ownsLocation(location);
    }
}
