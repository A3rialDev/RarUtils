package net.rarsmp.rarutils.security;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.Bukkit;
import org.bukkit.command.ConsoleCommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.server.ServerCommandEvent;

import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Refreshes anti-freecam / obfuscation state when OP status changes to avoid chunk render desync.
 */
public final class SecurityOpStateListener implements Listener {

    private final RarUtils plugin;
    private final Map<UUID, Boolean> lastOpByPlayer = new ConcurrentHashMap<>();

    public SecurityOpStateListener(RarUtils plugin) {
        this.plugin = plugin;
        Bukkit.getScheduler().runTaskTimer(plugin, this::pollOpChanges, 20L, 20L);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        lastOpByPlayer.put(event.getPlayer().getUniqueId(), event.getPlayer().isOp());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        lastOpByPlayer.remove(event.getPlayer().getUniqueId());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlayerCommand(PlayerCommandPreprocessEvent event) {
        handleCommand(event.getMessage().startsWith("/") ? event.getMessage().substring(1) : event.getMessage());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onServerCommand(ServerCommandEvent event) {
        if (!(event.getSender() instanceof ConsoleCommandSender)) {
            return;
        }
        handleCommand(event.getCommand());
    }

    private void handleCommand(String raw) {
        if (raw == null || raw.isBlank()) {
            return;
        }
        String[] split = raw.trim().split("\\s+");
        if (split.length < 2) {
            return;
        }
        String base = split[0].toLowerCase(Locale.ROOT);
        if ("minecraft:op".equals(base) || "op".equals(base)
                || "minecraft:deop".equals(base) || "deop".equals(base)) {
            scheduleSecurityRefresh(split[1]);
        }
    }

    private void pollOpChanges() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            boolean op = player.isOp();
            Boolean previous = lastOpByPlayer.put(player.getUniqueId(), op);
            if (previous != null && previous.booleanValue() != op) {
                refreshSecurityState(player);
            }
        }
    }

    private void scheduleSecurityRefresh(String name) {
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            Player target = Bukkit.getPlayerExact(name);
            if (target == null || !target.isOnline()) {
                return;
            }
            lastOpByPlayer.put(target.getUniqueId(), target.isOp());
            refreshSecurityState(target);
        }, 2L);
    }

    private void refreshSecurityState(Player player) {
        if (player == null || !player.isOnline()) {
            return;
        }
        AntiFreecamService freecam = plugin.getAntiFreecamService();
        ObfuscationService obfuscation = plugin.getObfuscationService();
        boolean bypassesFreecam = SecurityUtil.bypasses(plugin, player);
        boolean bypassesObfuscation = SecurityUtil.bypassesObfuscation(plugin, player);

        if (freecam != null) {
            freecam.clearTrackedChunks(player);
            if (bypassesFreecam) {
                freecam.resetPlayerSettings(player);
            } else {
                freecam.applySecuritySettings(player);
                if (freecam.strictChunkLoadingEnabled()) {
                    freecam.unloadDistantChunks(player);
                    freecam.resyncChunksAround(player);
                }
            }
        }
        if (obfuscation != null) {
            if (bypassesObfuscation) {
                obfuscation.revealPlayer(player);
            } else {
                obfuscation.refreshLoadedChunks(player);
            }
        }
    }
}
