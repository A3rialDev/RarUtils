package net.rarsmp.rarutils.nametag;

import net.rarsmp.rarutils.nametag.entity.NameTagEntity;
import net.rarsmp.rarutils.nametag.entity.trait.SneakTrait;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerKickEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.event.player.PlayerToggleSneakEvent;
import org.jetbrains.annotations.NotNull;

public class EventsListener implements Listener {

    private final @NotNull NameTagService plugin;

    public EventsListener(@NotNull NameTagService plugin) {
        this.plugin = plugin;
    }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void onPlayerJoin(@NotNull PlayerJoinEvent event) {
        Bukkit.getAsyncScheduler().runNow(plugin.getPlugin(), (task) -> {
            if (!event.getPlayer().isConnected()) {
                return;
            }

            plugin.getEntityManager()
                .getOrCreateNameTagEntity(event.getPlayer())
                .updateVisibility();
        });
    }

//    @EventHandler
//    public void onEntityRemove(@NotNull EntityRemoveFromWorldEvent event) {
//        plugin.getEntityManager().removeLastSentPassengersCache(event.getEntity().getEntityId());
//
//        NameTagEntity entity = plugin.getEntityManager()
//            .removeEntity(event.getEntity());
//
//        if (entity != null) {
//            entity.destroy();
//        }
//    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onPlayerQuit(@NotNull PlayerQuitEvent event) {
        cleanupPlayer(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onPlayerKick(@NotNull PlayerKickEvent event) {
        cleanupPlayer(event.getPlayer());
    }

    private void cleanupPlayer(@NotNull Player player) {
        plugin.getSneakOcclusionTask().handleQuit(player.getUniqueId());
        plugin.getEntityManager().removeLastSentPassengersCache(player.getEntityId());

        NameTagEntity quittingTag = plugin.getEntityManager().getNameTagEntity(player);
        if (quittingTag != null) {
            quittingTag.destroy();
            plugin.getEntityManager().removeEntity(player);
        }

        for (final NameTagEntity entity : plugin.getEntityManager().getAllEntities()) {
            entity.getPassenger().removeViewer(player.getUniqueId());
        }
    }

    @EventHandler
    public void onPlayerChangeWorld(@NotNull PlayerChangedWorldEvent event) {
        NameTagEntity nameTagEntity = plugin.getEntityManager().getNameTagEntity(event.getPlayer());

        if (nameTagEntity == null) return;

        nameTagEntity.updateLocation();
        plugin.refreshSelfVisibility(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlayerTeleport(@NotNull PlayerTeleportEvent event) {
        Bukkit.getScheduler().runTask(plugin.getPlugin(), () -> {
            Player player = event.getPlayer();
            if (!player.isOnline()) {
                return;
            }
            NameTagEntity nameTagEntity = plugin.getEntityManager().getNameTagEntity(player);
            if (nameTagEntity == null) {
                return;
            }
            nameTagEntity.updateLocation();
            plugin.refreshSelfVisibility(player);
        });
    }


    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerDeath(@NotNull PlayerDeathEvent event) {
        Player player = event.getPlayer();
        plugin.getSneakOcclusionTask().restoreTarget(player);

        NameTagEntity nameTagEntity = plugin.getEntityManager().getNameTagEntity(player);
        if (nameTagEntity == null) {
            return;
        }

        nameTagEntity.hidePassenger();
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerRespawn(@NotNull PlayerRespawnEvent event) {
        Player player = event.getPlayer();

        Bukkit.getScheduler().runTask(plugin.getPlugin(), () -> {
            if (!player.isOnline()) {
                return;
            }

            NameTagEntity nameTagEntity = plugin.getEntityManager().getNameTagEntity(player);
            if (nameTagEntity == null) {
                nameTagEntity = plugin.getEntityManager().getOrCreateNameTagEntity(player);
            }

            nameTagEntity.showPassenger();
            plugin.refreshSelfVisibility(player);
        });
    }

    @EventHandler(ignoreCancelled = true)
    public void onPlayerSneak(@NotNull PlayerToggleSneakEvent event) {
        NameTagEntity nameTagEntity = plugin.getEntityManager()
            .getNameTagEntity(event.getPlayer());

        if (nameTagEntity != null
                && plugin.getConfig().getBoolean("sneak.enabled")
                && !event.getPlayer().isInsideVehicle()) {
            nameTagEntity.getTraits()
                .getOrAddTrait(SneakTrait.class, SneakTrait::new)
                .updateSneak(event.isSneaking());
        }

        if (event.isSneaking()) {
            plugin.getSneakOcclusionTask().updateTarget(event.getPlayer());
        } else {
            plugin.getSneakOcclusionTask().restoreTarget(event.getPlayer());
        }
    }
}
