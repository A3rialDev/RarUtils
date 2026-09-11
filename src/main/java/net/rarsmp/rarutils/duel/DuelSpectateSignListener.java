package net.rarsmp.rarutils.duel;

import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import net.rarsmp.rarutils.RarUtils;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.SignChangeEvent;
import org.bukkit.event.player.PlayerQuitEvent;

public final class DuelSpectateSignListener implements Listener {

    private final RarUtils plugin;

    public DuelSpectateSignListener(RarUtils plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onSignChange(SignChangeEvent event) {
        Player player = event.getPlayer();
        DuelSpectateSignService signService = plugin.getDuelSpectateSignService();
        if (signService == null || !signService.hasPending(player.getUniqueId())) {
            return;
        }
        if (!event.getBlock().getLocation().equals(
                plugin.getDuelSpectateSignService().pendingLocation(player.getUniqueId()))) {
            return;
        }

        String[] lines = new String[4];
        for (int i = 0; i < event.lines().size() && i < 4; i++) {
            lines[i] = PlainTextComponentSerializer.plainText().serialize(event.lines().get(i)).trim();
        }
        signService.handleSubmit(player, lines);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        if (plugin.getDuelSpectateSignService() != null) {
            plugin.getDuelSpectateSignService().cleanup(event.getPlayer());
        }
    }
}
