package me.lumivein.plugin;

import net.md_5.bungee.api.ChatColor;
import net.md_5.bungee.api.ChatMessageType;
import net.md_5.bungee.api.chat.TextComponent;
import org.bukkit.entity.Player;

/**
 * Small helper for colored messages.
 */
public final class Msg {

    private Msg() {
    }

    public static String color(String text) {
        if (text == null) {
            return "";
        }
        return ChatColor.translateAlternateColorCodes('&', text);
    }

    public static String prefixed(LumiVeinPlugin plugin, String key) {
        String prefix = plugin.getConfig().getString("messages.prefix", "&b&l[LumiVein] ");
        String body = plugin.getConfig().getString("messages." + key, "");
        return color(prefix + body);
    }

    public static void send(LumiVeinPlugin plugin, Player player, String key) {
        player.sendMessage(prefixed(plugin, key));
    }

    public static void actionBar(Player player, String text) {
        player.spigot().sendMessage(ChatMessageType.ACTION_BAR, TextComponent.fromLegacyText(color(text)));
    }
}
