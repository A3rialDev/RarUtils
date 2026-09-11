package net.rarsmp.rarutils.kits;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.io.File;
import java.io.IOException;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

public final class KitService {

    public enum ResultType { SUCCESS, NOT_FOUND, ALREADY_CLAIMING, INVENTORY_FULL, EMPTY, ON_COOLDOWN, NO_PERMISSION }

    public static final class ClaimResult {
        private final ResultType type;
        private final long remainingMs;

        private ClaimResult(ResultType type, long remainingMs) {
            this.type = type;
            this.remainingMs = remainingMs;
        }

        public ResultType getType() { return type; }
        public long getRemainingMs() { return remainingMs; }

        static ClaimResult of(ResultType type) { return new ClaimResult(type, 0); }
        static ClaimResult onCooldown(long ms) { return new ClaimResult(ResultType.ON_COOLDOWN, ms); }
    }

    private final RarUtils plugin;
    private final File kitsFile;

    private final Map<String, Kit> kits = new LinkedHashMap<>();
    private final Map<UUID, Map<String, Long>> cooldowns = new ConcurrentHashMap<>();
    private final Set<UUID> claiming = ConcurrentHashMap.newKeySet();

    public KitService(RarUtils plugin) {
        this.plugin = plugin;
        File dir = new File(plugin.getDataFolder(), "kits");
        dir.mkdirs();
        this.kitsFile = new File(dir, "kits.yml");
    }

    public void load() {
        if (!kitsFile.exists()) {
            createDefaults();
        }
        YamlConfiguration cfg = YamlConfiguration.loadConfiguration(kitsFile);
        kits.clear();
        ConfigurationSection section = cfg.getConfigurationSection("kits");
        if (section == null) return;
        for (String id : section.getKeys(false)) {
            String display = section.getString(id + ".display", "&f" + id);
            int cooldown = section.getInt(id + ".cooldown", 86400);
            String permission = section.getString(id + ".permission", null);
            Kit kit = new Kit(id, display, cooldown);
            if (permission != null && !permission.isBlank()) {
                kit.setPermission(permission);
            }
            ConfigurationSection itemsSection = section.getConfigurationSection(id + ".items");
            if (itemsSection != null) {
                for (String slotKey : itemsSection.getKeys(false)) {
                    try {
                        int slot = Integer.parseInt(slotKey);
                        Object raw = itemsSection.get(slotKey);
                        if (raw instanceof ItemStack is) {
                            kit.getItems().put(slot, is);
                        }
                    } catch (NumberFormatException ignored) {
                    }
                }
            }
            kits.put(id.toLowerCase(), kit);
        }
        plugin.getLogger().info("Loaded " + kits.size() + " kits.");
    }

    public void save() {
        YamlConfiguration cfg = new YamlConfiguration();
        for (Kit kit : kits.values()) {
            String base = "kits." + kit.getId();
            cfg.set(base + ".display", kit.getDisplayName());
            cfg.set(base + ".cooldown", kit.getCooldownSeconds());
            if (kit.getPermission() != null && !kit.getPermission().equals(defaultKitPermission(kit.getId()))) {
                cfg.set(base + ".permission", kit.getPermission());
            }
            for (Map.Entry<Integer, ItemStack> entry : kit.getItems().entrySet()) {
                cfg.set(base + ".items." + entry.getKey(), entry.getValue());
            }
        }
        try {
            cfg.save(kitsFile);
        } catch (IOException ex) {
            plugin.getLogger().log(Level.WARNING, "Failed to save kits.yml", ex);
        }
    }

    public Collection<Kit> getKits() { return kits.values(); }

    public Kit getKit(String id) { return kits.get(id.toLowerCase()); }

    public boolean hasKit(String id) { return kits.containsKey(id.toLowerCase()); }

    public void addKit(Kit kit) {
        kits.put(kit.getId().toLowerCase(), kit);
        save();
    }

    public boolean hasKitPermission(Player player, String kitId) {
        Kit kit = kits.get(kitId.toLowerCase());
        if (kit == null) {
            return false;
        }
        return player.hasPermission(kit.getPermission());
    }

    public static String defaultKitPermission(String kitId) {
        return "rarutils.kit.use." + kitId.toLowerCase();
    }

    public ClaimResult claim(Player player, String kitId) {
        Kit kit = kits.get(kitId.toLowerCase());
        if (kit == null) return ClaimResult.of(ResultType.NOT_FOUND);

        if (!hasKitPermission(player, kitId)) return ClaimResult.of(ResultType.NO_PERMISSION);

        UUID uuid = player.getUniqueId();
        if (!claiming.add(uuid)) return ClaimResult.of(ResultType.ALREADY_CLAIMING);
        try {
            long now = System.currentTimeMillis();
            long lastClaim = cooldowns.getOrDefault(uuid, Map.of())
                    .getOrDefault(kitId.toLowerCase(), 0L);
            long cooldownMs = (long) kit.getCooldownSeconds() * 1000L;
            long remaining = cooldownMs - (now - lastClaim);
            if (remaining > 0) return ClaimResult.onCooldown(remaining);

            return giveKitItems(player, kit, kitId, now);
        } finally {
            claiming.remove(uuid);
        }
    }

    /** Admin give — skips permission and cooldown checks. */
    public ClaimResult adminGive(Player target, String kitId) {
        Kit kit = kits.get(kitId.toLowerCase());
        if (kit == null) {
            return ClaimResult.of(ResultType.NOT_FOUND);
        }
        UUID uuid = target.getUniqueId();
        if (!claiming.add(uuid)) {
            return ClaimResult.of(ResultType.ALREADY_CLAIMING);
        }
        try {
            return giveKitItems(target, kit, kitId, System.currentTimeMillis());
        } finally {
            claiming.remove(uuid);
        }
    }

    private ClaimResult giveKitItems(Player player, Kit kit, String kitId, long now) {
        Map<Integer, ItemStack> items = kit.getItems();
        if (items.isEmpty()) {
            return ClaimResult.of(ResultType.EMPTY);
        }
        if (!hasSpace(player, items.values())) {
            return ClaimResult.of(ResultType.INVENTORY_FULL);
        }
        for (ItemStack item : items.values()) {
            if (item != null && item.getType() != Material.AIR) {
                ItemStack clone = item.clone();
                if (plugin.getItemWorthService() != null) {
                    plugin.getItemWorthService().applyWorth(clone);
                }
                Map<Integer, ItemStack> leftover = player.getInventory().addItem(clone);
                for (ItemStack drop : leftover.values()) {
                    player.getWorld().dropItemNaturally(player.getLocation(), drop);
                }
            }
        }
        cooldowns.computeIfAbsent(player.getUniqueId(), k -> new ConcurrentHashMap<>())
                .put(kitId.toLowerCase(), now);
        return ClaimResult.of(ResultType.SUCCESS);
    }

    public long getRemainingMs(Player player, String kitId) {
        Kit kit = kits.get(kitId.toLowerCase());
        if (kit == null) return 0L;
        long lastClaim = cooldowns.getOrDefault(player.getUniqueId(), Map.of())
                .getOrDefault(kitId.toLowerCase(), 0L);
        long cooldownMs = (long) kit.getCooldownSeconds() * 1000L;
        return Math.max(0L, cooldownMs - (System.currentTimeMillis() - lastClaim));
    }

    private boolean hasSpace(Player player, Collection<ItemStack> items) {
        int empty = 0;
        for (ItemStack slot : player.getInventory().getStorageContents()) {
            if (slot == null || slot.getType() == Material.AIR) empty++;
        }
        int needed = 0;
        for (ItemStack item : items) {
            if (item != null && item.getType() != Material.AIR) needed++;
        }
        return empty >= needed;
    }

    private void createDefaults() {
        YamlConfiguration cfg = new YamlConfiguration();
        writeKit(cfg, "warrior", "&6&lWarrior", 86400, warriorItems());
        writeKit(cfg, "ranger", "&b&lRanger", 86400, rangerItems());
        writeKit(cfg, "miner", "&a&lMiner", 86400, minerItems());
        writeKit(cfg, "explorer", "&d&lExplorer", 86400, explorerItems());
        writeKit(cfg, "berserker", "&c&lBerserker", 86400, berserkerItems());
        try { cfg.save(kitsFile); } catch (IOException ex) {
            plugin.getLogger().log(Level.WARNING, "Failed to save default kits", ex);
        }
    }

    private void writeKit(YamlConfiguration cfg, String id, String display, int cooldown,
                           Map<Integer, ItemStack> items) {
        String base = "kits." + id;
        cfg.set(base + ".display", display);
        cfg.set(base + ".cooldown", cooldown);
        cfg.set(base + ".permission", defaultKitPermission(id));
        for (Map.Entry<Integer, ItemStack> e : items.entrySet()) {
            cfg.set(base + ".items." + e.getKey(), e.getValue());
        }
    }

    private Map<Integer, ItemStack> warriorItems() {
        Map<Integer, ItemStack> m = new LinkedHashMap<>();
        m.put(0, ench(Material.IRON_SWORD, Enchantment.SHARPNESS, 2));
        m.put(1, item(Material.IRON_HELMET));
        m.put(2, item(Material.IRON_CHESTPLATE));
        m.put(3, item(Material.IRON_LEGGINGS));
        m.put(4, item(Material.IRON_BOOTS));
        m.put(5, item(Material.COOKED_BEEF, 16));
        return m;
    }

    private Map<Integer, ItemStack> rangerItems() {
        Map<Integer, ItemStack> m = new LinkedHashMap<>();
        m.put(0, ench(Material.BOW, Enchantment.POWER, 2));
        m.put(1, item(Material.ARROW, 32));
        m.put(2, item(Material.LEATHER_HELMET));
        m.put(3, item(Material.LEATHER_CHESTPLATE));
        m.put(4, item(Material.LEATHER_LEGGINGS));
        m.put(5, item(Material.LEATHER_BOOTS));
        m.put(6, item(Material.COOKED_CHICKEN, 8));
        return m;
    }

    private Map<Integer, ItemStack> minerItems() {
        Map<Integer, ItemStack> m = new LinkedHashMap<>();
        m.put(0, ench(Material.IRON_PICKAXE, Enchantment.EFFICIENCY, 2));
        m.put(1, item(Material.IRON_SHOVEL));
        m.put(2, item(Material.IRON_AXE));
        m.put(3, item(Material.TORCH, 16));
        m.put(4, item(Material.BREAD, 8));
        return m;
    }

    private Map<Integer, ItemStack> explorerItems() {
        Map<Integer, ItemStack> m = new LinkedHashMap<>();
        m.put(0, ench(Material.GOLDEN_BOOTS, Enchantment.FEATHER_FALLING, 3));
        m.put(1, item(Material.COMPASS));
        m.put(2, item(Material.COOKED_PORKCHOP, 16));
        m.put(3, item(Material.ENDER_PEARL, 4));
        m.put(4, item(Material.OAK_LOG, 16));
        return m;
    }

    private Map<Integer, ItemStack> berserkerItems() {
        Map<Integer, ItemStack> m = new LinkedHashMap<>();
        m.put(0, ench(Material.DIAMOND_SWORD, Enchantment.SHARPNESS, 3));
        m.put(1, item(Material.GOLDEN_APPLE, 3));
        m.put(2, item(Material.IRON_CHESTPLATE));
        m.put(3, item(Material.IRON_LEGGINGS));
        m.put(4, item(Material.COOKED_BEEF, 8));
        return m;
    }

    private ItemStack item(Material mat) { return new ItemStack(mat); }

    private ItemStack item(Material mat, int amount) { return new ItemStack(mat, amount); }

    private ItemStack ench(Material mat, Enchantment e, int level) {
        ItemStack is = new ItemStack(mat);
        ItemMeta meta = is.getItemMeta();
        if (meta != null) { meta.addEnchant(e, level, true); is.setItemMeta(meta); }
        return is;
    }
}
