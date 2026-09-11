package net.rarsmp.rargate.gate;

import com.velocitypowered.api.event.Subscribe;
import com.velocitypowered.api.event.player.ServerPreConnectEvent;
import com.velocitypowered.api.proxy.Player;
import com.velocitypowered.api.proxy.server.RegisteredServer;
import net.rarsmp.rargate.RarGate;

public final class NetworkBanListener {

    private final RarGate plugin;
    private final NetworkBanSyncService service;

    public NetworkBanListener(RarGate plugin, NetworkBanSyncService service) {
        this.plugin = plugin;
        this.service = service;
    }

    @Subscribe
    public void onPreConnect(ServerPreConnectEvent event) {
        RegisteredServer target = event.getOriginalServer();
        if (target == null || !service.isSyncedServer(target.getServerInfo().getName())) {
            return;
        }
        Player player = event.getPlayer();
        service.activeBan(player.getUniqueId()).ifPresent(ban -> {
            plugin.getLogger().info("[BanSync] Blocked {} -> {} — banned on main ({})",
                    player.getUsername(), target.getServerInfo().getName(), ban.reason());
            event.setResult(ServerPreConnectEvent.ServerResult.denied());
            if (player.getCurrentServer().isPresent()) {
                player.sendMessage(service.buildScreen(ban));
            } else {
                player.disconnect(service.buildScreen(ban));
            }
        });
    }
}
