package net.rarsmp.rarutils.portal;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.gui.SettingsGuiItems;
import net.rarsmp.rarutils.util.GuiUtil;
import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;

public final class PortalZoneSettingsGuiService {

    private static final String COUNTDOWN_ACTION = "countdown";

    private final RarUtils plugin;

    public PortalZoneSettingsGuiService(RarUtils plugin) {
        this.plugin = plugin;
    }

    public void open(Player viewer, String zoneId) {
        PortalZoneService service = plugin.getPortalZoneService();
        if (service == null) {
            return;
        }
        PortalZone zone = service.zone(zoneId);
        PortalZoneSettings settings = service.settings(zoneId);
        if (zone == null || settings == null) {
            return;
        }

        FileConfiguration config = plugin.getPortalZonesConfig();
        ConfigurationSection gui = config.getConfigurationSection("settings-gui");
        int size = gui != null ? gui.getInt("size", 27) : 27;
        String title = gui != null ? gui.getString("title", "&8Portal Zone Settings") : "&8Portal Zone Settings";

        PortalZoneHolder holder = new PortalZoneHolder(zone.id());
        Inventory inventory = Bukkit.createInventory(holder, size, TextUtil.parseGuiTitle(title));
        holder.bind(inventory);

        GuiUtil.applyOutlineFillers(inventory, filler());
        inventory.setItem(slot(gui, "info-slot", 4), infoItem(zone, settings, gui));
        inventory.setItem(slot(gui, "countdown-slot", 13), countdownToggle(settings, gui));
        inventory.setItem(slot(gui, "close-slot", 18), closeItem(gui));

        viewer.openInventory(inventory);
    }

    public String actionForSlot(int slot) {
        FileConfiguration config = plugin.getPortalZonesConfig();
        ConfigurationSection gui = config.getConfigurationSection("settings-gui");
        if (slot == slot(gui, "countdown-slot", 13)) {
            return COUNTDOWN_ACTION;
        }
        if (slot == slot(gui, "close-slot", 18)) {
            return "close";
        }
        return null;
    }

    private ItemStack infoItem(PortalZone zone, PortalZoneSettings settings, ConfigurationSection gui) {
        ConfigurationSection info = gui != null ? gui.getConfigurationSection("info") : null;
        Material material = Material.matchMaterial(info != null ? info.getString("material", "NETHER_STAR") : "NETHER_STAR");
        if (material == null) {
            material = Material.NETHER_STAR;
        }
        String command = settings.command().isBlank() ? "none" : settings.command();
        String countdown = settings.countdownEnabled() ? "Enabled" : "Instant";
        List<String> lore = new ArrayList<>();
        if (info != null) {
            for (String line : info.getStringList("lore")) {
                lore.add(line
                        .replace("{command}", command)
                        .replace("{countdown}", countdown));
            }
        }
        return namedItem(material.name(),
                (info != null ? info.getString("name", "&#AA55FF&l{zone}") : "&#AA55FF&l{zone}")
                        .replace("{zone}", zone.id()),
                lore);
    }

    private ItemStack countdownToggle(PortalZoneSettings settings, ConfigurationSection gui) {
        ConfigurationSection countdown = gui != null ? gui.getConfigurationSection("countdown") : null;
        ConfigurationSection state = countdown != null
                ? countdown.getConfigurationSection(settings.countdownEnabled() ? "enabled" : "disabled")
                : null;
        if (state == null) {
            return SettingsGuiItems.buildStatusDye(settings.countdownEnabled());
        }
        List<String> lore = new ArrayList<>(state.getStringList("lore"));
        lore.add("&7");
        lore.add(settings.countdownEnabled()
                ? "&#FFFF00▶ &#FFFF00&l&nCLICK&r &#FFFF00to disable"
                : "&#FFFF00▶ &#FFFF00&l&nCLICK&r &#FFFF00to enable");
        return namedItem(
                state.getString("material", settings.countdownEnabled() ? "LIME_DYE" : "RED_DYE"),
                state.getString("name", settings.countdownEnabled() ? "&#55FF55&lCOUNTDOWN" : "&#FF5555&lCOUNTDOWN"),
                lore);
    }

    private ItemStack closeItem(ConfigurationSection gui) {
        ConfigurationSection close = gui != null ? gui.getConfigurationSection("close") : null;
        return namedItem(
                close != null ? close.getString("material", "GUSTER_BANNER_PATTERN") : "GUSTER_BANNER_PATTERN",
                close != null ? close.getString("name", "&#FF0000&lCLOSE") : "&#FF0000&lCLOSE",
                close != null ? close.getStringList("lore") : List.of());
    }

    private ItemStack filler() {
        ItemStack filler = new ItemStack(Material.GRAY_STAINED_GLASS_PANE);
        ItemMeta meta = filler.getItemMeta();
        if (meta != null) {
            meta.displayName(TextUtil.parseGuiItemName(" "));
            filler.setItemMeta(meta);
        }
        return filler;
    }

    private ItemStack namedItem(String materialName, String name, List<String> lore) {
        Material material = Material.matchMaterial(materialName);
        if (material == null) {
            material = Material.PAPER;
        }
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(TextUtil.parseGuiItemName(name));
            meta.lore(TextUtil.parseGuiLoreList(lore));
            item.setItemMeta(meta);
        }
        return item;
    }

    private static int slot(ConfigurationSection gui, String path, int fallback) {
        return gui != null ? gui.getInt(path, fallback) : fallback;
    }
}
