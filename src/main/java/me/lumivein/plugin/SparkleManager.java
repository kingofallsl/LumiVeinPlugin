package me.lumivein.plugin;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Spawns ambient particles near ores that sit next to dark cave air.
 * Works for vanilla ores and modded ores (any block whose name ends with _ORE).
 */
public final class SparkleManager {

    private static final BlockFace[] FACES = {
            BlockFace.UP, BlockFace.DOWN, BlockFace.NORTH,
            BlockFace.SOUTH, BlockFace.EAST, BlockFace.WEST
    };

    private final LumiVeinPlugin plugin;
    private final Map<UUID, SchedulerAdapter.TaskHandle> tasks = new ConcurrentHashMap<>();
    private final Map<Material, Boolean> oreCache = new ConcurrentHashMap<>();

    public SparkleManager(LumiVeinPlugin plugin) {
        this.plugin = plugin;
    }

    public void start(Player player) {
        stop(player.getUniqueId());
        long interval = Math.max(5L, plugin.getConfig().getLong("cave-sparkles.interval-ticks", 20L));
        SchedulerAdapter.TaskHandle handle = plugin.getScheduler()
                .runEntityTimer(player, () -> tick(player), 40L, interval);
        tasks.put(player.getUniqueId(), handle);
    }

    public void stop(UUID id) {
        SchedulerAdapter.TaskHandle handle = tasks.remove(id);
        if (handle != null) {
            handle.cancel();
        }
    }

    public void stopAll() {
        for (SchedulerAdapter.TaskHandle handle : tasks.values()) {
            handle.cancel();
        }
        tasks.clear();
    }

    public void clearCache() {
        oreCache.clear();
    }

    public boolean isEnabled() {
        return plugin.getConfig().getBoolean("cave-sparkles.enabled", true);
    }

    public void setEnabled(boolean enabled) {
        plugin.getConfig().set("cave-sparkles.enabled", enabled);
        plugin.saveConfig();
    }

    private Particle resolveParticle() {
        String name = plugin.getConfig().getString("cave-sparkles.particle", "END_ROD");
        try {
            return Particle.valueOf(name.toUpperCase());
        } catch (IllegalArgumentException ex) {
            return Particle.END_ROD;
        }
    }

    private void tick(Player player) {
        if (!player.isOnline()) {
            stop(player.getUniqueId());
            return;
        }
        FileConfiguration cfg = plugin.getConfig();
        if (!cfg.getBoolean("cave-sparkles.enabled", true)) {
            return;
        }
        World world = player.getWorld();
        if (cfg.getStringList("cave-sparkles.disabled-worlds").contains(world.getName())) {
            return;
        }

        int radius = Math.max(2, Math.min(24, cfg.getInt("cave-sparkles.radius", 10)));
        int samples = Math.max(10, Math.min(2000, cfg.getInt("cave-sparkles.samples-per-cycle", 300)));
        int maxBursts = Math.max(1, cfg.getInt("cave-sparkles.max-bursts-per-cycle", 6));
        int maxLight = cfg.getInt("cave-sparkles.max-light-level", 7);
        int count = Math.max(1, cfg.getInt("cave-sparkles.particles-per-burst", 3));
        Particle particle = resolveParticle();

        Location base = player.getLocation();
        if (!plugin.getScheduler().ownsLocation(base)) {
            return;
        }
        int bx = base.getBlockX();
        int by = base.getBlockY();
        int bz = base.getBlockZ();
        int minY = world.getMinHeight();
        int maxY = world.getMaxHeight() - 1;
        ThreadLocalRandom random = ThreadLocalRandom.current();
        int bursts = 0;

        for (int i = 0; i < samples && bursts < maxBursts; i++) {
            int x = bx + random.nextInt(-radius, radius + 1);
            int y = by + random.nextInt(-radius, radius + 1);
            int z = bz + random.nextInt(-radius, radius + 1);
            if (y < minY || y > maxY) {
                continue;
            }
            if (!world.isChunkLoaded(x >> 4, z >> 4)) {
                continue;
            }
            Location probe = new Location(world, x, y, z);
            if (!plugin.getScheduler().ownsLocation(probe)) {
                continue;
            }
            Block block = world.getBlockAt(x, y, z);
            if (!isOre(block.getType())) {
                continue;
            }
            Block exposed = findDarkAirFace(block, maxLight);
            if (exposed == null) {
                continue;
            }
            Location spot = exposed.getLocation().add(0.5, 0.5, 0.5);
            player.spawnParticle(particle, spot, count, 0.25, 0.25, 0.25, 0.0);
            bursts++;
        }
    }

    private Block findDarkAirFace(Block ore, int maxLight) {
        for (BlockFace face : FACES) {
            Block neighbor = ore.getRelative(face);
            if (neighbor.getType().isAir() && neighbor.getLightLevel() <= maxLight) {
                return neighbor;
            }
        }
        return null;
    }

    public boolean isOre(Material material) {
        Boolean cached = oreCache.get(material);
        if (cached != null) {
            return cached;
        }
        boolean result = computeOre(material);
        oreCache.put(material, result);
        return result;
    }

    private boolean computeOre(Material material) {
        if (!material.isBlock()) {
            return false;
        }
        String name = material.name();
        if (name.endsWith("_ORE") || name.equals("ANCIENT_DEBRIS")) {
            return true;
        }
        List<String> extra = plugin.getConfig().getStringList("cave-sparkles.extra-ore-name-contains");
        for (String fragment : extra) {
            if (fragment != null && !fragment.isBlank() && name.contains(fragment.toUpperCase())) {
                return true;
            }
        }
        return false;
    }
}
