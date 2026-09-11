package net.rarsmp.rarutils.service;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.MessageDelivery;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class CombatService {

    private final RarUtils plugin;
    private final Map<UUID, Long> combatUntil = new ConcurrentHashMap<>();
    private final Map<Material, Integer> itemCooldowns = new HashMap<>();
    private BukkitTask actionBarTask;

    public CombatService(RarUtils plugin) {
        this.plugin = plugin;
        reload();
        startActionBarTask();
    }

    public void reload() {
        itemCooldowns.clear();
        FileConfiguration config = plugin.getCombatConfig();
        ConfigurationSection items = config.getConfigurationSection("item-cooldowns.items");
        if (items != null) {
            for (String key : items.getKeys(false)) {
                ConfigurationSection section = items.getConfigurationSection(key);
                if (section == null) {
                    continue;
                }
                Material material = Material.matchMaterial(section.getString("material", key));
                if (material == null || material.isAir()) {
                    continue;
                }
                int seconds = section.getInt("cooldown-seconds", 0);
                if (seconds > 0) {
                    itemCooldowns.put(material, seconds);
                }
            }
        }
        restartActionBarTask();
    }

    public void shutdown() {
        if (actionBarTask != null) {
            actionBarTask.cancel();
            actionBarTask = null;
        }
        combatUntil.clear();
    }

    public void tag(Player player) {
        if (canBypassCombat(player)) {
            return;
        }
        long until = System.currentTimeMillis() + combatDurationMillis();
        combatUntil.put(player.getUniqueId(), until);
        updateActionBar(player);
    }

    public void tagBoth(Player attacker, Player victim) {
        tag(attacker);
        tag(victim);
    }

    public boolean isInCombat(Player player) {
        return remainingMillis(player) > 0;
    }

    public long remainingMillis(Player player) {
        Long until = combatUntil.get(player.getUniqueId());
        if (until == null) {
            return 0L;
        }
        long remaining = until - System.currentTimeMillis();
        if (remaining <= 0) {
            combatUntil.remove(player.getUniqueId());
            return 0L;
        }
        return remaining;
    }

    public String remainingTimeFormatted(Player player) {
        long millis = remainingMillis(player);
        if (millis <= 0) {
            return "0";
        }
        return String.valueOf((int) Math.ceil(millis / 1000.0));
    }

    public void clear(Player player) {
        combatUntil.remove(player.getUniqueId());
    }

    public void punishCombatLog(Player player) {
        FileConfiguration config = plugin.getCombatConfig();
        ConfigurationSection section = config.getConfigurationSection("combat.combat-log");
        if (section == null || !section.getBoolean("enabled", true)) {
            return;
        }

        Location location = player.getLocation();
        if (section.getBoolean("drop-loot", true)) {
            dropInventory(player, location);
        }

        String broadcast = section.getString("broadcast", "");
        if (!broadcast.isBlank()) {
            String prefix = TextUtil.normalizePrefix(config.getString("prefix", "&#ff3333&lCOMBAT &#888888▶"));
            String body = broadcast
                    .replace("{player}", player.getName())
                    .replace("{prefix}", prefix);
            Bukkit.broadcast(TextUtil.parse(body));
        }

        player.setHealth(0.0);
        clear(player);
    }

    public boolean canBypassCombat(Player player) {
        if (plugin.getAdminSettingsService() != null
                && plugin.getAdminSettingsService().bypassesCombat(player)) {
            return true;
        }
        if (plugin.getDevSettingsService() != null
                && player.hasPermission("rarutils.devsettings")
                && plugin.getDevSettingsService().isEnabled(player, "combat-bypass")) {
            return true;
        }
        return player.hasPermission(plugin.getCombatConfig().getString("combat.bypass-permission", "rarutils.combat.bypass"));
    }

    public boolean canBypassCooldown(Player player) {
        if (plugin.getAdminSettingsService() != null
                && plugin.getAdminSettingsService().bypassesCombat(player)) {
            return true;
        }
        if (plugin.getDevSettingsService() != null
                && player.hasPermission("rarutils.devsettings")
                && plugin.getDevSettingsService().isEnabled(player, "combat-bypass")) {
            return true;
        }
        return player.hasPermission(plugin.getCombatConfig().getString("item-cooldowns.bypass-permission", "rarutils.combat.cooldown.bypass"));
    }

    public boolean itemCooldownsEnabled() {
        return plugin.getCombatConfig().getBoolean("item-cooldowns.enabled", true);
    }

    public Integer getItemCooldownSeconds(Material material) {
        return itemCooldowns.get(material);
    }

    public boolean isOnItemCooldown(Player player, Material material) {
        return player.getCooldown(material) > 0;
    }

    public void applyItemCooldown(Player player, Material material) {
        Integer seconds = itemCooldowns.get(material);
        if (seconds == null || seconds <= 0) {
            return;
        }
        player.setCooldown(material, seconds * 20);
    }

    public void sendCooldownBlockedMessage(Player player, Material material) {
        FileConfiguration config = plugin.getCombatConfig();
        ConfigurationSection messageSection = config.getConfigurationSection("item-cooldowns.blocked-message");
        String body = messageSection != null
                ? messageSection.getString("message", "&#ff5555Please wait {time} before using this again.")
                : "&#ff5555Please wait {time} before using this again.";
        body = body.replace("{time}", formatCooldownRemaining(player, material));
        MessageDelivery delivery = messageSection != null
                ? MessageDelivery.fromConfig(messageSection.getString("delivery", "ACTIONBAR"))
                : MessageDelivery.ACTIONBAR;
        MessageUtil.send(player, body, delivery);
    }

    private String formatCooldownRemaining(Player player, Material material) {
        int ticks = player.getCooldown(material);
        if (ticks <= 0) {
            return "0.0s";
        }
        double seconds = ticks / 20.0;
        if (seconds >= 10) {
            return ((int) Math.ceil(seconds)) + "s";
        }
        return String.format(Locale.US, "%.1fs", seconds);
    }

    private void dropInventory(Player player, Location location) {
        for (ItemStack item : player.getInventory().getContents()) {
            dropItem(location, item);
        }
        for (ItemStack item : player.getInventory().getArmorContents()) {
            dropItem(location, item);
        }
        dropItem(location, player.getInventory().getItemInOffHand());
        player.getInventory().clear();
        player.getInventory().setArmorContents(new ItemStack[4]);
        player.getInventory().setItemInOffHand(null);
    }

    private void dropItem(Location location, ItemStack item) {
        if (item == null || item.getType().isAir()) {
            return;
        }
        location.getWorld().dropItemNaturally(location, item.clone());
    }

    private long combatDurationMillis() {
        return plugin.getCombatConfig().getLong("combat.duration-seconds", 15L) * 1000L;
    }

    private void startActionBarTask() {
        FileConfiguration config = plugin.getCombatConfig();
        long interval = config.getLong("combat.update-interval-ticks", 10L);
        actionBarTask = plugin.getServer().getScheduler().runTaskTimer(plugin, this::tickActionBars, interval, interval);
    }

    private void restartActionBarTask() {
        if (actionBarTask != null) {
            actionBarTask.cancel();
        }
        startActionBarTask();
    }

    private void tickActionBars() {
        if (combatUntil.isEmpty()) {
            return;
        }
        String format = plugin.getCombatConfig().getString("combat.actionbar", "&#ff3333🗡 Combat: {time}");
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (remainingMillis(player) > 0) {
                updateActionBar(player, format);
            }
        }
    }

    private void updateActionBar(Player player) {
        String format = plugin.getCombatConfig().getString("combat.actionbar", "&#ff3333🗡 Combat: {time}");
        updateActionBar(player, format);
    }

    private void updateActionBar(Player player, String format) {
        String line = format.replace("{time}", remainingTimeFormatted(player));
        player.sendActionBar(TextUtil.parse(line));
    }
}
