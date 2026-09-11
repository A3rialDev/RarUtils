package net.rarsmp.rarutils.bag;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.ConfigLoader;
import net.rarsmp.rarutils.util.GuiUtil;
import net.rarsmp.rarutils.util.SoundUtil;
import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Config-driven staff/admin "bag" suites. Each bag (staffbag/adminbag) is defined in its own
 * yml. Items either run a command as the player or open a sub-GUI that ESC returns from.
 */
public final class BagGuiService {

    private final RarUtils plugin;
    private final Map<String, FileConfiguration> configs = new HashMap<>();
    /** viewer -> bag they should return to when a sub-GUI closes via ESC. */
    private final Map<UUID, String> returnBag = new ConcurrentHashMap<>();
    private final Map<UUID, Boolean> navigating = new ConcurrentHashMap<>();

    public BagGuiService(RarUtils plugin) {
        this.plugin = plugin;
        reload();
    }

    public void reload() {
        configs.put("staffbag", ConfigLoader.load(plugin, "utils/staff/staffbag.yml"));
        configs.put("adminbag", ConfigLoader.load(plugin, "utils/staff/adminbag.yml"));
    }

    public FileConfiguration config(String bagKey) {
        return configs.get(bagKey);
    }

    public boolean isBag(String bagKey) {
        return configs.containsKey(bagKey);
    }

    public void open(Player viewer, String bagKey) {
        FileConfiguration config = configs.get(bagKey);
        if (config == null) {
            return;
        }
        int size = config.getInt("gui.size", 45);
        BagHolder holder = new BagHolder(bagKey);
        Inventory inventory = Bukkit.createInventory(holder, size,
                TextUtil.parseGuiTitle(config.getString("gui.title", "&8Bag")));
        holder.bind(inventory);

        if (config.getBoolean("gui.fillers", true)) {
            GuiUtil.applyOutlineFillers(inventory, filler());
        }

        ConfigurationSection items = config.getConfigurationSection("items");
        if (items != null) {
            for (String key : items.getKeys(false)) {
                ConfigurationSection section = items.getConfigurationSection(key);
                if (section == null) {
                    continue;
                }
                int slot = section.getInt("slot", -1);
                if (slot < 0 || slot >= size) {
                    continue;
                }
                inventory.setItem(slot, buildItem(section, viewer));
            }
        }
        viewer.openInventory(inventory);
    }

    public void handleClick(Player viewer, String bagKey, int slot) {
        FileConfiguration config = configs.get(bagKey);
        if (config == null) {
            return;
        }
        ConfigurationSection items = config.getConfigurationSection("items");
        if (items == null) {
            return;
        }
        ConfigurationSection clicked = null;
        for (String key : items.getKeys(false)) {
            ConfigurationSection section = items.getConfigurationSection(key);
            if (section != null && section.getInt("slot", -1) == slot) {
                clicked = section;
                break;
            }
        }
        if (clicked == null) {
            return;
        }
        String permission = clicked.getString("permission", "");
        if (!permission.isBlank() && !viewer.hasPermission(permission)) {
            SoundUtil.play(viewer, config, "fail");
            viewer.sendMessage(TextUtil.parse(config.getString("prefix", "&8Bag ") + "&#FF5555No permission."));
            return;
        }
        SoundUtil.play(viewer, config, "ui-click");

        String gui = clicked.getString("gui", "");
        String command = clicked.getString("run", "");

        if (!gui.isBlank()) {
            openSubGui(viewer, bagKey, gui);
            return;
        }
        if (!command.isBlank()) {
            boolean keepOpen = clicked.getBoolean("keep-open", false);
            if (!keepOpen) {
                markNavigating(viewer);
                viewer.closeInventory();
            }
            Bukkit.dispatchCommand(viewer, command.replace("{player}", viewer.getName()));
            if (keepOpen) {
                Bukkit.getScheduler().runTaskLater(plugin, () -> {
                    if (viewer.isOnline()) {
                        open(viewer, bagKey);
                    }
                }, 2L);
            }
        }
    }

    /** Opens a known sub-GUI and marks the bag to return to on ESC. */
    private void openSubGui(Player viewer, String bagKey, String gui) {
        markNavigating(viewer);
        returnBag.put(viewer.getUniqueId(), bagKey);
        switch (gui.toLowerCase()) {
            case "staffsettings" -> plugin.getStaffSettingsGuiService().open(viewer);
            case "adminsettings" -> {
                if (plugin.getAdminSettingsGuiService() != null) {
                    plugin.getAdminSettingsGuiService().open(viewer);
                }
            }
            case "devsettings" -> {
                if (plugin.getDevSettingsGuiService() != null) {
                    plugin.getDevSettingsGuiService().open(viewer);
                }
            }
            case "settings" -> {
                if (plugin.getSettingsGuiService() != null) {
                    plugin.getSettingsGuiService().open(viewer);
                }
            }
            default -> returnBag.remove(viewer.getUniqueId());
        }
    }

    public void markNavigating(Player viewer) {
        navigating.put(viewer.getUniqueId(), true);
    }

    public boolean consumeNavigating(Player viewer) {
        return navigating.remove(viewer.getUniqueId()) != null;
    }

    public String consumeReturnBag(Player viewer) {
        return returnBag.remove(viewer.getUniqueId());
    }

    public boolean hasReturn(Player viewer) {
        return returnBag.containsKey(viewer.getUniqueId());
    }

    public void clear(Player viewer) {
        returnBag.remove(viewer.getUniqueId());
        navigating.remove(viewer.getUniqueId());
    }

    private ItemStack filler() {
        ItemStack pane = new ItemStack(Material.BLACK_STAINED_GLASS_PANE);
        ItemMeta meta = pane.getItemMeta();
        if (meta != null) {
            meta.displayName(TextUtil.parseGuiItemName(" "));
            pane.setItemMeta(meta);
        }
        return pane;
    }

    private ItemStack buildItem(ConfigurationSection section, Player viewer) {
        Material material = Material.matchMaterial(section.getString("material", "PAPER"));
        if (material == null) {
            material = Material.PAPER;
        }
        ItemStack stack = new ItemStack(material);
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return stack;
        }
        meta.displayName(TextUtil.parseGuiItemName(section.getString("name", "&fTool")
                .replace("{player}", viewer.getName())));
        List<String> lore = section.getStringList("lore");
        if (!lore.isEmpty()) {
            meta.lore(TextUtil.parseGuiLoreList(lore));
        }
        stack.setItemMeta(meta);
        return stack;
    }
}
