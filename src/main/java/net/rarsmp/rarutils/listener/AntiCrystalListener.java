package net.rarsmp.rarutils.listener;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.MessageDelivery;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.SoundUtil;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.EnderCrystal;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class AntiCrystalListener implements Listener {

    private final RarUtils plugin;
    private final Map<UUID, Long> messageCooldownUntil = new ConcurrentHashMap<>();

    public AntiCrystalListener(RarUtils plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        if (!enabled()) {
            return;
        }
        Player player = event.getPlayer();
        if (canBypass(player)) {
            return;
        }
        Material type = event.getBlock().getType();
        if (blockAnchors() && type == Material.RESPAWN_ANCHOR) {
            event.setCancelled(true);
            notify(player, "anchor-blocked");
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onInteract(PlayerInteractEvent event) {
        if (!enabled()) {
            return;
        }
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        Player player = event.getPlayer();
        if (canBypass(player)) {
            return;
        }
        ItemStack item = event.getItem();
        Material itemType = item != null ? item.getType() : Material.AIR;

        if (blockCrystals() && itemType == Material.END_CRYSTAL) {
            if (event.getAction() == Action.RIGHT_CLICK_BLOCK || event.getAction() == Action.RIGHT_CLICK_AIR) {
                event.setCancelled(true);
                notify(player, "blocked");
                return;
            }
        }

        if (!blockAnchors()) {
            return;
        }
        if (event.getClickedBlock() == null || event.getClickedBlock().getType() != Material.RESPAWN_ANCHOR) {
            return;
        }
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        event.setCancelled(true);
        notify(player, "anchor-blocked");
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onCrystalDamage(EntityDamageByEntityEvent event) {
        if (!enabled() || !blockCrystals()) {
            return;
        }
        if (!(event.getDamager() instanceof EnderCrystal)) {
            return;
        }
        if (event.getEntity() instanceof Player player && canBypass(player)) {
            return;
        }
        event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onEntityExplode(EntityExplodeEvent event) {
        if (!enabled()) {
            return;
        }
        Entity source = event.getEntity();
        if (blockCrystals() && source instanceof EnderCrystal) {
            event.setCancelled(true);
            return;
        }
        if (blockAnchors() && source instanceof Player player) {
            if (event.getLocation().getBlock().getType() == Material.RESPAWN_ANCHOR
                    || containsAnchorBlock(event)) {
                event.setCancelled(true);
                if (!canBypass(player)) {
                    notify(player, "anchor-blocked");
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent event) {
        if (!enabled() || !blockAnchors()) {
            return;
        }
        if (event.getBlock().getType() == Material.RESPAWN_ANCHOR) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        messageCooldownUntil.remove(event.getPlayer().getUniqueId());
    }

    private boolean containsAnchorBlock(EntityExplodeEvent event) {
        return event.blockList().stream().anyMatch(block -> block.getType() == Material.RESPAWN_ANCHOR);
    }

    private boolean enabled() {
        return plugin.getCombatConfig().getBoolean("anti-crystal-pvp.enabled", true);
    }

    private boolean blockCrystals() {
        return plugin.getCombatConfig().getBoolean("anti-crystal-pvp.block-end-crystals", true);
    }

    private boolean blockAnchors() {
        return plugin.getCombatConfig().getBoolean("anti-crystal-pvp.block-respawn-anchors", true);
    }

    private boolean canBypass(Player player) {
        if (player == null) {
            return true;
        }
        String permission = plugin.getCombatConfig().getString(
                "anti-crystal-pvp.bypass-permission",
                "rarutils.combat.crystal.bypass"
        );
        return player.hasPermission(permission);
    }

    private void notify(Player player, String messageKey) {
        long cooldownMs = Math.max(0L, plugin.getCombatConfig().getLong("anti-crystal-pvp.message-cooldown-seconds", 2L))
                * 1000L;
        long now = System.currentTimeMillis();
        UUID uuid = player.getUniqueId();
        Long until = messageCooldownUntil.get(uuid);
        if (until != null && now < until) {
            return;
        }
        messageCooldownUntil.put(uuid, now + cooldownMs);

        FileConfiguration config = plugin.getCombatConfig();
        ConfigurationSection section = config.getConfigurationSection("anti-crystal-pvp");
        if (section == null) {
            return;
        }
        ConfigurationSection messages = section.getConfigurationSection("messages." + messageKey);
        if (messages == null) {
            return;
        }
        String prefix = section.getString("prefix", "&#b347ff&lCRYSTAL &#888888▶");
        String body = messages.getString("message", "");
        if (body.isBlank()) {
            return;
        }
        MessageDelivery delivery = MessageDelivery.fromConfig(messages.getString("delivery", "ACTIONBAR"));
        MessageUtil.sendPrefixed(player, prefix, body, delivery);
        SoundUtil.play(player, section, "blocked");
    }
}
