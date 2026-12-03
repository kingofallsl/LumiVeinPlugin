package me.lumivein.plugin;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerResourcePackStatusEvent;

/**
 * Handles pack prompts, the loaded notification and admin update notices.
 */
public final class JoinListener implements Listener {

    private final LumiVeinPlugin plugin;

    public JoinListener(LumiVeinPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        plugin.getSparkleManager().start(player);

        if (plugin.getPackManager().shouldPrompt(player)) {
            long delay = plugin.getConfig().getLong("resource-pack.join-delay-ticks", 40L);
            plugin.getScheduler().runEntityLater(player, () -> {
                if (player.isOnline()) {
                    plugin.getPackManager().apply(player);
                }
            }, delay);
        }

        if (player.hasPermission("lumivein.admin")
                && plugin.getConfig().getBoolean("update-checker.enabled", true)
                && plugin.getConfig().getBoolean("update-checker.notify-admins-on-join", true)) {
            plugin.getScheduler().runEntityLater(player, () -> {
                if (player.isOnline()) {
                    plugin.getUpdateChecker().notifyAdmin(player);
                }
            }, 60L);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        plugin.getSparkleManager().stop(player.getUniqueId());
        plugin.getPackManager().forget(player.getUniqueId());
    }

    @EventHandler
    public void onPackStatus(PlayerResourcePackStatusEvent event) {
        Player player = event.getPlayer();
        if (!plugin.getPackManager().isConfigured()) {
            return;
        }
        switch (event.getStatus()) {
            case SUCCESSFULLY_LOADED:
                if (plugin.getPackManager().isEnabledFor(player.getUniqueId())) {
                    plugin.getPackManager().markLoaded(player.getUniqueId());
                    sendLoadedNotification(player);
                }
                break;
            case DECLINED:
                if (plugin.getConfig().getBoolean("resource-pack.force", false)) {
                    player.kickPlayer(Msg.color(plugin.getConfig().getString("messages.kick-declined", "")));
                } else {
                    Msg.send(plugin, player, "pack-declined");
                }
                break;
            case FAILED_DOWNLOAD:
                if (plugin.getConfig().getBoolean("resource-pack.force", false)) {
                    player.kickPlayer(Msg.color(plugin.getConfig().getString("messages.kick-declined", "")));
                } else {
                    Msg.send(plugin, player, "pack-failed");
                }
                break;
            default:
                break;
        }
    }

    private void sendLoadedNotification(Player player) {
        if (!plugin.getConfig().getBoolean("join-message.enabled", true)) {
            return;
        }
        String mode = plugin.getConfig().getString("join-message.mode", "BOTH").toUpperCase();
        if (mode.equals("CHAT") || mode.equals("BOTH")) {
            player.sendMessage(Msg.color(plugin.getConfig().getString("join-message.chat", "")));
        }
        if (mode.equals("ACTIONBAR") || mode.equals("BOTH")) {
            Msg.actionBar(player, plugin.getConfig().getString("join-message.actionbar", ""));
        }
    }
}
