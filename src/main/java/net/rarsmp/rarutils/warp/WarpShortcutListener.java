package net.rarsmp.rarutils.warp;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.command.Command;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;

import java.util.Locale;
import java.util.Map;

public final class WarpShortcutListener implements Listener {

    private final RarUtils plugin;

    public WarpShortcutListener(RarUtils plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onCommand(PlayerCommandPreprocessEvent event) {
        WarpService warps = plugin.getWarpService();
        if (warps == null || plugin.getWarpTeleportService() == null) {
            return;
        }

        String message = event.getMessage().trim();
        if (!message.startsWith("/")) {
            return;
        }

        String withoutSlash = message.substring(1);
        int space = withoutSlash.indexOf(' ');
        if (space >= 0) {
            return;
        }

        String label = withoutSlash.toLowerCase(Locale.ROOT);
        if (warps.getWarp(label).isEmpty() || commandLabelTaken(label)) {
            return;
        }

        Player player = event.getPlayer();
        event.setCancelled(true);
        warps.getWarp(label).ifPresent(warp -> plugin.getWarpTeleportService().beginTeleport(player, warp));
    }

    public static boolean commandLabelTaken(String label) {
        Map<String, Command> known = org.bukkit.Bukkit.getServer().getCommandMap().getKnownCommands();
        String lower = label.toLowerCase(Locale.ROOT);
        return known.containsKey(lower) || known.containsKey("rarutils:" + lower);
    }
}
