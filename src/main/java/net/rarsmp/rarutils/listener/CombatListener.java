package net.rarsmp.rarutils.listener;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.service.CombatService;
import org.bukkit.Material;
import org.bukkit.entity.EnderPearl;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

public final class CombatListener implements Listener {

    private final RarUtils plugin;
    private final CombatService combatService;

    public CombatListener(RarUtils plugin) {
        this.plugin = plugin;
        this.combatService = plugin.getCombatService();
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDamage(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Player victim)) {
            return;
        }

        Player attacker = resolveAttacker(event.getDamager());
        if (attacker == null || attacker.equals(victim)) {
            return;
        }

        combatService.tagBoth(attacker, victim);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        if (!combatService.isInCombat(player)) {
            return;
        }
        combatService.punishCombatLog(player);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onConsume(PlayerItemConsumeEvent event) {
        if (!combatService.itemCooldownsEnabled()) {
            return;
        }
        Player player = event.getPlayer();
        Material material = event.getItem().getType();
        if (combatService.getItemCooldownSeconds(material) == null) {
            return;
        }
        if (combatService.canBypassCooldown(player)) {
            return;
        }
        if (combatService.isOnItemCooldown(player, material)) {
            event.setCancelled(true);
            combatService.sendCooldownBlockedMessage(player, material);
            return;
        }
        plugin.getServer().getScheduler().runTask(plugin, () -> combatService.applyItemCooldown(player, material));
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onInteract(PlayerInteractEvent event) {
        if (!combatService.itemCooldownsEnabled()) {
            return;
        }
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        ItemStack item = event.getItem();
        if (item == null || item.getType().isAir()) {
            return;
        }
        Material material = item.getType();
        if (combatService.getItemCooldownSeconds(material) == null) {
            return;
        }
        if (material.isEdible()) {
            return;
        }
        Player player = event.getPlayer();
        if (combatService.canBypassCooldown(player)) {
            return;
        }
        if (combatService.isOnItemCooldown(player, material)) {
            event.setCancelled(true);
            combatService.sendCooldownBlockedMessage(player, material);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onProjectileLaunch(ProjectileLaunchEvent event) {
        if (!combatService.itemCooldownsEnabled()) {
            return;
        }
        Projectile projectile = event.getEntity();
        if (!(projectile instanceof EnderPearl)) {
            return;
        }
        if (!(projectile.getShooter() instanceof Player player)) {
            return;
        }
        Material material = Material.ENDER_PEARL;
        if (combatService.getItemCooldownSeconds(material) == null) {
            return;
        }
        if (combatService.canBypassCooldown(player)) {
            return;
        }
        combatService.applyItemCooldown(player, material);
    }

    private Player resolveAttacker(org.bukkit.entity.Entity damager) {
        if (damager instanceof Player player) {
            return player;
        }
        if (damager instanceof Projectile projectile && projectile.getShooter() instanceof Player shooter) {
            return shooter;
        }
        return null;
    }
}
