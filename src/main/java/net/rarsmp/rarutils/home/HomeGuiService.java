package net.rarsmp.rarutils.home;

import net.kyori.adventure.text.Component;
import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class HomeGuiService {

    private final RarUtils plugin;

    public HomeGuiService(RarUtils plugin) {
        this.plugin = plugin;
    }

    public void openMain(Player player) {
        openMain(player, null, null);
    }

    public void openAdminMain(Player admin, UUID targetUuid, String targetName) {
        openMain(admin, targetUuid, targetName);
    }

    private void openMain(Player viewer, UUID targetUuid, String targetName) {
        boolean adminView = targetUuid != null;
        UUID ownerUuid = adminView ? targetUuid : viewer.getUniqueId();
        String ownerDisplay = adminView ? targetName : viewer.getName();

        FileConfiguration config = plugin.getHomesConfig();
        String titleRaw = adminView
                ? config.getString("gui.admin-title", "&8Homes — {player}")
                : config.getString("gui.title", "&8Your Homes");
        titleRaw = titleRaw.replace("{player}", ownerDisplay);

        int size = config.getInt("gui.size", 45);
        HomeHolder holder = adminView
                ? new HomeHolder(HomeHolder.GuiType.MAIN, null, targetUuid, targetName)
                : new HomeHolder(HomeHolder.GuiType.MAIN);
        Inventory inventory = Bukkit.createInventory(holder, size, TextUtil.parseGuiTitle(titleRaw));
        holder.bind(inventory);

        if (config.getBoolean("gui.filler.enabled", false)) {
            fillInventory(inventory, config);
        }

        List<Integer> slots = config.getIntegerList("gui.slots");
        int maxLimit = config.getInt("settings.max-limit", 5);
        int ownerLimit = plugin.getHomeService().getPlayerLimit(ownerUuid);
        List<String> playerHomes = plugin.getHomeService().getHomeNames(ownerUuid);

        for (int i = 0; i < maxLimit && i < slots.size(); i++) {
            int slot = slots.get(i);
            int dyeSlot = slot + 9;
            boolean locked = i >= ownerLimit;
            boolean set = i < playerHomes.size();

            ItemStack bed;
            ItemStack dye;
            if (locked) {
                bed = itemFromConfig("gui.items.locked.bed", "gui.items.locked.name", "gui.items.locked.lore", null);
                dye = itemFromConfig("gui.items.locked.dye", "gui.items.locked.name", "gui.items.locked.lore", null);
            } else if (set) {
                String homeName = playerHomes.get(i);
                Home home = plugin.getHomeService().getHome(ownerUuid, homeName).orElse(null);
                Map<String, String> placeholders = home != null
                        ? Map.of(
                        "{name}", homeName,
                        "{world}", home.getWorldName(),
                        "{x}", String.valueOf((int) home.getX()),
                        "{y}", String.valueOf((int) home.getY()),
                        "{z}", String.valueOf((int) home.getZ()),
                        "{player}", ownerDisplay)
                        : Map.of("{name}", homeName, "{world}", "?", "{x}", "?", "{y}", "?", "{z}", "?", "{player}", ownerDisplay);
                if (adminView) {
                    bed = itemFromConfig("gui.items.admin-claimed.bed", "gui.items.admin-claimed.name", "gui.items.admin-claimed.lore", placeholders);
                    dye = itemFromConfig("gui.items.admin-claimed.dye", "gui.items.admin-claimed.name", "gui.items.admin-claimed.lore", placeholders);
                } else {
                    bed = itemFromConfig("gui.items.claimed.bed", "gui.items.claimed.name", "gui.items.claimed.lore", placeholders);
                    dye = itemFromConfig("gui.items.claimed.dye", "gui.items.claimed.name", "gui.items.claimed.lore", placeholders);
                }
            } else {
                String bedPath = adminView ? "gui.items.admin-unclaimed" : "gui.items.unclaimed";
                bed = itemFromConfig(bedPath + ".bed", bedPath + ".name", bedPath + ".lore",
                        Map.of("{player}", ownerDisplay));
                dye = itemFromConfig(bedPath + ".dye", bedPath + ".name", bedPath + ".lore",
                        Map.of("{player}", ownerDisplay));
            }
            inventory.setItem(slot, bed);
            if (dyeSlot < inventory.getSize()) {
                inventory.setItem(dyeSlot, dye);
            }
        }

        putInformation(inventory, config, adminView, ownerDisplay);
        viewer.openInventory(inventory);
    }

    public int informationSlot() {
        ConfigurationSection section = plugin.getHomesConfig().getConfigurationSection("gui.controls.information");
        return section != null ? section.getInt("slot", 40) : 40;
    }

    private void putInformation(Inventory inventory, FileConfiguration config, boolean adminView, String ownerDisplay) {
        String basePath = adminView ? "gui.controls.admin-information" : "gui.controls.information";
        ConfigurationSection section = config.getConfigurationSection(basePath);
        if (section == null && adminView) {
            section = config.getConfigurationSection("gui.controls.information");
        }
        if (section == null) {
            return;
        }
        int slot = section.getInt("slot", 40);
        if (slot < 0 || slot >= inventory.getSize()) {
            return;
        }
        Map<String, String> placeholders = Map.of("{player}", ownerDisplay);
        inventory.setItem(slot, itemFromSection(section, placeholders));
    }

    public void openConfirmation(Player player, HomeHolder.GuiType type, String homeName) {
        openConfirmation(player, type, homeName, null, null);
    }

    public void openConfirmation(Player player, HomeHolder.GuiType type, String homeName, UUID targetUuid, String targetName) {
        FileConfiguration config = plugin.getHomesConfig();
        String titleRaw = targetUuid != null
                ? config.getString("confirmation.admin-title", "&8Delete {player}'s Home")
                : config.getString("confirmation.title", "&8Confirm Action");
        if (targetName != null) {
            titleRaw = titleRaw.replace("{player}", targetName);
        }

        HomeHolder holder = targetUuid != null
                ? new HomeHolder(type, homeName, targetUuid, targetName)
                : new HomeHolder(type, homeName);
        Inventory inventory = Bukkit.createInventory(holder, 27, TextUtil.parseGuiTitle(titleRaw));
        holder.bind(inventory);

        Map<String, String> placeholders = targetName != null
                ? Map.of("{name}", homeName, "{player}", targetName)
                : Map.of("{name}", homeName);
        inventory.setItem(config.getInt("confirmation.confirm.slot", 11),
                itemFromSection(config.getConfigurationSection("confirmation.confirm"), placeholders));
        inventory.setItem(config.getInt("confirmation.cancel.slot", 15),
                itemFromSection(config.getConfigurationSection("confirmation.cancel"), placeholders));
        inventory.setItem(config.getInt("confirmation.display-item.slot", 13),
                itemFromSection(config.getConfigurationSection("confirmation.display-item"), placeholders));

        player.openInventory(inventory);
    }

    public int slotIndex(int slot) {
        List<Integer> slots = plugin.getHomesConfig().getIntegerList("gui.slots");
        for (int i = 0; i < slots.size(); i++) {
            int bedSlot = slots.get(i);
            if (bedSlot == slot || bedSlot + 9 == slot) {
                return i;
            }
        }
        return -1;
    }

    public int confirmSlot() {
        return plugin.getHomesConfig().getInt("confirmation.confirm.slot", 11);
    }

    public int cancelSlot() {
        return plugin.getHomesConfig().getInt("confirmation.cancel.slot", 15);
    }

    private ItemStack itemFromSection(ConfigurationSection section, Map<String, String> placeholders) {
        if (section == null) {
            return new ItemStack(Material.STONE);
        }
        Material material = Material.matchMaterial(section.getString("material", "STONE"));
        if (material == null) {
            material = Material.STONE;
        }
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        String nameTemplate = section.getString("name", "{name}");
        String homeName = placeholders != null ? placeholders.get("{name}") : null;
        String accent = plugin.getHomesConfig().getString("accent", "&#FF8C42");
        meta.displayName(HomeNameUtil.displayName(nameTemplate, homeName, accent));
        List<Component> lore = new ArrayList<>();
        for (String line : section.getStringList("lore")) {
            lore.add(TextUtil.parseGuiLore(apply(line, placeholders)));
        }
        if (!lore.isEmpty()) {
            meta.lore(lore);
        }
        item.setItemMeta(meta);
        return item;
    }

    private ItemStack itemFromConfig(String materialPath, String namePath, String lorePath, Map<String, String> placeholders) {
        FileConfiguration config = plugin.getHomesConfig();
        Material material = Material.matchMaterial(config.getString(materialPath, "STONE"));
        if (material == null) {
            material = Material.STONE;
        }
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        String nameTemplate = config.getString(namePath, "{name}");
        String accent = config.getString("accent", "&#FF8C42");
        meta.displayName(HomeNameUtil.displayName(nameTemplate, placeholders != null ? placeholders.get("{name}") : null, accent));
        if (lorePath != null) {
            List<Component> lore = new ArrayList<>();
            for (String line : config.getStringList(lorePath)) {
                lore.add(TextUtil.parseGuiLore(apply(line, placeholders)));
            }
            meta.lore(lore);
        }
        item.setItemMeta(meta);
        return item;
    }

    private static String apply(String text, Map<String, String> placeholders) {
        if (text == null) {
            return "";
        }
        if (placeholders == null) {
            return text;
        }
        String result = text;
        for (Map.Entry<String, String> entry : placeholders.entrySet()) {
            result = result.replace(entry.getKey(), entry.getValue());
        }
        return result;
    }

    private void fillInventory(Inventory inventory, FileConfiguration config) {
        ConfigurationSection filler = config.getConfigurationSection("gui.filler");
        Material material = Material.matchMaterial(filler != null ? filler.getString("material", "GRAY_STAINED_GLASS_PANE") : "GRAY_STAINED_GLASS_PANE");
        if (material == null) {
            material = Material.GRAY_STAINED_GLASS_PANE;
        }
        ItemStack fillerItem = new ItemStack(material);
        ItemMeta meta = fillerItem.getItemMeta();
        meta.displayName(Component.empty());
        fillerItem.setItemMeta(meta);
        for (int i = 0; i < inventory.getSize(); i++) {
            if (inventory.getItem(i) == null) {
                inventory.setItem(i, fillerItem);
            }
        }
    }
}
