package net.rarsmp.rarutils.security;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRegisterChannelEvent;
import org.bukkit.scheduler.BukkitTask;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class HackClientBlockerListener implements Listener {

    private final RarUtils plugin;
    private final HackClientBlockerService service;
    private final Map<UUID, BukkitTask> pendingScans = new ConcurrentHashMap<>();
    private final Set<UUID> loggedClientInfo = ConcurrentHashMap.newKeySet();

    public HackClientBlockerListener(RarUtils plugin, HackClientBlockerService service) {
        this.plugin = plugin;
        this.service = service;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onRegisterChannel(PlayerRegisterChannelEvent event) {
        if (!service.isEnabled()) {
            return;
        }
        Player player = event.getPlayer();
        if (service.canBypass(player)) {
            return;
        }
        scheduleEvaluation(player, 0);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        if (!service.isEnabled()) {
            return;
        }
        Player player = event.getPlayer();
        if (service.canBypass(player)) {
            return;
        }
        scheduleEvaluation(player, 0);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        UUID uuid = event.getPlayer().getUniqueId();
        BukkitTask task = pendingScans.remove(uuid);
        if (task != null) {
            task.cancel();
        }
        loggedClientInfo.remove(uuid);
    }

    /**
     * One evaluation chain per player: new triggers (join, each channel registration)
     * reset the pending scan instead of stacking parallel chains, so the scan runs once
     * after the client has gone quiet.
     */
    private void scheduleEvaluation(Player player, int pass) {
        UUID uuid = player.getUniqueId();
        long delay = pass == 0 ? service.brandDelayTicks() : service.channelRecheckDelayTicks();
        BukkitTask task = Bukkit.getScheduler().runTaskLater(plugin, () -> {
            pendingScans.remove(uuid);
            if (!player.isOnline() || !service.isEnabled() || service.canBypass(player)) {
                return;
            }
            boolean finalPass = pass + 1 >= service.maxDelayedPasses();
            String source = pass == 0 ? "join-check" : "channel-recheck-" + pass;
            service.checkPlayer(player, source, finalPass);
            if (!finalPass && service.needsChannelRecheck(player)) {
                scheduleEvaluation(player, pass + 1);
                return;
            }
            if (service.getConfig().getBoolean("log-client-info", true) && loggedClientInfo.add(uuid)) {
                plugin.getLogger().info("[HackClient] " + player.getName()
                        + " brand=" + player.getClientBrandName()
                        + " channels=" + player.getListeningPluginChannels());
            }
        }, delay);
        BukkitTask previous = pendingScans.put(uuid, task);
        if (previous != null) {
            previous.cancel();
        }
    }
}
