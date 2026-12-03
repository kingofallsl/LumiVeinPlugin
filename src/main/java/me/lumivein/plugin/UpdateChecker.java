package me.lumivein.plugin;

import net.md_5.bungee.api.chat.BaseComponent;
import net.md_5.bungee.api.chat.ClickEvent;
import net.md_5.bungee.api.chat.HoverEvent;
import net.md_5.bungee.api.chat.TextComponent;
import net.md_5.bungee.api.chat.hover.content.Text;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Asynchronous update checker (Modrinth JSON or plain text version file).
 */
public final class UpdateChecker {

    private static final Pattern MODRINTH_VERSION = Pattern.compile("\"version_number\"\\s*:\\s*\"([^\"]+)\"");

    private final LumiVeinPlugin plugin;
    private final HttpClient client = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    private volatile String latestVersion;
    private volatile long lastCheck;
    private volatile boolean failed;

    public UpdateChecker(LumiVeinPlugin plugin) {
        this.plugin = plugin;
    }

    public boolean isUpdateAvailable() {
        String latest = latestVersion;
        return latest != null && isNewer(latest, plugin.getDescription().getVersion());
    }

    public boolean lastCheckFailed() {
        return failed;
    }

    public String getLatestVersion() {
        return latestVersion;
    }

    /** Performs the HTTP request without blocking any server thread. */
    public CompletableFuture<Void> checkAsync() {
        FileConfiguration cfg = plugin.getConfig();
        String url = cfg.getString("update-checker.url", "");
        if (url == null || url.isBlank()) {
            failed = true;
            return CompletableFuture.completedFuture(null);
        }
        HttpRequest request;
        try {
            request = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofSeconds(10))
                    .header("User-Agent", "LumiVeinPlugin/" + plugin.getDescription().getVersion())
                    .GET()
                    .build();
        } catch (IllegalArgumentException ex) {
            failed = true;
            return CompletableFuture.completedFuture(null);
        }
        String type = cfg.getString("update-checker.type", "AUTO").toUpperCase();
        return client.sendAsync(request, HttpResponse.BodyHandlers.ofString())
                .thenAccept(response -> {
                    if (response.statusCode() != 200) {
                        failed = true;
                        return;
                    }
                    String version = parse(response.body(), type);
                    if (version == null || version.isBlank()) {
                        failed = true;
                        return;
                    }
                    latestVersion = version.trim();
                    lastCheck = System.currentTimeMillis();
                    failed = false;
                })
                .exceptionally(ex -> {
                    failed = true;
                    return null;
                });
    }

    private String parse(String body, String type) {
        if (body == null) {
            return null;
        }
        String trimmed = body.trim();
        boolean json = type.equals("MODRINTH_JSON")
                || (type.equals("AUTO") && (trimmed.startsWith("[") || trimmed.startsWith("{")));
        if (json) {
            Matcher matcher = MODRINTH_VERSION.matcher(trimmed);
            return matcher.find() ? matcher.group(1) : null;
        }
        int newline = trimmed.indexOf('\n');
        return newline >= 0 ? trimmed.substring(0, newline).trim() : trimmed;
    }

    /** Logs the result to the console (used on startup). */
    public void logResult() {
        if (failed) {
            plugin.getLogger().info("Update check failed or is not configured. Check update-checker.url in config.yml.");
        } else if (isUpdateAvailable()) {
            plugin.getLogger().info("A new version is available: " + latestVersion
                    + " (current: " + plugin.getDescription().getVersion() + ")");
            plugin.getLogger().info("Download: " + plugin.getConfig().getString("update-checker.download-url", ""));
        } else {
            plugin.getLogger().info("You are running the latest version.");
        }
    }

    /** Sends the clickable update message to an admin, refreshing the cache if it is stale. */
    public void notifyAdmin(Player player) {
        long cacheMillis = Math.max(1L, plugin.getConfig().getLong("update-checker.cache-minutes", 60L)) * 60_000L;
        boolean fresh = latestVersion != null && System.currentTimeMillis() - lastCheck < cacheMillis;
        if (fresh) {
            if (isUpdateAvailable()) {
                sendUpdateMessage(player);
            }
            return;
        }
        checkAsync().thenRun(() -> {
            if (isUpdateAvailable()) {
                plugin.getScheduler().runEntityLater(player, () -> {
                    if (player.isOnline()) {
                        sendUpdateMessage(player);
                    }
                }, 1L);
            }
        });
    }

    public void sendUpdateMessage(Player player) {
        FileConfiguration cfg = plugin.getConfig();
        String downloadUrl = cfg.getString("update-checker.download-url",
                "https://www.curseforge.com/minecraft/texture-packs/lumivein-3d-glowing-ores");

        TextComponent root = new TextComponent();
        for (BaseComponent part : TextComponent.fromLegacyText(Msg.color(cfg.getString(
                "update-checker.message", "&b&l[LumiVein] &eA new update is available! ")))) {
            root.addExtra(part);
        }
        BaseComponent[] linkParts = TextComponent.fromLegacyText(Msg.color(cfg.getString(
                "update-checker.link-text", "&a&n[Click Here to Download]")));
        ClickEvent click = new ClickEvent(ClickEvent.Action.OPEN_URL, downloadUrl);
        HoverEvent hover = new HoverEvent(HoverEvent.Action.SHOW_TEXT,
                new Text(Msg.color(cfg.getString("update-checker.hover-text", "&7Click to open the download page"))));
        for (BaseComponent part : linkParts) {
            part.setClickEvent(click);
            part.setHoverEvent(hover);
            root.addExtra(part);
        }
        player.spigot().sendMessage(root);
    }

    static boolean isNewer(String remote, String local) {
        List<Integer> a = numbers(remote);
        List<Integer> b = numbers(local);
        int size = Math.max(a.size(), b.size());
        for (int i = 0; i < size; i++) {
            int x = i < a.size() ? a.get(i) : 0;
            int y = i < b.size() ? b.get(i) : 0;
            if (x != y) {
                return x > y;
            }
        }
        return false;
    }

    private static List<Integer> numbers(String version) {
        List<Integer> out = new ArrayList<>();
        Matcher matcher = Pattern.compile("\\d+").matcher(version == null ? "" : version);
        while (matcher.find()) {
            try {
                out.add(Integer.parseInt(matcher.group()));
            } catch (NumberFormatException ignored) {
                out.add(0);
            }
        }
        return out;
    }
}
