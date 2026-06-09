package net.rarsmp.rarutils.listener;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.service.CommandCooldownService;
import net.rarsmp.rarutils.util.MessageDelivery;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.SoundUtil;
import org.bukkit.configuration.file.FileConfiguration;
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

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onCommandPreprocess(PlayerCommandPreprocessEvent event) {
        CommandCooldownService service = plugin.getCommandCooldownService();
        if (!service.isEnabled()) {
            return;
        }

        Player player = event.getPlayer();
        if (service.canBypass(player)) {
            return;
        }

        String base = service.baseCommand(event.getMessage());
        if (!service.isTracked(base)) {
            return;
        }

        double remaining = service.remainingSeconds(player, base);
        if (remaining > 0.0) {
            event.setCancelled(true);
            sendCooldownMessage(player, service, remaining);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onCommandPreprocessRecord(PlayerCommandPreprocessEvent event) {
        CommandCooldownService service = plugin.getCommandCooldownService();
        if (!service.isEnabled()) {
            return;
        }

        Player player = event.getPlayer();
        if (service.canBypass(player)) {
            return;
        }

        String base = service.baseCommand(event.getMessage());
        if (!service.isTracked(base)) {
            return;
        }

        service.record(player, base);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        if (plugin.getCommandCooldownService() != null) {
            plugin.getCommandCooldownService().clear(event.getPlayer());
        }
    }

    private void sendCooldownMessage(Player player, CommandCooldownService service, double remaining) {
        FileConfiguration config = service.getConfig();
        String prefix = config.getString("prefix", "&#aa0e0e&lERROR &#888888▶");
        String body = config.getString("message", "{prefix} &cPlease wait {time} before using this again")
                .replace("{time}", service.formatRemaining(remaining));
        MessageDelivery delivery = MessageDelivery.fromConfig(config.getString("delivery", "BOTH"));
        MessageUtil.sendPrefixed(player, prefix, body, delivery);
        SoundUtil.play(player, config, "sound");
    }
}
