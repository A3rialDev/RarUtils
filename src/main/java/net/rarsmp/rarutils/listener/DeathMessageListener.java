package net.rarsmp.rarutils.listener;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;
import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.service.DeathMessageService;
import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.time.Duration;

public final class DeathMessageListener implements Listener {

    private final RarUtils plugin;

    public DeathMessageListener(RarUtils plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onDeath(PlayerDeathEvent event) {
        if (!plugin.getFeatureManager().isEnabled("deathmessages")) {
            return;
        }

        Player dead = event.getEntity();
        if (plugin.getPlayerSettingsService() != null
                && !plugin.getPlayerSettingsService().getBooleanOrDefault(dead, "death-messages", true)) {
            event.deathMessage(Component.empty());
            return;
        }

        DeathMessageService service = plugin.getDeathMessageService();
        if (service.isEnabled()) {
            Component message = service.buildMessage(event);

            event.deathMessage(Component.empty());
            event.deathScreenMessageOverride(message);

            dead.sendMessage(message);

            double radius = service.nearbyRadius();
            for (Player viewer : dead.getWorld().getPlayers()) {
                if (viewer.equals(dead)) {
                    continue;
                }
                if (!viewer.getLocation().getWorld().equals(dead.getLocation().getWorld())) {
                    continue;
                }
                if (viewer.getLocation().distanceSquared(dead.getLocation()) <= radius * radius) {
                    viewer.sendMessage(message);
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onRespawn(PlayerRespawnEvent event) {
        if (!plugin.getFeatureManager().isEnabled("deathmessages")) {
            return;
        }

        Player player = event.getPlayer();
        FileConfiguration config = plugin.getDeathMessagesConfig();
        if (!config.getBoolean("death-screen.enabled", true)) {
            return;
        }
        if (player.getGameMode() == GameMode.SPECTATOR || player.getGameMode() == GameMode.CREATIVE) {
            return;
        }

        long delay = Math.max(1L, config.getLong("death-screen.sound-delay-ticks", 2L));
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (!player.isOnline()) {
                return;
            }
            giveStarterKit(player, config);
            showDeathTitle(player, config);
            playDeathSound(player, config);
        }, delay);
    }

    private void giveStarterKit(Player player, FileConfiguration config) {
        ConfigurationSection kit = config.getConfigurationSection("starter-kit");
        if (kit == null || !kit.getBoolean("enabled", true)) {
            return;
        }

        PlayerInventory inventory = player.getInventory();
        inventory.setHelmet(starterItem(kit, "helmet", "CHAINMAIL_HELMET"));
        inventory.setChestplate(starterItem(kit, "chestplate", "CHAINMAIL_CHESTPLATE"));
        inventory.setLeggings(starterItem(kit, "leggings", "CHAINMAIL_LEGGINGS"));
        inventory.setBoots(starterItem(kit, "boots", "CHAINMAIL_BOOTS"));

        ItemStack sword = starterItem(kit, "sword", "IRON_SWORD");
        if (sword != null) {
            inventory.addItem(sword);
            inventory.setItemInMainHand(sword.clone());
        }
    }

    private ItemStack starterItem(ConfigurationSection kit, String key, String defaultMaterial) {
        ItemStack item = single(kit.getString(key, defaultMaterial));
        if (item != null && kit.getBoolean("curse-of-vanishing", true)) {
            item.addUnsafeEnchantment(Enchantment.VANISHING_CURSE, 1);
        }
        return item;
    }

    private ItemStack single(String materialName) {
        if (materialName == null || materialName.isBlank()) {
            return null;
        }
        Material material = Material.matchMaterial(materialName);
        if (material == null || material.isAir()) {
            return null;
        }
        return new ItemStack(material);
    }

    private void showDeathTitle(Player player, FileConfiguration config) {
        String titleRaw = config.getString("death-screen.title", "&7You died");
        String subtitleRaw = config.getString("death-screen.subtitle", "&fYou received the starter kit");
        Component title = TextUtil.parse(titleRaw);
        Component subtitle = subtitleRaw == null || subtitleRaw.isBlank()
                ? Component.empty()
                : TextUtil.parse(subtitleRaw);

        Title.Times times = Title.Times.times(
                Duration.ofMillis(config.getLong("death-screen.fade-in-ticks", 10) * 50L),
                Duration.ofMillis(config.getLong("death-screen.stay-ticks", 60) * 50L),
                Duration.ofMillis(config.getLong("death-screen.fade-out-ticks", 20) * 50L)
        );
        player.showTitle(Title.title(title, subtitle, times));
    }

    private void playDeathSound(Player player, FileConfiguration config) {
        ConfigurationSection sounds = config.getConfigurationSection("sounds");
        ConfigurationSection entry = sounds != null ? sounds.getConfigurationSection("death") : null;
        String soundName = entry != null
                ? entry.getString("sound", "ENTITY_WOLF_DEATH")
                : "ENTITY_WOLF_DEATH";
        float volume = entry != null ? (float) entry.getDouble("volume", 1.0) : 1.0f;
        float pitch = entry != null ? (float) entry.getDouble("pitch", 1.0) : 1.0f;

        try {
            Sound sound = Sound.valueOf(soundName.toUpperCase());
            player.playSound(player, sound, volume, pitch);
        } catch (IllegalArgumentException ignored) {
            player.playSound(player, Sound.ENTITY_WOLF_DEATH, 1.0f, 1.0f);
        }
    }
}
