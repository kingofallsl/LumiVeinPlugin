package me.lumivein.plugin;

import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

/**
 * Handles /lumivein, /lumivein reload and /lumivein update.
 */
public final class LumiVeinCommand implements CommandExecutor, TabCompleter {

    private final LumiVeinPlugin plugin;

    public LumiVeinCommand(LumiVeinPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length >= 1 && args[0].equalsIgnoreCase("reload")) {
            if (!sender.hasPermission("lumivein.admin")) {
                sender.sendMessage(Msg.prefixed(plugin, "no-permission"));
                return true;
            }
            plugin.reloadPlugin();
            sender.sendMessage(Msg.prefixed(plugin, "reloaded"));
            return true;
        }

        if (args.length >= 1 && args[0].equalsIgnoreCase("update")) {
            if (!sender.hasPermission("lumivein.admin")) {
                sender.sendMessage(Msg.prefixed(plugin, "no-permission"));
                return true;
            }
            sender.sendMessage(Msg.prefixed(plugin, "update-checking"));
            plugin.getUpdateChecker().checkAsync().thenRun(() -> {
                UpdateChecker checker = plugin.getUpdateChecker();
                if (sender instanceof Player) {
                    Player player = (Player) sender;
                    plugin.getScheduler().runEntityLater(player, () -> reportUpdate(sender, checker), 1L);
                } else {
                    plugin.getScheduler().runGlobalLater(() -> reportUpdate(sender, checker), 1L);
                }
            });
            return true;
        }

        if (!(sender instanceof Player)) {
            sender.sendMessage(Msg.prefixed(plugin, "player-only"));
            return true;
        }
        Player player = (Player) sender;
        if (!player.hasPermission("lumivein.use")) {
            player.sendMessage(Msg.prefixed(plugin, "no-permission"));
            return true;
        }
        plugin.getMenuManager().open(player);
        return true;
    }

    private void reportUpdate(CommandSender sender, UpdateChecker checker) {
        if (checker.lastCheckFailed()) {
            sender.sendMessage(Msg.prefixed(plugin, "update-failed"));
        } else if (checker.isUpdateAvailable()) {
            if (sender instanceof Player) {
                checker.sendUpdateMessage((Player) sender);
            } else {
                sender.sendMessage("New version available: " + checker.getLatestVersion());
            }
        } else {
            sender.sendMessage(Msg.prefixed(plugin, "update-none"));
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> out = new ArrayList<>();
        if (args.length == 1 && sender.hasPermission("lumivein.admin")) {
            for (String option : new String[]{"reload", "update"}) {
                if (option.startsWith(args[0].toLowerCase())) {
                    out.add(option);
                }
            }
        }
        return out;
    }
}
