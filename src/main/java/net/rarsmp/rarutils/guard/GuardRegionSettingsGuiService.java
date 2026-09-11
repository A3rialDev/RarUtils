package net.rarsmp.rarutils.guard;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.GuiUtil;
import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class GuardRegionSettingsGuiService {

    private static final int GUI_SIZE = 54;
    private static final int INFO_SLOT = 4;
    private static final int TYPE_SLOT = 13;
    private static final int CUSTOM_SLOT = 40;
    private static final int SPAWN_CENTER_SLOT = 48;
    private static final int HUNGER_LOSS_SLOT = 33;
    private static final int CLOSE_SLOT = 49;
    private static final int BACK_SLOT = 45;

    private static final int[] FLAG_SLOTS = {19, 20, 21, 22, 23, 24, 25};
    private static final GuardFlag[] FLAG_ORDER = {
            GuardFlag.BREAK, GuardFlag.PLACE, GuardFlag.INTERACT,
            GuardFlag.PVP, GuardFlag.PICKUP, GuardFlag.DROP, GuardFlag.FALL_DAMAGE
    };

    private static final int[] CUSTOM_TYPE_FEATURE_SLOTS = {28, 29, 30, 31, 32};

    private static final String[] CUSTOM_FLAG_KEYS = {
            "mob-spawn", "double-jump", "spawn-effect", "zone-notify", "island-fall-protection"
    };

    private final RarUtils plugin;
    private final Map<Integer, String> mainSlotActions = new HashMap<>();
    private final Map<Integer, String> customSlotActions = new HashMap<>();

    public GuardRegionSettingsGuiService(RarUtils plugin) {
        this.plugin = plugin;
        buildSlotMaps();
    }

    private void buildSlotMaps() {
        mainSlotActions.clear();
        customSlotActions.clear();

        mainSlotActions.put(TYPE_SLOT, "type");
        for (int i = 0; i < FLAG_ORDER.length; i++) {
            mainSlotActions.put(FLAG_SLOTS[i], FLAG_ORDER[i].configKey());
        }
        for (int i = 0; i < CUSTOM_TYPE_FEATURE_SLOTS.length; i++) {
            mainSlotActions.put(CUSTOM_TYPE_FEATURE_SLOTS[i], CUSTOM_FLAG_KEYS[i]);
        }
        mainSlotActions.put(HUNGER_LOSS_SLOT, "hunger-loss");
        mainSlotActions.put(CUSTOM_SLOT, "open-custom");
        mainSlotActions.put(SPAWN_CENTER_SLOT, "spawn-center");
        mainSlotActions.put(CLOSE_SLOT, "close");

        customSlotActions.put(BACK_SLOT, "back");
        for (int i = 0; i < FLAG_ORDER.length; i++) {
            customSlotActions.put(FLAG_SLOTS[i], FLAG_ORDER[i].configKey());
        }
        for (int i = 0; i < CUSTOM_TYPE_FEATURE_SLOTS.length; i++) {
            customSlotActions.put(CUSTOM_TYPE_FEATURE_SLOTS[i], CUSTOM_FLAG_KEYS[i]);
        }
        customSlotActions.put(HUNGER_LOSS_SLOT, "hunger-loss");
        customSlotActions.put(CLOSE_SLOT, "close");
    }

    public void open(Player viewer, String regionId) {
        openMain(viewer, regionId);
    }

    public void openMain(Player viewer, String regionId) {
        GuardService guard = plugin.getGuardService();
        if (guard == null) {
            return;
        }
        GuardRegion region = guard.region(regionId);
        if (region == null) {
            return;
        }

        FileConfiguration config = plugin.getGuardConfig();
        GuardRegionSettings settings = guard.settings(regionId);
        String title = config.getString("region-settings.gui.title", "&8{region} Settings")
                .replace("{region}", region.id());

        GuardRegionSettingsHolder holder = new GuardRegionSettingsHolder(region.id(), GuardRegionSettingsHolder.GuiType.MAIN);
        Inventory inventory = Bukkit.createInventory(holder, GUI_SIZE, TextUtil.parseGuiTitle(title));
        holder.bind(inventory);

        GuiUtil.applyOutlineFillers(inventory, filler(config));

        inventory.setItem(INFO_SLOT, regionInfo(region, settings, guard));
        inventory.setItem(TYPE_SLOT, typeButton(region));
        populateMainFlags(inventory, settings, region);
        inventory.setItem(HUNGER_LOSS_SLOT, featureToggle("hunger-loss", settings.allowHungerLoss()));
        if (region.type() != GuardZoneType.CUSTOM) {
            inventory.setItem(CUSTOM_SLOT, customButton());
        }
        inventory.setItem(SPAWN_CENTER_SLOT, spawnCenterButton(region, guard));
        inventory.setItem(CLOSE_SLOT, namedItem(
                Material.BARRIER,
                config.getString("region-settings.gui.close.name", "&#FF5555&lClose"),
                config.getStringList("region-settings.gui.close.lore")));

        viewer.openInventory(inventory);
    }

    public void openCustom(Player viewer, String regionId) {
        GuardService guard = plugin.getGuardService();
        if (guard == null) {
            return;
        }
        GuardRegion region = guard.region(regionId);
        if (region == null) {
            return;
        }

        FileConfiguration config = plugin.getGuardConfig();
        GuardRegionSettings settings = guard.settings(regionId);
        String title = config.getString("region-settings.gui.custom-title", "&8{region} Custom Flags")
                .replace("{region}", region.id());

        GuardRegionSettingsHolder holder = new GuardRegionSettingsHolder(region.id(), GuardRegionSettingsHolder.GuiType.CUSTOM);
        Inventory inventory = Bukkit.createInventory(holder, GUI_SIZE, TextUtil.parseGuiTitle(title));
        holder.bind(inventory);

        GuiUtil.applyOutlineFillers(inventory, filler(config));

        inventory.setItem(INFO_SLOT, customInfo(region));
        for (int i = 0; i < FLAG_ORDER.length; i++) {
            inventory.setItem(FLAG_SLOTS[i], flagToggle(FLAG_ORDER[i], settings.isAllowed(FLAG_ORDER[i])));
        }
        inventory.setItem(CUSTOM_TYPE_FEATURE_SLOTS[0], featureToggle("mob-spawn", settings.allowMobSpawn()));
        inventory.setItem(CUSTOM_TYPE_FEATURE_SLOTS[1], featureToggle("double-jump", settings.doubleJump()));
        inventory.setItem(CUSTOM_TYPE_FEATURE_SLOTS[2], featureToggle("spawn-effect", settings.spawnEffect()));
        inventory.setItem(CUSTOM_TYPE_FEATURE_SLOTS[3], featureToggle("zone-notify", settings.zoneNotify()));
        inventory.setItem(CUSTOM_TYPE_FEATURE_SLOTS[4], featureToggle("island-fall-protection", settings.islandFallProtection()));
        inventory.setItem(HUNGER_LOSS_SLOT, featureToggle("hunger-loss", settings.allowHungerLoss()));
        inventory.setItem(BACK_SLOT, namedItem(
                Material.ARROW,
                config.getString("region-settings.gui.back.name", "&#55AAFF&lBack"),
                config.getStringList("region-settings.gui.back.lore")));
        inventory.setItem(CLOSE_SLOT, namedItem(
                Material.BARRIER,
                config.getString("region-settings.gui.close.name", "&#FF5555&lClose"),
                config.getStringList("region-settings.gui.close.lore")));

        viewer.openInventory(inventory);
    }

    public String actionForSlot(GuardRegionSettingsHolder.GuiType guiType, int slot) {
        return switch (guiType) {
            case CUSTOM -> customSlotActions.get(slot);
            case MAIN -> mainSlotActions.get(slot);
        };
    }

    public int closeSlot() {
        return CLOSE_SLOT;
    }

    private void populateMainFlags(Inventory inventory, GuardRegionSettings settings, GuardRegion region) {
        for (int i = 0; i < FLAG_ORDER.length; i++) {
            inventory.setItem(FLAG_SLOTS[i], flagToggle(FLAG_ORDER[i], settings.isAllowed(FLAG_ORDER[i])));
        }
        if (region.type() != GuardZoneType.CUSTOM) {
            return;
        }
        inventory.setItem(CUSTOM_TYPE_FEATURE_SLOTS[0], featureToggle("mob-spawn", settings.allowMobSpawn()));
        inventory.setItem(CUSTOM_TYPE_FEATURE_SLOTS[1], featureToggle("double-jump", settings.doubleJump()));
        inventory.setItem(CUSTOM_TYPE_FEATURE_SLOTS[2], featureToggle("spawn-effect", settings.spawnEffect()));
        inventory.setItem(CUSTOM_TYPE_FEATURE_SLOTS[3], featureToggle("zone-notify", settings.zoneNotify()));
        inventory.setItem(CUSTOM_TYPE_FEATURE_SLOTS[4], featureToggle("island-fall-protection", settings.islandFallProtection()));
    }

    private ItemStack regionInfo(GuardRegion region, GuardRegionSettings settings, GuardService guard) {
        FileConfiguration config = plugin.getGuardConfig();
        String typeColor = switch (region.type()) {
            case AFK -> "&#55FF55";
            case RTP -> "&#FFAA00";
            case CUSTOM -> "&#FFAA00";
            default -> "&#55AAFF";
        };
        List<String> lore = new ArrayList<>();
        lore.add("&8Guard");
        lore.add("&7");
        lore.add("&#55AAFFInformation:");
        lore.add("&#FFFFFFRegion: &#55FF55" + region.id());
        lore.add("&#FFFFFFType: " + typeColor + region.type().displayName());
        lore.add("&#FFFFFFWorld: &#55FF55" + region.worldName());
        lore.add("&#FFFFFFCoverage: &#AAAAAA" + (region.wholeWorld() ? "Entire world" : "Defined region"));
        LocationSummary center = formatCenter(guard.resolveCenter(region));
        lore.add("&#FFFFFFCenter: &#AAAAAA" + center.text());
        lore.add("&7");
        lore.add("&#AAAAAAClick items below to configure");
        return namedItem(
                Material.MAP,
                config.getString("region-settings.gui.info.name", "&#55AAFF&l{region}").replace("{region}", region.id()),
                lore);
    }

    private ItemStack customInfo(GuardRegion region) {
        FileConfiguration config = plugin.getGuardConfig();
        List<String> lore = new ArrayList<>();
        lore.add("&8Guard");
        lore.add("&7");
        lore.add("&#55AAFFInformation:");
        lore.add("&#FFFFFFRegion: &#55FF55" + region.id());
        lore.add("&#AAAAAACustomize optional flags for any zone type");
        lore.add("&#AAAAAAAll protection and feature toggles");
        return namedItem(
                Material.WRITABLE_BOOK,
                config.getString("region-settings.gui.custom-info.name", "&#FFAA00&lCustom Flags"),
                lore);
    }

    private ItemStack customButton() {
        FileConfiguration config = plugin.getGuardConfig();
        return namedItem(
                Material.NAME_TAG,
                config.getString("region-settings.gui.custom.name", "&#FFAA00&lCustom"),
                config.getStringList("region-settings.gui.custom.lore"));
    }

    private ItemStack spawnCenterButton(GuardRegion region, GuardService guard) {
        FileConfiguration config = plugin.getGuardConfig();
        LocationSummary center = formatCenter(guard.resolveCenter(region));
        List<String> lore = new ArrayList<>(config.getStringList("region-settings.gui.spawn-center.lore"));
        if (lore.isEmpty()) {
            lore.add("&8Guard");
            lore.add("&7");
            lore.add("&#55AAFFInformation:");
            lore.add("&#FFFFFFCurrent: &#AAAAAA" + center.text());
            lore.add("&7");
            lore.add("&#FFFF00▶ &#FFFF00&l&nCLICK&r &#FFFF00to set to your location");
        } else {
            List<String> resolved = new ArrayList<>();
            for (String line : lore) {
                resolved.add(line.replace("{center}", center.text()));
            }
            lore = resolved;
        }
        return namedItem(
                Material.COMPASS,
                config.getString("region-settings.gui.spawn-center.name", "&#55FF55&lSet Spawn Center"),
                lore);
    }

    private static LocationSummary formatCenter(org.bukkit.Location center) {
        if (center == null) {
            return new LocationSummary("Not set (auto-calculated)");
        }
        return new LocationSummary(String.format("%.1f, %.1f, %.1f",
                center.getX(), center.getY(), center.getZ()));
    }

    private record LocationSummary(String text) {
    }

    private ItemStack typeButton(GuardRegion region) {
        FileConfiguration config = plugin.getGuardConfig();
        String path = "region-settings.gui.type." + region.type().name().toLowerCase();
        Material material = Material.matchMaterial(config.getString(path + ".material", typeMaterial(region.type()).name()));
        if (material == null) {
            material = typeMaterial(region.type());
        }
        return namedItem(
                material,
                config.getString(path + ".name", typeName(region.type())),
                config.getStringList(path + ".lore"));
    }

    private ItemStack flagToggle(GuardFlag flag, boolean allowed) {
        FileConfiguration config = plugin.getGuardConfig();
        String path = "region-settings.gui.flags." + flag.configKey() + "." + (allowed ? "allowed" : "denied");
        Material material = Material.matchMaterial(config.getString(path + ".material", allowed ? "LIME_DYE" : "RED_DYE"));
        if (material == null) {
            material = allowed ? Material.LIME_DYE : Material.RED_DYE;
        }
        return namedItem(
                material,
                config.getString(path + ".name", flagLabel(flag, allowed)),
                config.getStringList(path + ".lore"));
    }

    private ItemStack featureToggle(String key, boolean enabled) {
        FileConfiguration config = plugin.getGuardConfig();
        String path = "region-settings.gui." + key + "." + (enabled ? "enabled" : "disabled");
        Material material = Material.matchMaterial(config.getString(path + ".material", enabled ? "LIME_DYE" : "GRAY_DYE"));
        if (material == null) {
            material = enabled ? Material.LIME_DYE : Material.GRAY_DYE;
        }
        return namedItem(
                material,
                config.getString(path + ".name", key),
                config.getStringList(path + ".lore"));
    }

    private static Material typeMaterial(GuardZoneType type) {
        return switch (type) {
            case AFK -> Material.AMETHYST_BLOCK;
            case RTP -> Material.ENDER_PEARL;
            case CUSTOM -> Material.WRITABLE_BOOK;
            default -> Material.IRON_DOOR;
        };
    }

    private static String typeName(GuardZoneType type) {
        return switch (type) {
            case AFK -> "&#55FF55&lAFK Zone";
            case RTP -> "&#FFAA00&lRTP Zone";
            case CUSTOM -> "&#FFAA00&lCustom Zone";
            default -> "&#55AAFF&lSpawn Zone";
        };
    }

    private static String flagLabel(GuardFlag flag, boolean allowed) {
        String state = allowed ? "&#55FF55Allowed" : "&#FF5555Denied";
        return "&#FFFFFF" + capitalize(flag.configKey().replace('-', ' ')) + ": " + state;
    }

    private static String capitalize(String input) {
        if (input == null || input.isBlank()) {
            return input;
        }
        return Character.toUpperCase(input.charAt(0)) + input.substring(1);
    }

    private ItemStack filler(FileConfiguration config) {
        Material material = Material.matchMaterial(config.getString("region-settings.gui.filler", "GRAY_STAINED_GLASS_PANE"));
        if (material == null) {
            material = Material.GRAY_STAINED_GLASS_PANE;
        }
        return namedItem(material, " ", List.of());
    }

    private ItemStack namedItem(Material material, String name, List<String> lore) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(TextUtil.parseGuiItemName(name));
            if (lore != null && !lore.isEmpty()) {
                meta.lore(TextUtil.parseGuiLoreList(lore));
            }
            item.setItemMeta(meta);
        }
        return item;
    }
}
