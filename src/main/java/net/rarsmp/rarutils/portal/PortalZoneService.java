package net.rarsmp.rarutils.portal;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.Axis;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Orientable;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

public final class PortalZoneService {

    private static final String WAND_MARKER = "portal";

    private final RarUtils plugin;
    private final NamespacedKey wandTypeKey;
    private final Map<String, PortalZone> zones = new HashMap<>();
    private final Map<String, PortalZoneSettings> zoneSettings = new HashMap<>();
    private final Map<UUID, Location> pos1 = new HashMap<>();
    private final Map<UUID, Location> pos2 = new HashMap<>();
    private final Map<UUID, String> editingZone = new HashMap<>();
    private FileConfiguration storage;

    public PortalZoneService(RarUtils plugin) {
        this.plugin = plugin;
        this.wandTypeKey = new NamespacedKey(plugin, "portal-wand");
        load();
    }

    public void load() {
        storage = plugin.getYamlBlobStore().loadYaml("portal-zones", "data/portal-zones.yml");
        zones.clear();
        zoneSettings.clear();
        ConfigurationSection section = storage.getConfigurationSection("zones");
        if (section == null) {
            return;
        }
        for (String id : section.getKeys(false)) {
            ConfigurationSection zone = section.getConfigurationSection(id);
            if (zone == null) {
                continue;
            }
            String world = zone.getString("world", "world");
            Location a = readLocation(world, zone, "pos1");
            Location b = readLocation(world, zone, "pos2");
            if (a == null || b == null) {
                continue;
            }
            String key = id.toLowerCase(Locale.ROOT);
            zones.put(key, new PortalZone(id, a, b));
            zoneSettings.put(key, PortalZoneSettings.fromSection(zone));
        }
    }

    public void save() {
        storage.set("zones", null);
        ConfigurationSection section = storage.createSection("zones");
        for (PortalZone zone : zones.values()) {
            String key = zone.id().toLowerCase(Locale.ROOT);
            ConfigurationSection node = section.createSection(key);
            node.set("world", zone.worldName());
            writeLocation(node.createSection("pos1"), zone.cornerA());
            writeLocation(node.createSection("pos2"), zone.cornerB());
            PortalZoneSettings settings = zoneSettings.get(key);
            if (settings != null) {
                settings.write(node);
            }
        }
        plugin.getYamlBlobStore().saveYamlAsync("portal-zones", storage, "portal-zones");
    }

    public ItemStack createWand() {
        FileConfiguration config = plugin.getPortalZonesConfig();
        Material material = Material.matchMaterial(config.getString("wand.material", "BLAZE_ROD"));
        if (material == null || material.isAir()) {
            material = Material.BLAZE_ROD;
        }
        ItemStack wand = new ItemStack(material);
        ItemMeta meta = wand.getItemMeta();
        if (meta != null) {
            meta.displayName(TextUtil.parseGuiItemName(config.getString("wand.name", "&#AA55FF&lPORTAL WAND")));
            meta.lore(TextUtil.parseGuiLoreList(config.getStringList("wand.lore")));
            meta.getPersistentDataContainer().set(wandTypeKey, PersistentDataType.STRING, WAND_MARKER);
            wand.setItemMeta(meta);
        }
        return wand;
    }

    public boolean isWand(ItemStack item) {
        if (item == null || !item.hasItemMeta()) {
            return false;
        }
        String raw = item.getItemMeta().getPersistentDataContainer().get(wandTypeKey, PersistentDataType.STRING);
        return WAND_MARKER.equalsIgnoreCase(raw);
    }

    public void setPos1(Player player, Location location) {
        pos1.put(player.getUniqueId(), location.clone());
        sendPos(player, "pos1-set", location);
    }

    public void setPos2(Player player, Location location) {
        pos2.put(player.getUniqueId(), location.clone());
        sendPos(player, "pos2-set", location);
    }

    public boolean createZone(Player player, String name) {
        Location a = pos1.get(player.getUniqueId());
        Location b = pos2.get(player.getUniqueId());
        if (a == null || b == null || a.getWorld() == null || b.getWorld() == null
                || !a.getWorld().equals(b.getWorld())) {
            MessageUtil.sendFeature(player, plugin.getPortalZonesConfig(), "no-selection");
            return false;
        }
        String id = name.toLowerCase(Locale.ROOT);
        zones.put(id, new PortalZone(name, a, b));
        zoneSettings.putIfAbsent(id, PortalZoneSettings.defaults());
        fillPortalBlocks(zones.get(id));
        save();
        editingZone.put(player.getUniqueId(), id);
        MessageUtil.sendFeature(player, plugin.getPortalZonesConfig(), "zone-created", "{name}", name);
        return true;
    }

    public boolean deleteZone(Player player, String name) {
        String id = name.toLowerCase(Locale.ROOT);
        PortalZone zone = zones.remove(id);
        if (zone == null) {
            MessageUtil.sendFeature(player, plugin.getPortalZonesConfig(), "zone-not-found", "{name}", name);
            return false;
        }
        zoneSettings.remove(id);
        clearPortalBlocks(zone);
        save();
        MessageUtil.sendFeature(player, plugin.getPortalZonesConfig(), "zone-deleted", "{name}", name);
        return true;
    }

    public boolean setCommand(Player player, String zoneName, String command) {
        String id = zoneName.toLowerCase(Locale.ROOT);
        if (!zones.containsKey(id)) {
            MessageUtil.sendFeature(player, plugin.getPortalZonesConfig(), "zone-not-found", "{name}", zoneName);
            return false;
        }
        String normalized = normalizeCommand(command);
        if (!isAllowedCommand(normalized)) {
            MessageUtil.sendFeature(player, plugin.getPortalZonesConfig(), "invalid-command");
            return false;
        }
        PortalZoneSettings settings = zoneSettings.computeIfAbsent(id, ignored -> PortalZoneSettings.defaults());
        settings.setCommand(normalized);
        save();
        editingZone.put(player.getUniqueId(), id);
        MessageUtil.sendFeature(player, plugin.getPortalZonesConfig(), "command-set",
                "{name}", zones.get(id).id(), "{command}", normalized);
        return true;
    }

    public PortalZone zoneAt(Location location) {
        for (PortalZone zone : zones.values()) {
            if (zone.contains(location)) {
                return zone;
            }
        }
        return null;
    }

    public PortalZone zone(String name) {
        return zones.get(name.toLowerCase(Locale.ROOT));
    }

    public PortalZoneSettings settings(String name) {
        return zoneSettings.get(name.toLowerCase(Locale.ROOT));
    }

    public List<String> zoneNames() {
        return zones.values().stream().map(PortalZone::id).sorted(String.CASE_INSENSITIVE_ORDER).toList();
    }

    public String resolveZoneName(Player player, String explicit) {
        if (explicit != null && !explicit.isBlank()) {
            return explicit;
        }
        String editing = editingZone.get(player.getUniqueId());
        if (editing != null && zones.containsKey(editing)) {
            return zones.get(editing).id();
        }
        PortalZone at = zoneAt(player.getLocation());
        return at != null ? at.id() : null;
    }

    public boolean toggleCountdown(String zoneName) {
        String id = zoneName.toLowerCase(Locale.ROOT);
        if (!zones.containsKey(id)) {
            return false;
        }
        PortalZoneSettings settings = zoneSettings.computeIfAbsent(id, ignored -> PortalZoneSettings.defaults());
        settings.toggleCountdown();
        save();
        return settings.countdownEnabled();
    }

    private void fillPortalBlocks(PortalZone zone) {
        World world = zone.world();
        if (world == null) {
            return;
        }
        Axis axis = zone.maxBlockX() - zone.minBlockX() >= zone.maxBlockZ() - zone.minBlockZ()
                ? Axis.X : Axis.Z;
        BlockData portalData = Material.NETHER_PORTAL.createBlockData();
        if (portalData instanceof Orientable orientable) {
            orientable.setAxis(axis);
            portalData = orientable;
        }
        for (int x = zone.minBlockX(); x <= zone.maxBlockX(); x++) {
            for (int y = zone.minBlockY(); y <= zone.maxBlockY(); y++) {
                for (int z = zone.minBlockZ(); z <= zone.maxBlockZ(); z++) {
                    Block block = world.getBlockAt(x, y, z);
                    if (block.getType().isAir()) {
                        block.setBlockData(portalData, false);
                    }
                }
            }
        }
    }

    private void clearPortalBlocks(PortalZone zone) {
        World world = zone.world();
        if (world == null) {
            return;
        }
        for (int x = zone.minBlockX(); x <= zone.maxBlockX(); x++) {
            for (int y = zone.minBlockY(); y <= zone.maxBlockY(); y++) {
                for (int z = zone.minBlockZ(); z <= zone.maxBlockZ(); z++) {
                    Block block = world.getBlockAt(x, y, z);
                    if (block.getType() == Material.NETHER_PORTAL) {
                        block.setType(Material.AIR, false);
                    }
                }
            }
        }
    }

    private void sendPos(Player player, String key, Location location) {
        MessageUtil.sendFeature(player, plugin.getPortalZonesConfig(), key,
                "{x}", String.valueOf(location.getBlockX()),
                "{y}", String.valueOf(location.getBlockY()),
                "{z}", String.valueOf(location.getBlockZ()));
    }

    private static Location readLocation(String worldName, ConfigurationSection section, String key) {
        ConfigurationSection node = section.getConfigurationSection(key);
        if (node == null) {
            return null;
        }
        World world = org.bukkit.Bukkit.getWorld(worldName);
        if (world == null) {
            return null;
        }
        return new Location(world,
                node.getDouble("x"),
                node.getDouble("y"),
                node.getDouble("z"));
    }

    private static void writeLocation(ConfigurationSection section, Location location) {
        section.set("x", location.getX());
        section.set("y", location.getY());
        section.set("z", location.getZ());
    }

    public static String normalizeCommand(String command) {
        if (command == null) {
            return "";
        }
        String trimmed = command.trim();
        if (trimmed.startsWith("/")) {
            trimmed = trimmed.substring(1);
        }
        return trimmed;
    }

    public static boolean isAllowedCommand(String command) {
        if (command == null || command.isBlank()) {
            return false;
        }
        String base = command.toLowerCase(Locale.ROOT).split("\\s+")[0];
        return switch (base) {
            case "rtp", "wildtp", "warp", "warps", "afk" -> true;
            default -> false;
        };
    }
}
