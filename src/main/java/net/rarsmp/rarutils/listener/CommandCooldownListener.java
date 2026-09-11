package net.rarsmp.rarutils.listener;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.service.CommandCooldownService;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerQuitEvent;

public final class CommandCooldownListener implements Listener {

    private final RarUtils plugin;

    public CommandCooldownListener(RarUtils plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onCommandPreprocess(PlayerCommandPreprocessEvent event) {
        CommandCooldownService cooldown = plugin.getCommandCooldownService();
        if (cooldown == null || !plugin.getFeatureManager().isEnabled("commandcooldown")) {
            return;
        }
        Player player = event.getPlayer();
        String base = cooldown.baseCommand(event.getMessage());
        if (!cooldown.isTracked(base)) {
            return;
        }
        cooldown.clearRecordedThisDispatch();
        if (!cooldown.checkCommand(player, base)) {
            event.setCancelled(true);
            return;
        }

        // Record after the command actually runs (MONITOR ran too early and caused false cooldowns).
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (!player.isOnline()) {
                return;
            }
            if (cooldown.consumeRecordedThisDispatch()) {
                return;
            }
            if (!cooldown.isEnabled() || cooldown.canBypass(player) || !cooldown.isTracked(base)) {
                return;
            }
            cooldown.record(player, base);
        });
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        CommandCooldownService cooldown = plugin.getCommandCooldownService();
        if (cooldown != null) {
            cooldown.clear(event.getPlayer());
            cooldown.clearRecordedThisDispatch();
        }
    }
}
