package net.rarsmp.rarutils.spawner;

import net.kyori.adventure.text.Component;
import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public final class SpawnerGuiService {

    private final RarUtils plugin;

    public SpawnerGuiService(RarUtils plugin) {
        this.plugin = plugin;
    }

    public void openMain(Player player, SpawnerData spawner) {
        FileConfiguration config = plugin.getSpawnersConfig();
        SpawnerService service = plugin.getSpawnerService();
        String typeName = service.prettyEntityName(spawner.getEntityType());
        String title = config.getString("gui.main.title", "&8{type} Spawner &7x{count}")
                .replace("{type}", typeName)
                .replace("{count}", String.valueOf(spawner.getCount()));

        SpawnerHolder holder = new SpawnerHolder(SpawnerHolder.GuiType.MAIN, spawner.getLocationKey());
        Inventory inventory = Bukkit.createInventory(holder, config.getInt("gui.main.size", 27), TextUtil.parseGuiTitle(title));
        holder.bind(inventory);
        fillGui(inventory, config);

        int stacks = service.countStorageStacks(spawner);
        int items = service.countStorageItems(spawner);
        Map<String, String> placeholders = Map.of(
                "{type}", typeName,
                "{count}", String.valueOf(spawner.getCount()),
                "{stacks}", String.valueOf(stacks),
                "{items}", String.valueOf(items),
                "{percent}", String.valueOf(service.fillPercent(spawner)),
                "{xp}", String.valueOf(spawner.getStoredXp()),
                "{amount}", plugin.getEconomyService() != null
                        ? plugin.getEconomyService().format(service.calculateSellValue(spawner))
                        : "0"
        );

        inventory.setItem(config.getInt("gui.main.slots.storage", 11),
                itemFromPath(config, "gui.main.items.storage", placeholders));
        inventory.setItem(config.getInt("gui.main.slots.viewer", 13),
                viewerItem(spawner.getEntityType(), config, placeholders));
        inventory.setItem(config.getInt("gui.main.slots.xp", 15),
                itemFromPath(config, "gui.main.items.xp", placeholders));

        player.openInventory(inventory);
    }

    public void openStorage(Player player, SpawnerData spawner, int page) {
        FileConfiguration config = plugin.getSpawnersConfig();
        SpawnerService service = plugin.getSpawnerService();
        int perPage = service.storageSlotsPerPage();
        List<ItemStack> storage = spawner.getStorage();
        int pages = Math.max(1, (int) Math.ceil(storage.size() / (double) perPage));
        int safePage = Math.max(0, Math.min(page, pages - 1));

        String typeName = service.prettyEntityName(spawner.getEntityType());
        String title = config.getString("gui.storage.title", "&8{type} Storage &7({page}/{pages})")
                .replace("{type}", typeName)
                .replace("{page}", String.valueOf(safePage + 1))
                .replace("{pages}", String.valueOf(pages));

        SpawnerHolder holder = new SpawnerHolder(SpawnerHolder.GuiType.STORAGE, spawner.getLocationKey(), safePage, perPage);
        Inventory inventory = Bukkit.createInventory(holder, config.getInt("gui.storage.size", 54), TextUtil.parseGuiTitle(title));
        holder.bind(inventory);

        int from = safePage * perPage;
        int to = Math.min(storage.size(), from + perPage);
        for (int i = from; i < to; i++) {
            inventory.setItem(i - from, storage.get(i).clone());
        }

        Map<String, String> placeholders = Map.of(
                "{type}", typeName,
                "{page}", String.valueOf(safePage + 1),
                "{pages}", String.valueOf(pages),
                "{items}", String.valueOf(service.countStorageItems(spawner)),
                "{xp}", String.valueOf(spawner.getStoredXp()),
                "{amount}", plugin.getEconomyService() != null
                        ? plugin.getEconomyService().format(service.calculateSellValue(spawner))
                        : "0"
        );

        inventory.setItem(config.getInt("gui.storage.close-slot", 45),
                itemFromPath(config, "gui.storage.items.close", placeholders));
        inventory.setItem(config.getInt("gui.storage.prev-slot", 48),
                itemFromPath(config, "gui.storage.items.prev", placeholders));
        if (isEconomyActive()) {
            inventory.setItem(config.getInt("gui.storage.sell-slot", 49),
                    itemFromPath(config, "gui.storage.items.sell", placeholders));
        } else {
            inventory.setItem(config.getInt("gui.storage.sell-slot", 49), fillerPane(config));
        }
        inventory.setItem(config.getInt("gui.storage.next-slot", 50),
                itemFromPath(config, "gui.storage.items.next", placeholders));
        inventory.setItem(config.getInt("gui.storage.drop-all-slot", 53),
                itemFromPath(config, "gui.storage.items.drop-all", placeholders));

        fillBottomRow(inventory, config);

        player.openInventory(inventory);
    }

    public void openSellConfirmation(Player player, SpawnerData spawner, int returnPage) {
        FileConfiguration config = plugin.getSpawnersConfig();
        SpawnerService service = plugin.getSpawnerService();
        String title = config.getString("confirmation.title", "&8Confirm Sell");

        SpawnerHolder holder = new SpawnerHolder(SpawnerHolder.GuiType.CONFIRM_SELL, spawner.getLocationKey(), returnPage);
        Inventory inventory = Bukkit.createInventory(holder, 27, TextUtil.parseGuiTitle(title));
        holder.bind(inventory);

        Map<String, String> placeholders = Map.of(
                "{items}", String.valueOf(service.countStorageItems(spawner)),
                "{amount}", plugin.getEconomyService() != null
                        ? plugin.getEconomyService().format(service.calculateSellValue(spawner))
                        : "0"
        );

        inventory.setItem(config.getInt("confirmation.confirm-slot", 11),
                itemFromPath(config, "confirmation.confirm", placeholders));
        inventory.setItem(config.getInt("confirmation.cancel-slot", 15),
                itemFromPath(config, "confirmation.cancel", placeholders));
        inventory.setItem(config.getInt("confirmation.display-slot", 13),
                itemFromPath(config, "confirmation.display", placeholders));

        player.openInventory(inventory);
    }

    public SpawnerData resolve(String locationKey) {
        Location location = SpawnerLocationUtil.parse(locationKey, null);
        if (location == null) {
            return null;
        }
        return plugin.getSpawnerService().get(location);
    }

    public int confirmSlot() {
        return plugin.getSpawnersConfig().getInt("confirmation.confirm-slot", 11);
    }

    public int cancelSlot() {
        return plugin.getSpawnersConfig().getInt("confirmation.cancel-slot", 15);
    }

    public int storageCloseSlot() {
        return plugin.getSpawnersConfig().getInt("gui.storage.close-slot", 45);
    }

    public int storagePrevSlot() {
        return plugin.getSpawnersConfig().getInt("gui.storage.prev-slot", 48);
    }

    public int storageSellSlot() {
        return plugin.getSpawnersConfig().getInt("gui.storage.sell-slot", 49);
    }

    public int storageNextSlot() {
        return plugin.getSpawnersConfig().getInt("gui.storage.next-slot", 50);
    }

    public int storageDropAllSlot() {
        return plugin.getSpawnersConfig().getInt("gui.storage.drop-all-slot", 53);
    }

    public int mainStorageSlot() {
        return plugin.getSpawnersConfig().getInt("gui.main.slots.storage", 11);
    }

    public int mainXpSlot() {
        return plugin.getSpawnersConfig().getInt("gui.main.slots.xp", 15);
    }

    private boolean isEconomyActive() {
        return plugin.getFeatureManager().isEnabled("economy") && plugin.getEconomyService() != null;
    }

    private ItemStack fillerPane(FileConfiguration config) {
        Material material = Material.matchMaterial(config.getString("gui.filler.material", "GRAY_STAINED_GLASS_PANE"));
        if (material == null) {
            material = Material.GRAY_STAINED_GLASS_PANE;
        }
        ItemStack filler = new ItemStack(material);
        ItemMeta meta = filler.getItemMeta();
        if (meta != null) {
            meta.displayName(Component.empty());
            filler.setItemMeta(meta);
        }
        return filler;
    }

    private ItemStack viewerItem(EntityType type, FileConfiguration config, Map<String, String> placeholders) {
        ConfigurationSection headSection = config.getConfigurationSection("entity-heads." + type.name());
        Material material = Material.PLAYER_HEAD;
        String texture = null;

        if (headSection != null) {
            material = Material.matchMaterial(headSection.getString("material", "PLAYER_HEAD"));
            texture = headSection.getString("texture");
        } else {
            Material configured = Material.matchMaterial(config.getString("entity-heads." + type.name(), "PLAYER_HEAD"));
            if (configured != null) {
                material = configured;
            }
        }
        if (material == null) {
            material = Material.PLAYER_HEAD;
        }

        ConfigurationSection section = config.getConfigurationSection("gui.main.items.viewer");
        ItemStack item = itemFromSection(section, placeholders);
        item.setAmount(1);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            item.setType(material);
            if (material == Material.PLAYER_HEAD && meta instanceof org.bukkit.inventory.meta.SkullMeta skullMeta
                    && texture != null && !texture.isBlank()) {
                net.rarsmp.rarutils.util.SkullTextures.apply(skullMeta, texture);
                item.setItemMeta(skullMeta);
            } else {
                item.setItemMeta(meta);
            }
        }
        return item;
    }

    private ItemStack itemFromPath(FileConfiguration config, String path, Map<String, String> placeholders) {
        ConfigurationSection section = config.getConfigurationSection(path);
        return itemFromSection(section, placeholders);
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
        meta.displayName(TextUtil.parseGuiItemName(apply(section.getString("name", ""), placeholders)));
        List<Component> lore = new ArrayList<>();
        for (String line : section.getStringList("lore")) {
            lore.add(TextUtil.parseGuiLore(apply(line, placeholders)));
        }
        meta.lore(lore);
        item.setItemMeta(meta);
        return item;
    }

    private static String apply(String text, Map<String, String> placeholders) {
        if (text == null) {
            return "";
        }
        String result = text;
        for (Map.Entry<String, String> entry : placeholders.entrySet()) {
            result = result.replace(entry.getKey(), entry.getValue());
        }
        return result;
    }

    private void fillBottomRow(Inventory inventory, FileConfiguration config) {
        if (!config.getBoolean("gui.filler.enabled", true)) {
            return;
        }
        Material material = Material.matchMaterial(config.getString("gui.filler.material", "GRAY_STAINED_GLASS_PANE"));
        if (material == null) {
            material = Material.GRAY_STAINED_GLASS_PANE;
        }
        ItemStack filler = new ItemStack(material);
        ItemMeta meta = filler.getItemMeta();
        meta.displayName(Component.empty());
        filler.setItemMeta(meta);
        int bottomRowStart = Math.max(0, inventory.getSize() - 9);
        for (int i = bottomRowStart; i < inventory.getSize(); i++) {
            if (inventory.getItem(i) == null) {
                inventory.setItem(i, filler);
            }
        }
    }

    private void fillGui(Inventory inventory, FileConfiguration config) {
        if (!config.getBoolean("gui.filler.enabled", true)) {
            return;
        }
        Material material = Material.matchMaterial(config.getString("gui.filler.material", "GRAY_STAINED_GLASS_PANE"));
        if (material == null) {
            material = Material.GRAY_STAINED_GLASS_PANE;
        }
        ItemStack filler = new ItemStack(material);
        ItemMeta meta = filler.getItemMeta();
        meta.displayName(Component.empty());
        filler.setItemMeta(meta);
        for (int i = 0; i < inventory.getSize(); i++) {
            if (inventory.getItem(i) == null) {
                inventory.setItem(i, filler);
            }
        }
    }
}
