package me.lumivein.plugin;

import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.plugin.Plugin;

/**
 * Direct calls to the Folia scheduler API.
 * This class is only loaded when Folia is detected, so it never breaks Spigot or Paper.
 */
final class FoliaBridge {

    private static final SchedulerAdapter.TaskHandle NOOP = () -> {
    };

    private FoliaBridge() {
    }

    static SchedulerAdapter.TaskHandle globalLater(Plugin plugin, Runnable runnable, long delay) {
        ScheduledTask task = Bukkit.getGlobalRegionScheduler()
                .runDelayed(plugin, t -> runnable.run(), Math.max(1L, delay));
        return task::cancel;
    }

    static SchedulerAdapter.TaskHandle entityLater(Plugin plugin, Entity entity, Runnable runnable, long delay) {
        ScheduledTask task = entity.getScheduler()
                .runDelayed(plugin, t -> runnable.run(), null, Math.max(1L, delay));
        return task == null ? NOOP : task::cancel;
    }

    static SchedulerAdapter.TaskHandle entityTimer(Plugin plugin, Entity entity, Runnable runnable,
                                                   long delay, long period) {
        ScheduledTask task = entity.getScheduler()
                .runAtFixedRate(plugin, t -> runnable.run(), null, Math.max(1L, delay), Math.max(1L, period));
        return task == null ? NOOP : task::cancel;
    }

    static void async(Plugin plugin, Runnable runnable) {
        Bukkit.getAsyncScheduler().runNow(plugin, t -> runnable.run());
    }

    static boolean ownsLocation(Location location) {
        return Bukkit.isOwnedByCurrentRegion(location);
    }
}
