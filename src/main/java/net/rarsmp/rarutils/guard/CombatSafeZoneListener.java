package net.rarsmp.rarutils.guard;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.SoundUtil;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.inventory.ItemStack;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class CombatSafeZoneListener implements Listener {

    private final RarUtils plugin;
    private final CombatSafeZoneBarrierService barrierService;
    private final Map<UUID, Long> messageCooldownUntil = new ConcurrentHashMap<>();

    public CombatSafeZoneListener(RarUtils plugin, CombatSafeZoneBarrierService barrierService) {
        this.plugin = plugin;
        this.barrierService = barrierService;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        if (!event.hasChangedBlock()) {
            return;
        }
        Player player = event.getPlayer();
        if (!shouldEnforce(player)) {
            barrierService.clear(player);
            return;
        }
        GuardService guard = plugin.getGuardService();
        if (guard == null) {
            return;
        }
        if (CombatSafeZoneBarrierService.wouldEnterCombatProtectedZone(guard, event.getFrom(), event.getTo())) {
            event.setCancelled(true);
            notifyBlocked(player);
            barrierService.refresh(player);
            return;
        }
        barrierService.refresh(player);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent event) {
        Player player = event.getPlayer();
        if (!shouldEnforce(player)) {
            return;
        }
        GuardService guard = plugin.getGuardService();
        if (guard == null) {
            return;
        }
        if (!CombatSafeZoneBarrierService.wouldEnterCombatProtectedZone(guard, event.getFrom(), event.getTo())) {
            return;
        }
        event.setCancelled(true);
        if (event.getCause() == PlayerTeleportEvent.TeleportCause.ENDER_PEARL) {
            refundPearl(player);
        }
        notifyBlocked(player);
        barrierService.refresh(player);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        barrierService.clear(event.getPlayer());
        messageCooldownUntil.remove(event.getPlayer().getUniqueId());
    }

    private boolean shouldEnforce(Player player) {
        if (plugin.getCombatService() == null || plugin.getGuardService() == null) {
            return false;
        }
        if (!plugin.getCombatConfig().getBoolean("safe-zone-barrier.enabled", true)) {
            return false;
        }
        if (!plugin.getCombatService().isInCombat(player)) {
            return false;
        }
        if (plugin.getCombatService().canBypassCombat(player)) {
            return false;
        }
        if (plugin.getGuardService().bypasses(player, player.getLocation())) {
            return false;
        }
        return true;
    }

    private void notifyBlocked(Player player) {
        long cooldownMs = Math.max(0L, plugin.getCombatConfig().getLong("safe-zone-barrier.message-cooldown-seconds", 2L))
                * 1000L;
        long now = System.currentTimeMillis();
        UUID uuid = player.getUniqueId();
        Long until = messageCooldownUntil.get(uuid);
        if (until != null && now < until) {
            return;
        }
        messageCooldownUntil.put(uuid, now + cooldownMs);
        MessageUtil.sendFeature(player, plugin.getCombatConfig(), "safe-zone-blocked");
        SoundUtil.play(player, plugin.getCombatConfig(), "safe-zone-blocked");
    }

    private static void refundPearl(Player player) {
        Map<Integer, ItemStack> leftover = player.getInventory().addItem(new ItemStack(Material.ENDER_PEARL, 1));
        leftover.values().forEach(item -> player.getWorld().dropItemNaturally(player.getLocation(), item));
    }
}
