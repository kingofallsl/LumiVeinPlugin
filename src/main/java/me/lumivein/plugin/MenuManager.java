package me.lumivein.plugin;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;

/**
 * The 27-slot /lumivein chest menu.
 */
public final class MenuManager implements Listener {

    private static final int SLOT_PACK = 10;
    private static final int SLOT_SPARKLES = 12;
    private static final int SLOT_INFO = 14;
    private static final int SLOT_RELOAD = 16;

    private final LumiVeinPlugin plugin;

    public MenuManager(LumiVeinPlugin plugin) {
        this.plugin = plugin;
    }

    /** Marker holder used to recognise our inventory. */
    private static final class MenuHolder implements InventoryHolder {
        private Inventory inventory;

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }

    public void open(Player player) {
        MenuHolder holder = new MenuHolder();
        String title = Msg.color(plugin.getConfig().getString("gui.title", "&b&lLumiVein &8| &7Settings"));
        Inventory inventory = Bukkit.createInventory(holder, 27, title);
        holder.inventory = inventory;
        populate(inventory, player);
        player.openInventory(inventory);
    }

    private void populate(Inventory inventory, Player player) {
        ItemStack filler = item(Material.BLACK_STAINED_GLASS_PANE, " ", new ArrayList<>(), false);
        for (int i = 0; i < inventory.getSize(); i++) {
            inventory.setItem(i, filler);
        }
        boolean admin = player.hasPermission("lumivein.admin");

        boolean packOn = plugin.getPackManager().isEnabledFor(player.getUniqueId());
        List<String> packLore = new ArrayList<>();
        packLore.add("&7Status: " + (packOn ? "&aEnabled" : "&cDisabled"));
        packLore.add("");
        packLore.add("&eClick to " + (packOn ? "disable" : "enable") + " the 3D pack");
        inventory.setItem(SLOT_PACK, item(packOn ? Material.DIAMOND : Material.COAL,
                "&b&lToggle 3D Pack &7(Player)", packLore, packOn));

        boolean sparkles = plugin.getSparkleManager().isEnabled();
        List<String> sparkleLore = new ArrayList<>();
        sparkleLore.add("&7Status: " + (sparkles ? "&aEnabled" : "&cDisabled"));
        sparkleLore.add("&7Glowing particles around nearby");
        sparkleLore.add("&7ores in dark caves (vanilla + modded).");
        sparkleLore.add("");
        sparkleLore.add(admin ? "&eClick to toggle" : "&cAdmin only");
        inventory.setItem(SLOT_SPARKLES, item(sparkles ? Material.GLOWSTONE_DUST : Material.GUNPOWDER,
                "&e&lToggle Cave Sparkles &7(Admin)", sparkleLore, sparkles));

        List<String> infoLore = new ArrayList<>();
        infoLore.add("&7Supported loaders:");
        infoLore.add("&f" + String.join("&7, &f", plugin.getConfig().getStringList("info.loaders")));
        List<String> mods = plugin.getConfig().getStringList("info.mods");
        infoLore.add("");
        infoLore.add("&7Supported mods &8(" + mods.size() + ")&7:");
        StringBuilder line = new StringBuilder();
        int perLine = 0;
        for (String mod : mods) {
            if (perLine > 0) {
                line.append("&7, ");
            }
            line.append("&f").append(mod);
            perLine++;
            if (perLine == 2) {
                infoLore.add(line.toString());
                line.setLength(0);
                perLine = 0;
            }
        }
        if (perLine > 0) {
            infoLore.add(line.toString());
        }
        inventory.setItem(SLOT_INFO, item(Material.BOOK, "&a&lPack Info & Mods List", infoLore, false));

        List<String> reloadLore = new ArrayList<>();
        reloadLore.add("&7Reloads config.yml from disk.");
        reloadLore.add("");
        reloadLore.add(admin ? "&eClick to reload" : "&cAdmin only");
        inventory.setItem(SLOT_RELOAD, item(Material.REPEATER, "&c&lReload Config &7(Admin)", reloadLore, false));
    }

    private ItemStack item(Material material, String name, List<String> lore, boolean glow) {
        ItemStack stack = new ItemStack(material);
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return stack;
        }
        meta.setDisplayName(Msg.color(name));
        List<String> colored = new ArrayList<>();
        for (String entry : lore) {
            colored.add(Msg.color(entry));
        }
        meta.setLore(colored);
        meta.addItemFlags(ItemFlag.values());
        if (glow) {
            meta.addEnchant(Enchantment.UNBREAKING, 1, true);
        }
        stack.setItemMeta(meta);
        return stack;
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof MenuHolder)) {
            return;
        }
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player)) {
            return;
        }
        Player player = (Player) event.getWhoClicked();
        if (event.getClickedInventory() == null
                || !(event.getClickedInventory().getHolder() instanceof MenuHolder)) {
            return;
        }
        Inventory top = event.getView().getTopInventory();
        switch (event.getRawSlot()) {
            case SLOT_PACK:
                plugin.getPackManager().setEnabled(player,
                        !plugin.getPackManager().isEnabledFor(player.getUniqueId()));
                populate(top, player);
                break;
            case SLOT_SPARKLES:
                if (!requireAdmin(player)) {
                    return;
                }
                boolean now = !plugin.getSparkleManager().isEnabled();
                plugin.getSparkleManager().setEnabled(now);
                Msg.send(plugin, player, now ? "sparkles-on" : "sparkles-off");
                populate(top, player);
                break;
            case SLOT_RELOAD:
                if (!requireAdmin(player)) {
                    return;
                }
                plugin.reloadPlugin();
                Msg.send(plugin, player, "reloaded");
                populate(top, player);
                break;
            default:
                break;
        }
    }

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof MenuHolder) {
            event.setCancelled(true);
        }
    }

    private boolean requireAdmin(Player player) {
        if (player.hasPermission("lumivein.admin")) {
            return true;
        }
        Msg.send(plugin, player, "no-permission");
        return false;
    }
}
