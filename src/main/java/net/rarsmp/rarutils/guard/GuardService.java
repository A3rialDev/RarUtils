package net.rarsmp.rarutils.guard;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class GuardService {

    public static final String DEV_BYPASS_SETTING = "guard-bypass";

    private final RarUtils plugin;
    private final NamespacedKey wandTypeKey;
    private static final String WAND_MARKER = "region";
    private final Map<String, GuardRegion> regions = new HashMap<>();
    private final Map<String, GuardRegionSettings> regionSettings = new HashMap<>();
    private final Map<String, Location> spawnCenters = new HashMap<>();
    private final Map<UUID, Location> pos1 = new HashMap<>();
    private final Map<UUID, Location> pos2 = new HashMap<>();
    private final Map<UUID, GuardZoneType> activeWand = new HashMap<>();
    private final Set<UUID> globalBreakAllowed = new HashSet<>();
    private final Map<UUID, Set<String>> bypassRegions = new HashMap<>();
    private FileConfiguration storage;

    public GuardService(RarUtils plugin) {
        this.plugin = plugin;
        this.wandTypeKey = new NamespacedKey(plugin, "guard-wand");
        load();
    }

    public void load() {
        storage = plugin.getYamlBlobStore().loadYaml("guard-data", "data/guard-data.yml");
        regions.clear();
        regionSettings.clear();
        spawnCenters.clear();
        globalBreakAllowed.clear();
        bypassRegions.clear();
        for (String raw : storage.getStringList("break-allowed")) {
            parseUuid(raw).ifPresent(globalBreakAllowed::add);
        }
        ConfigurationSection section = storage.getConfigurationSection("regions");
        if (section != null) {
            for (String id : section.getKeys(false)) {
                ConfigurationSection region = section.getConfigurationSection(id);
                if (region == null) {
                    continue;
                }
                String world = region.getString("world", "world");
                GuardZoneType type = GuardZoneType.parse(region.getString("type", "GUARD"));
                boolean wholeWorld = region.getBoolean("whole-world", false);
                Location a = wholeWorld ? null : readLocation(world, region, "pos1");
                Location b = wholeWorld ? null : readLocation(world, region, "pos2");
                regions.put(id.toLowerCase(Locale.ROOT), new GuardRegion(id, world, type, wholeWorld, a, b));
                regionSettings.put(id.toLowerCase(Locale.ROOT), GuardRegionSettings.fromSection(region, type));
                Location center = readLocation(world, region, "spawn-center");
                if (center != null) {
                    spawnCenters.put(id.toLowerCase(Locale.ROOT), center);
                }
            }
        }
        ConfigurationSection bypass = storage.getConfigurationSection("bypass");
        if (bypass != null) {
            for (String uuidRaw : bypass.getKeys(false)) {
                parseUuid(uuidRaw).ifPresent(uuid -> bypassRegions.put(uuid, new HashSet<>(bypass.getStringList(uuidRaw))));
            }
        }
    }

    public void save() {
        storage.set("break-allowed", globalBreakAllowed.stream().map(UUID::toString).sorted().toList());
        storage.set("regions", null);
        ConfigurationSection section = storage.createSection("regions");
        for (GuardRegion region : regions.values()) {
            String id = region.id().toLowerCase(Locale.ROOT);
            ConfigurationSection node = section.createSection(id);
            node.set("world", region.worldName());
            node.set("type", region.type().name());
            node.set("whole-world", region.wholeWorld());
            if (!region.wholeWorld()) {
                Location a = region.cornerA();
                Location b = region.cornerB();
                if (a != null) {
                    writeLocation(node.createSection("pos1"), a);
                }
                if (b != null) {
                    writeLocation(node.createSection("pos2"), b);
                }
            }
            GuardRegionSettings settings = regionSettings.get(id);
            if (settings != null) {
                settings.write(node);
            }
            Location center = spawnCenters.get(id);
            if (center != null) {
                writeLocation(node.createSection("spawn-center"), center);
            }
        }
        ConfigurationSection bypass = storage.createSection("bypass");
        for (Map.Entry<UUID, Set<String>> entry : bypassRegions.entrySet()) {
            bypass.set(entry.getKey().toString(), new ArrayList<>(entry.getValue()));
        }
        plugin.getYamlBlobStore().saveYamlAsync("guard-data", storage, "guard-data");
    }

    public ItemStack createWand() {
        return createWand(GuardZoneType.GUARD);
    }

    public ItemStack createWand(GuardZoneType ignored) {
        FileConfiguration config = plugin.getGuardConfig();
        Material material = Material.matchMaterial(config.getString("wand.material", "STICK"));
        if (material == null || material.isAir()) {
            material = Material.STICK;
        }
        String configuredName = config.getString("wand.name", "&#55AAFF&lRegion Wand");
        ItemStack wand = new ItemStack(material);
        ItemMeta meta = wand.getItemMeta();
        if (meta != null) {
            meta.displayName(TextUtil.parseGuiItemName(configuredName));
            List<String> lore = new ArrayList<>(config.getStringList("wand.lore"));
            if (lore.isEmpty()) {
                lore.add("&8Guard");
                lore.add("&7Left-click: position 1");
                lore.add("&7Right-click: position 2");
                lore.add("&7Set type in &f/rg settings");
            }
            meta.lore(TextUtil.parseGuiLoreList(lore));
            meta.getPersistentDataContainer().set(wandTypeKey, PersistentDataType.STRING, WAND_MARKER);
            wand.setItemMeta(meta);
        }
        return wand;
    }

    public boolean deleteRegion(String name) {
        String id = name.toLowerCase(java.util.Locale.ROOT);
        if (!regions.containsKey(id)) return false;
        regions.remove(id);
        regionSettings.remove(id);
        spawnCenters.remove(id);
        save();
        return true;
    }

    public boolean isWand(ItemStack item) {
        return wandType(item) != null;
    }

    public GuardZoneType wandType(ItemStack item) {
        if (item == null || !item.hasItemMeta()) {
            return null;
        }
        String raw = item.getItemMeta().getPersistentDataContainer().get(wandTypeKey, PersistentDataType.STRING);
        if (raw == null) {
            return null;
        }
        if (WAND_MARKER.equalsIgnoreCase(raw)) {
            return GuardZoneType.GUARD;
        }
        try {
            return GuardZoneType.parse(raw);
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    public void setPos1(Player player, Location location) {
        pos1.put(player.getUniqueId(), location.clone());
        sendPos(player, "pos1-set", location);
    }

    public void setPos2(Player player, Location location) {
        pos2.put(player.getUniqueId(), location.clone());
        sendPos(player, "pos2-set", location);
    }

    public boolean createRegion(Player player, String name, GuardZoneType type) {
        return createRegion(player, name, type, null);
    }

    public boolean createRegion(Player player, String name, GuardZoneType type, Boolean zoneNotify) {
        Location a = pos1.get(player.getUniqueId());
        Location b = pos2.get(player.getUniqueId());
        if (a == null || b == null || a.getWorld() == null || b.getWorld() == null
                || !a.getWorld().equals(b.getWorld())) {
            MessageUtil.sendFeature(player, plugin.getGuardConfig(), "no-selection");
            return false;
        }
        String id = name.toLowerCase(Locale.ROOT);
        regions.put(id, new GuardRegion(name, a.getWorld().getName(), type, false, a, b));
        GuardRegionSettings settings = GuardRegionSettings.defaults(type);
        applyZoneNotifyDefault(settings, type, zoneNotify);
        regionSettings.put(id, settings);
        save();
        MessageUtil.sendFeature(player, plugin.getGuardConfig(), "region-created",
                "{name}", name, "{type}", type.displayName());
        sendZoneNotifyChoice(player, name, settings.zoneNotify());
        return true;
    }

    public boolean renewRegion(Player player, String name) {
        String id = name.toLowerCase(Locale.ROOT);
        GuardRegion existing = regions.get(id);
        if (existing == null) {
            MessageUtil.sendFeature(player, plugin.getGuardConfig(), "region-not-found", "{name}", name);
            return false;
        }

        Location a = pos1.get(player.getUniqueId());
        Location b = pos2.get(player.getUniqueId());
        if (a == null && b == null) {
            MessageUtil.sendFeature(player, plugin.getGuardConfig(), "renew-no-positions");
            return false;
        }
        if (a == null || b == null) {
            MessageUtil.sendFeature(player, plugin.getGuardConfig(), "renew-missing-position",
                    "{position}", a == null ? "1" : "2");
            return false;
        }
        if (a.getWorld() == null || b.getWorld() == null || !a.getWorld().equals(b.getWorld())) {
            MessageUtil.sendFeature(player, plugin.getGuardConfig(), "renew-world-mismatch");
            return false;
        }

        regions.put(id, new GuardRegion(
                existing.id(),
                a.getWorld().getName(),
                existing.type(),
                false,
                a,
                b));
        save();
        MessageUtil.sendFeature(player, plugin.getGuardConfig(), "region-renewed",
                "{name}", existing.id(),
                "{world}", a.getWorld().getName());
        return true;
    }

    public boolean setRegionType(String id, GuardZoneType type) {
        return setRegionType(id, type, null);
    }

    public boolean setRegionType(String id, GuardZoneType type, Boolean zoneNotify) {
        String key = id.toLowerCase(Locale.ROOT);
        GuardRegion region = regions.get(key);
        if (region == null) {
            return false;
        }
        regions.put(key, new GuardRegion(
                region.id(),
                region.worldName(),
                type,
                region.wholeWorld(),
                region.cornerA(),
                region.cornerB()));
        GuardRegionSettings existing = regionSettings.get(key);
        GuardRegionSettings settings;
        if (type == GuardZoneType.CUSTOM) {
            settings = existing != null ? existing : GuardRegionSettings.defaults(GuardZoneType.CUSTOM);
        } else {
            settings = GuardRegionSettings.defaults(type);
            applyZoneNotifyDefault(settings, type, zoneNotify);
        }
        regionSettings.put(key, settings);
        save();
        return true;
    }

    public void setZoneNotify(String id, boolean enabled) {
        String key = id.toLowerCase(Locale.ROOT);
        GuardRegion region = regions.get(key);
        if (region == null) {
            return;
        }
        GuardRegionSettings settings = regionSettings.computeIfAbsent(key, ignored -> GuardRegionSettings.defaults(region.type()));
        settings.setZoneNotify(enabled);
        save();
    }

    private void applyZoneNotifyDefault(GuardRegionSettings settings, GuardZoneType type, Boolean override) {
        if (override != null) {
            settings.setZoneNotify(override);
            return;
        }
        String path = "zone-notify.default-on-create." + type.configKey();
        boolean defaultValue = plugin.getGuardConfig().getBoolean(path, settings.zoneNotify());
        settings.setZoneNotify(defaultValue);
    }

    private void sendZoneNotifyChoice(Player player, String regionName, boolean enabled) {
        MessageUtil.sendFeature(player, plugin.getGuardConfig(),
                enabled ? "zone-notify-enabled" : "zone-notify-disabled",
                "{region}", regionName);
    }

    public GuardZoneType cycleRegionType(String id) {
        GuardRegion region = region(id);
        if (region == null) {
            return null;
        }
        GuardZoneType next = switch (region.type()) {
            case GUARD -> GuardZoneType.AFK;
            case AFK -> GuardZoneType.RTP;
            case RTP -> GuardZoneType.CUSTOM;
            case CUSTOM -> GuardZoneType.GUARD;
        };
        setRegionType(id, next);
        return next;
    }

    public boolean guardWorld(Player player, String worldName) {
        return guardWorld(player, worldName, null);
    }

    public boolean guardWorld(Player player, String worldName, Boolean zoneNotify) {
        String id = worldName.toLowerCase(Locale.ROOT);
        regions.put(id, new GuardRegion(worldName, worldName, GuardZoneType.GUARD, true, null, null));
        GuardRegionSettings settings = GuardRegionSettings.defaults(GuardZoneType.GUARD);
        applyZoneNotifyDefault(settings, GuardZoneType.GUARD, zoneNotify);
        regionSettings.put(id, settings);
        save();
        MessageUtil.sendFeature(player, plugin.getGuardConfig(), "world-guarded", "{name}", worldName);
        sendZoneNotifyChoice(player, worldName, settings.zoneNotify());
        return true;
    }

    public void grantUserBypass(Player staff, Player target) {
        UUID uuid = target.getUniqueId();
        if (globalBreakAllowed.remove(uuid)) {
            save();
            MessageUtil.sendFeature(staff, plugin.getGuardConfig(), "bypass-user-revoked",
                    "{target}", target.getName());
            return;
        }
        globalBreakAllowed.add(uuid);
        save();
        MessageUtil.sendFeature(staff, plugin.getGuardConfig(), "bypass-user-granted",
                "{target}", target.getName());
    }

    public boolean hasUserBypass(Player player) {
        return globalBreakAllowed.contains(player.getUniqueId());
    }

    public void grantBypass(Player staff, Player target, String regionKey) {
        String key = regionKey.toLowerCase(Locale.ROOT);
        Set<String> personal = bypassRegions.computeIfAbsent(target.getUniqueId(), ignored -> new HashSet<>());
        if (personal.remove(key)) {
            if (personal.isEmpty()) {
                bypassRegions.remove(target.getUniqueId());
            }
            save();
            MessageUtil.sendFeature(staff, plugin.getGuardConfig(), "bypass-revoked",
                    "{target}", target.getName(), "{scope}", regionKey);
            return;
        }
        personal.add(key);
        save();
        MessageUtil.sendFeature(staff, plugin.getGuardConfig(), "bypass-granted",
                "{target}", target.getName(), "{scope}", regionKey);
    }

    public void clearBypass(Player staff, Player target) {
        boolean cleared = false;
        if (bypassRegions.remove(target.getUniqueId()) != null) {
            cleared = true;
        }
        if (globalBreakAllowed.remove(target.getUniqueId())) {
            cleared = true;
        }
        save();
        if (cleared) {
            MessageUtil.sendFeature(staff, plugin.getGuardConfig(), "bypass-cleared", "{target}", target.getName());
        } else {
            MessageUtil.sendFeature(staff, plugin.getGuardConfig(), "bypass-none", "{target}", target.getName());
        }
    }

    public void revokeUserBypass(Player staff, Player target) {
        if (globalBreakAllowed.remove(target.getUniqueId())) {
            save();
            MessageUtil.sendFeature(staff, plugin.getGuardConfig(), "bypass-user-revoked",
                    "{target}", target.getName());
        } else {
            MessageUtil.sendFeature(staff, plugin.getGuardConfig(), "bypass-user-none",
                    "{target}", target.getName());
        }
    }

    public void revokeBypass(Player staff, Player target, String regionKey) {
        String key = regionKey.toLowerCase(Locale.ROOT);
        Set<String> personal = bypassRegions.get(target.getUniqueId());
        if (personal != null && personal.remove(key)) {
            if (personal.isEmpty()) {
                bypassRegions.remove(target.getUniqueId());
            }
            save();
            MessageUtil.sendFeature(staff, plugin.getGuardConfig(), "bypass-revoked",
                    "{target}", target.getName(), "{scope}", regionKey);
            return;
        }
        MessageUtil.sendFeature(staff, plugin.getGuardConfig(), "bypass-scope-none",
                "{target}", target.getName(), "{scope}", regionKey);
    }

    public List<String> bypassRegionNames(UUID uuid) {
        Set<String> personal = bypassRegions.get(uuid);
        if (personal == null || personal.isEmpty()) {
            return List.of();
        }
        return personal.stream().sorted().toList();
    }

    public void allowBreak(Player staff, Player target) {
        grantUserBypass(staff, target);
    }

    public boolean canBreak(Player player, Location location) {
        return isAllowed(player, location, GuardFlag.BREAK);
    }

    public boolean isAllowed(Player player, Location location, GuardFlag flag) {
        if (bypasses(player, location)) {
            return true;
        }
        GuardRegion region = regionAt(location);
        if (region == null) {
            return true;
        }
        return settings(region.id()).isAllowed(flag);
    }

    public boolean shouldNotifyZone(Location location, boolean entering) {
        GuardRegion region = regionAt(location);
        return region != null && settings(region.id()).zoneNotify();
    }

    public boolean shouldNotifyLeave(Location location) {
        GuardRegion region = regionAt(location);
        return region != null && settings(region.id()).zoneNotify();
    }

    public boolean bypasses(Player player, Location location) {
        if (player.isOp()) {
            return true;
        }
        if (globalBreakAllowed.contains(player.getUniqueId())) {
            return true;
        }
        if (plugin.getDevSettingsService() != null && player.hasPermission("rarutils.devsettings")
                && plugin.getDevSettingsService().isEnabled(player, DEV_BYPASS_SETTING)) {
            return true;
        }
        if (plugin.getAdminSettingsService() != null
                && plugin.getAdminSettingsService().bypassesGuard(player)) {
            return true;
        }
        Set<String> personal = bypassRegions.get(player.getUniqueId());
        if (personal == null || personal.isEmpty()) {
            return false;
        }
        GuardRegion region = regionAt(location);
        if (region != null && personal.contains(region.id().toLowerCase(Locale.ROOT))) {
            return true;
        }
        return location.getWorld() != null
                && personal.contains(location.getWorld().getName().toLowerCase(Locale.ROOT));
    }

    public boolean isInGuardedZone(Location location) {
        return regionAt(location) != null;
    }

    public GuardRegion regionAt(Location location) {
        GuardRegion best = null;
        for (GuardRegion region : regions.values()) {
            if (region.contains(location)) {
                best = region;
            }
        }
        return best;
    }

    public GuardRegion guardedAt(Location location) {
        GuardRegion best = null;
        for (GuardRegion region : regions.values()) {
            if (region.type() != GuardZoneType.GUARD) {
                continue;
            }
            if (region.contains(location)) {
                best = region;
            }
        }
        return best;
    }

    /** Guard region at X/Z footprint — includes players flying above/below the cuboid. */
    public GuardRegion guardedAtHorizontally(Location location) {
        GuardRegion best = null;
        for (GuardRegion region : regions.values()) {
            if (region.type() != GuardZoneType.GUARD) {
                continue;
            }
            if (region.containsHorizontally(location)) {
                best = region;
            }
        }
        return best;
    }

    /**
     * Any protected region (GUARD, CUSTOM, AFK — everything except RTP wilderness) at the X/Z
     * footprint. Client-side obfuscation must skip these: masking spawn builds sends mass block
     * changes that re-render sections black when players fly above them.
     */
    public GuardRegion safeZoneAtHorizontally(Location location) {
        GuardRegion best = null;
        for (GuardRegion region : regions.values()) {
            if (region.type() == GuardZoneType.RTP) {
                continue;
            }
            if (region.containsHorizontally(location)) {
                best = region;
            }
        }
        return best;
    }

    /**
     * Region at {@code location} where PvP is disabled (safe zone). RTP zones are excluded.
     */
    public GuardRegion combatProtectedRegionAt(Location location) {
        GuardRegion region = regionAt(location);
        if (region == null || region.type() == GuardZoneType.RTP) {
            return null;
        }
        if (settings(region.id()).allowPvp()) {
            return null;
        }
        return region;
    }

    public GuardRegion zoneAt(Location location, GuardZoneType type) {
        for (GuardRegion region : regions.values()) {
            if (region.type() == type && region.contains(location)) {
                return region;
            }
        }
        return null;
    }

    public List<GuardRegion> afkZones() {
        return regions.values().stream().filter(region -> region.type() == GuardZoneType.AFK).toList();
    }

    public List<GuardRegion> rtpZones() {
        return regions.values().stream().filter(region -> region.type() == GuardZoneType.RTP).toList();
    }

    public List<GuardRegion> allRegions() {
        return List.copyOf(regions.values());
    }

    public GuardRegion region(String id) {
        return regions.get(id.toLowerCase(Locale.ROOT));
    }

    public GuardRegionSettings settings(String id) {
        String key = id.toLowerCase(Locale.ROOT);
        GuardRegion region = regions.get(key);
        if (region == null) {
            return GuardRegionSettings.defaults(GuardZoneType.GUARD);
        }
        return regionSettings.computeIfAbsent(key, ignored -> GuardRegionSettings.defaults(region.type()));
    }

    public boolean toggleSetting(String id, String settingKey) {
        String key = id.toLowerCase(Locale.ROOT);
        GuardRegion region = regions.get(key);
        if (region == null) {
            return false;
        }
        GuardRegionSettings current = regionSettings.computeIfAbsent(key, ignored -> GuardRegionSettings.defaults(region.type()));
        boolean enabled;
        switch (settingKey) {
            case "double-jump" -> enabled = current.toggleDoubleJump();
            case "spawn-effect" -> enabled = current.toggleSpawnEffect();
            case "zone-notify" -> enabled = current.toggleZoneNotify();
            case "mob-spawn" -> enabled = current.toggleMobSpawn();
            case "hunger-loss" -> enabled = current.toggleAllowHungerLoss();
            case "island-fall-protection" -> enabled = current.toggleIslandFallProtection();
            default -> {
                GuardFlag flag = GuardFlag.fromConfigKey(settingKey);
                if (flag == null) {
                    return false;
                }
                enabled = current.toggle(flag);
            }
        }
        regionSettings.put(key, current);
        save();
        return enabled;
    }

    public boolean toggleDoubleJump(String id) {
        return toggleSetting(id, "double-jump");
    }

    public boolean toggleSpawnEffect(String id) {
        return toggleSetting(id, "spawn-effect");
    }

    public GuardRegion doubleJumpRegionAt(Location location) {
        if (location == null) {
            return null;
        }
        GuardRegion match = null;
        for (GuardRegion region : regions.values()) {
            if (!region.contains(location)) {
                continue;
            }
            if (!settings(region.id()).doubleJump()) {
                continue;
            }
            match = region;
        }
        return match;
    }

    public void setSpawnCenter(String id, Location location) {
        String key = id.toLowerCase(Locale.ROOT);
        if (regions.get(key) == null || location == null || location.getWorld() == null) {
            return;
        }
        spawnCenters.put(key, location.clone());
        save();
    }

    public Location spawnCenter(String id) {
        Location stored = spawnCenters.get(id.toLowerCase(Locale.ROOT));
        return stored != null ? stored.clone() : null;
    }

    public Location resolveCenter(GuardRegion region) {
        if (region == null) {
            return null;
        }
        org.bukkit.World world = org.bukkit.Bukkit.getWorld(region.worldName());
        return region.resolveCenter(world, spawnCenter(region.id()));
    }

    public boolean teleportToCenter(Player player, String regionId) {
        GuardRegion region = region(regionId);
        if (region == null) {
            return false;
        }
        Location center = resolveCenter(region);
        if (center == null) {
            return false;
        }
        return player.teleport(center);
    }

    public boolean mobSpawningAllowed(Location location) {
        GuardRegion region = regionAt(location);
        if (region == null) {
            return true;
        }
        return settings(region.id()).allowMobSpawn();
    }

    public boolean hungerLossAllowed(Location location) {
        GuardRegion region = regionAt(location);
        if (region == null) {
            return true;
        }
        return settings(region.id()).allowHungerLoss();
    }

    private void sendPos(Player player, String key, Location location) {
        MessageUtil.sendFeature(player, plugin.getGuardConfig(), key,
                "{x}", String.valueOf(location.getBlockX()),
                "{y}", String.valueOf(location.getBlockY()),
                "{z}", String.valueOf(location.getBlockZ()));
    }

    private static void writeLocation(ConfigurationSection section, Location location) {
        section.set("x", location.getBlockX());
        section.set("y", location.getBlockY());
        section.set("z", location.getBlockZ());
    }

    private static Location readLocation(String worldName, ConfigurationSection region, String key) {
        ConfigurationSection section = region.getConfigurationSection(key);
        if (section == null) {
            return null;
        }
        org.bukkit.World world = org.bukkit.Bukkit.getWorld(worldName);
        if (world == null) {
            return null;
        }
        return new Location(world, section.getInt("x"), section.getInt("y"), section.getInt("z"));
    }

    private java.util.Optional<UUID> parseUuid(String raw) {
        try {
            return java.util.Optional.of(UUID.fromString(raw));
        } catch (IllegalArgumentException ignored) {
            return java.util.Optional.empty();
        }
    }
}
