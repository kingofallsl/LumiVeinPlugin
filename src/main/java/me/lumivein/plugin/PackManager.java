package me.lumivein.plugin;

import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

/**
 * Sends and removes the resource pack and stores each player's choice.
 */
public final class PackManager {

    private final LumiVeinPlugin plugin;
    private final File dataFile;
    private final Set<UUID> disabledPlayers = ConcurrentHashMap.newKeySet();
    private final Set<UUID> loadedPlayers = ConcurrentHashMap.newKeySet();

    public PackManager(LumiVeinPlugin plugin) {
        this.plugin = plugin;
        this.dataFile = new File(plugin.getDataFolder(), "playerdata.yml");
        load();
    }

    private void load() {
        if (!dataFile.exists()) {
            return;
        }
        YamlConfiguration data = YamlConfiguration.loadConfiguration(dataFile);
        for (String raw : data.getStringList("pack-disabled")) {
            try {
                disabledPlayers.add(UUID.fromString(raw));
            } catch (IllegalArgumentException ignored) {
                // Invalid entry, skip it.
            }
        }
    }

    public synchronized void save() {
        YamlConfiguration data = new YamlConfiguration();
        List<String> list = new ArrayList<>();
        for (UUID id : disabledPlayers) {
            list.add(id.toString());
        }
        data.set("pack-disabled", list);
        try {
            plugin.getDataFolder().mkdirs();
            data.save(dataFile);
        } catch (IOException ex) {
            plugin.getLogger().log(Level.WARNING, "Could not save playerdata.yml", ex);
        }
    }

    public boolean isConfigured() {
        String url = plugin.getConfig().getString("resource-pack.url", "");
        return url != null && !url.isBlank() && !url.contains("example.com");
    }

    public void warnIfNotConfigured() {
        if (!isConfigured()) {
            plugin.getLogger().warning("resource-pack.url is not set in config.yml. "
                    + "Players will not receive the pack until you set a direct download link.");
        }
    }

    public boolean isEnabledFor(UUID id) {
        return !disabledPlayers.contains(id);
    }

    public boolean shouldPrompt(Player player) {
        return isConfigured()
                && plugin.getConfig().getBoolean("resource-pack.prompt-on-join", true)
                && isEnabledFor(player.getUniqueId());
    }

    public void markLoaded(UUID id) {
        loadedPlayers.add(id);
    }

    public boolean isLoaded(UUID id) {
        return loadedPlayers.contains(id);
    }

    public void forget(UUID id) {
        loadedPlayers.remove(id);
    }

    /** Stable pack id so the same pack can be replaced or removed later. */
    private UUID packId() {
        String url = plugin.getConfig().getString("resource-pack.url", "");
        return UUID.nameUUIDFromBytes(("lumivein:" + url).getBytes(StandardCharsets.UTF_8));
    }

    private byte[] hash() {
        String sha1 = plugin.getConfig().getString("resource-pack.sha1", "");
        if (sha1 == null) {
            return null;
        }
        sha1 = sha1.trim();
        if (sha1.isEmpty()) {
            return null;
        }
        if (!sha1.matches("[0-9a-fA-F]{40}")) {
            plugin.getLogger().warning("resource-pack.sha1 must be exactly 40 hex characters. Ignoring it.");
            return null;
        }
        byte[] out = new byte[20];
        for (int i = 0; i < 20; i++) {
            out[i] = (byte) Integer.parseInt(sha1.substring(i * 2, i * 2 + 2), 16);
        }
        return out;
    }

    /** Sends the pack to the player. Must be called on the player's thread. */
    public void apply(Player player) {
        if (!isConfigured()) {
            return;
        }
        FileConfiguration cfg = plugin.getConfig();
        String url = cfg.getString("resource-pack.url", "");
        String promptRaw = cfg.getString("resource-pack.prompt", "");
        String prompt = (promptRaw == null || promptRaw.isBlank()) ? null : Msg.color(promptRaw);
        boolean force = cfg.getBoolean("resource-pack.force", false);
        byte[] hash = hash();
        try {
            player.setResourcePack(packId(), url, hash, prompt, force);
        } catch (NoSuchMethodError ex) {
            player.setResourcePack(url, hash, prompt, force);
        }
    }

    /**
     * Tries to remove the pack from the client.
     *
     * @return true if the server API supports removal, false if the player must remove it manually
     */
    public boolean remove(Player player) {
        try {
            player.removeResourcePack(packId());
            return true;
        } catch (NoSuchMethodError ex) {
            return false;
        }
    }

    /** Enables or disables the pack for one player and stores the choice. */
    public void setEnabled(Player player, boolean enabled) {
        UUID id = player.getUniqueId();
        if (enabled) {
            if (!isConfigured()) {
                Msg.send(plugin, player, "pack-not-configured");
                return;
            }
            disabledPlayers.remove(id);
            save();
            Msg.send(plugin, player, "pack-enabled");
            apply(player);
        } else {
            disabledPlayers.add(id);
            loadedPlayers.remove(id);
            save();
            Msg.send(plugin, player, "pack-disabled");
            if (!remove(player)) {
                Msg.send(plugin, player, "pack-disabled-manual");
            }
        }
    }
}
