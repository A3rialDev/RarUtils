package net.rarsmp.rarutils.spoof;

import com.destroystokyo.paper.event.server.PaperServerListPingEvent;
import net.rarsmp.rarutils.RarUtils;
import org.bukkit.Bukkit;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

import java.util.List;

/** Adds online spoof bots to the multiplayer server list player count and hover sample. */
public final class SpoofServerListListener implements Listener {

    private final RarUtils plugin;

    public SpoofServerListListener(RarUtils plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onServerListPing(PaperServerListPingEvent event) {
        if (!plugin.getSpoofConfig().getBoolean("server-list.enabled", true)) {
            return;
        }
        SpoofPlayerService service = plugin.getSpoofPlayerService();
        if (service == null || !service.isSupported() || !service.isServerListEnabled()) {
            return;
        }
        List<SpoofPlayerService.SpoofPlayer> bots = service.list();
        if (bots.isEmpty()) {
            return;
        }

        int realPlayers = Bukkit.getOnlinePlayers().size();
        event.setNumPlayers(realPlayers + bots.size());
        event.setHidePlayers(false);

        int maxSample = Math.max(0, plugin.getSpoofConfig().getInt("server-list.max-sample", 12));
        List<PaperServerListPingEvent.ListedPlayerInfo> listed = event.getListedPlayers();
        for (SpoofPlayerService.SpoofPlayer bot : bots) {
            if (listed.size() >= maxSample) {
                break;
            }
            listed.add(new PaperServerListPingEvent.ListedPlayerInfo(bot.name(), bot.uuid()));
        }
    }
}
