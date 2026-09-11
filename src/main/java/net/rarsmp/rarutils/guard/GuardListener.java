package net.rarsmp.rarutils.guard;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.hanging.HangingBreakByEntityEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.Sound;

public final class GuardListener implements Listener {

    private final RarUtils plugin;

    public GuardListener(RarUtils plugin) {
        this.plugin = plugin;
    }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.HIGH)
    public void onBreak(BlockBreakEvent event) {
        denyIfBlocked(event.getPlayer(), event.getBlock().getLocation(), GuardFlag.BREAK, () -> event.setCancelled(true));
    }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.HIGH)
    public void onPlace(BlockPlaceEvent event) {
        denyIfBlocked(event.getPlayer(), event.getBlock().getLocation(), GuardFlag.PLACE, () -> event.setCancelled(true));
    }

    @EventHandler(ignoreCancelled = true)
    public void onWand(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        ItemStack item = event.getItem();
        GuardService guard = plugin.getGuardService();
        if (guard == null || !guard.isWand(item)) {
            return;
        }
        if (!event.getPlayer().hasPermission("rarutils.guard.admin")) {
            return;
        }
        event.setCancelled(true);
        if (event.getAction() == Action.LEFT_CLICK_BLOCK && event.getClickedBlock() != null) {
            guard.setPos1(event.getPlayer(), event.getClickedBlock().getLocation());
        } else if (event.getAction() == Action.RIGHT_CLICK_BLOCK && event.getClickedBlock() != null) {
            guard.setPos2(event.getPlayer(), event.getClickedBlock().getLocation());
        }
    }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.HIGH)
    public void onInteractBlock(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        Action action = event.getAction();
        if (action != Action.RIGHT_CLICK_BLOCK && action != Action.LEFT_CLICK_BLOCK) {
            return;
        }
        if (event.getClickedBlock() == null) {
            return;
        }
        GuardService guard = plugin.getGuardService();
        if (guard == null || guard.isWand(event.getItem())) {
            return;
        }
        denyIfBlocked(event.getPlayer(), event.getClickedBlock().getLocation(), GuardFlag.INTERACT, () -> event.setCancelled(true));
    }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.HIGH)
    public void onInteractEntity(PlayerInteractAtEntityEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        Entity entity = event.getRightClicked();
        if (isNpcOrVillager(entity)) {
            return;
        }
        denyIfBlocked(event.getPlayer(), entity.getLocation(), GuardFlag.INTERACT, () -> event.setCancelled(true));
    }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.HIGH)
    public void onFallDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        if (event.getCause() != EntityDamageEvent.DamageCause.FALL) {
            return;
        }
        GuardDoubleJumpListener doubleJump = plugin.getGuardDoubleJumpListener();
        if (doubleJump != null && doubleJump.consumeFallProtection(player)) {
            event.setCancelled(true);
            player.setFallDistance(0.0f);
            return;
        }
        GuardService guard = plugin.getGuardService();
        if (guard == null || guard.isAllowed(player, player.getLocation(), GuardFlag.FALL_DAMAGE)) {
            return;
        }
        event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.HIGH)
    public void onDamageEntity(EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof Player player)) {
            return;
        }
        GuardService guard = plugin.getGuardService();
        if (guard == null) {
            return;
        }
        GuardFlag flag = event.getEntity() instanceof Player ? GuardFlag.PVP : GuardFlag.BREAK;
        if (guard.isAllowed(player, event.getEntity().getLocation(), flag)) {
            return;
        }
        event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.HIGH)
    public void onHangingBreak(HangingBreakByEntityEvent event) {
        if (!(event.getRemover() instanceof Player player)) {
            return;
        }
        denyIfBlocked(player, event.getEntity().getLocation(), GuardFlag.BREAK, () -> event.setCancelled(true));
    }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.HIGH)
    public void onPickup(EntityPickupItemEvent event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        denyIfBlocked(player, event.getItem().getLocation(), GuardFlag.PICKUP, () -> event.setCancelled(true));
    }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.HIGH)
    public void onDrop(PlayerDropItemEvent event) {
        denyIfBlocked(event.getPlayer(), event.getPlayer().getLocation(), GuardFlag.DROP, () -> event.setCancelled(true));
    }

    private void denyIfBlocked(Player player, org.bukkit.Location location, GuardFlag flag, Runnable cancel) {
        GuardService guard = plugin.getGuardService();
        if (guard == null) {
            return;
        }
        if (guard.bypasses(player, location)) {
            return;
        }
        if (guard.isInGuardedZone(location) && !guard.isAllowed(player, location, flag)) {
            cancel.run();
            player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 1.0f, 0.85f);
        }
    }

    private boolean isNpcOrVillager(Entity entity) {
        if (entity.getType() == org.bukkit.entity.EntityType.VILLAGER
                || entity.getType() == org.bukkit.entity.EntityType.WANDERING_TRADER) {
            return true;
        }
        return entity.hasMetadata("NPC");
    }
}
