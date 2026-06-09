package net.rarsmp.rarutils.listener;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.rtp.RtpTargetWorld;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.SoundUtil;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerPortalEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

public final class RtpWorldBlockerListener implements Listener {

    private final RarUtils plugin;

    public RtpWorldBlockerListener(RarUtils plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onEndEyeUse(PlayerInteractEvent event) {
        if (plugin.getRtpWorldToggleService().isEnabled(RtpTargetWorld.END)
                || !plugin.getRtpWorldToggleService().isRestrictionEnabled(RtpTargetWorld.END)) {
            return;
        }
        if (event.getHand() != EquipmentSlot.HAND || event.getAction() != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        ItemStack item = event.getItem();
        if (item == null || item.getType() != Material.ENDER_EYE) {
            return;
        }
        Block clicked = event.getClickedBlock();
        if (clicked == null || clicked.getType() != Material.END_PORTAL_FRAME) {
            return;
        }
        event.setCancelled(true);
        deny(event.getPlayer(), RtpTargetWorld.END.prettyName());
    }

    @EventHandler
    public void onPortal(PlayerPortalEvent event) {
        World to = event.getTo() != null ? event.getTo().getWorld() : null;
        if (to == null) {
            return;
        }
        if (to.getEnvironment() == World.Environment.NETHER
                && !plugin.getRtpWorldToggleService().isEnabled(RtpTargetWorld.NETHER)
                && plugin.getRtpWorldToggleService().isRestrictionEnabled(RtpTargetWorld.NETHER)) {
            event.setCancelled(true);
            deny(event.getPlayer(), RtpTargetWorld.NETHER.prettyName());
            return;
        }
        if (to.getEnvironment() == World.Environment.THE_END
                && !plugin.getRtpWorldToggleService().isEnabled(RtpTargetWorld.END)
                && plugin.getRtpWorldToggleService().isRestrictionEnabled(RtpTargetWorld.END)) {
            event.setCancelled(true);
            deny(event.getPlayer(), RtpTargetWorld.END.prettyName());
        }
    }

    @EventHandler
    public void onWorldChange(PlayerChangedWorldEvent event) {
        checkAndKickIfInsideDisabled(event.getPlayer());
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Bukkit.getScheduler().runTaskLater(plugin, () -> checkAndKickIfInsideDisabled(event.getPlayer()), 5L);
    }

    private void checkAndKickIfInsideDisabled(Player player) {
        if (player == null || !player.isOnline()) {
            return;
        }
        World world = player.getWorld();
        if (world.getEnvironment() == World.Environment.NETHER
                && !plugin.getRtpWorldToggleService().isEnabled(RtpTargetWorld.NETHER)
                && plugin.getRtpWorldToggleService().isRestrictionEnabled(RtpTargetWorld.NETHER)) {
            kickToFallback(player, RtpTargetWorld.NETHER);
            return;
        }
        if (world.getEnvironment() == World.Environment.THE_END
                && !plugin.getRtpWorldToggleService().isEnabled(RtpTargetWorld.END)
                && plugin.getRtpWorldToggleService().isRestrictionEnabled(RtpTargetWorld.END)) {
            kickToFallback(player, RtpTargetWorld.END);
        }
    }

    private void kickToFallback(Player player, RtpTargetWorld type) {
        String fallbackName = plugin.getRtpWorldToggleService().fallbackWorld(type);
        World fallback = fallbackName != null ? Bukkit.getWorld(fallbackName) : null;
        if (fallback == null && !Bukkit.getWorlds().isEmpty()) {
            fallback = Bukkit.getWorlds().get(0);
        }
        if (fallback != null) {
            Location target = fallback.getSpawnLocation();
            player.teleportAsync(target);
        }
        deny(player, type.prettyName());
    }

    private void deny(Player player, String worldName) {
        MessageUtil.sendFeature(player, plugin.getRtpConfig(), "world-closed", "{world}", worldName);
        SoundUtil.play(player, plugin.getRtpConfig(), "teleport-cancel");
    }
}
