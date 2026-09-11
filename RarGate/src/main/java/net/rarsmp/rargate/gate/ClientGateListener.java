package net.rarsmp.rargate.gate;

import com.velocitypowered.api.event.Subscribe;
import com.velocitypowered.api.event.connection.LoginEvent;
import com.velocitypowered.api.event.connection.DisconnectEvent;
import com.velocitypowered.api.event.player.KickedFromServerEvent;
import com.velocitypowered.api.event.player.PlayerChannelRegisterEvent;
import com.velocitypowered.api.event.player.PlayerClientBrandEvent;
import com.velocitypowered.api.event.player.ServerPreConnectEvent;
import com.velocitypowered.api.proxy.Player;
import com.velocitypowered.api.proxy.messages.ChannelIdentifier;
import com.velocitypowered.api.proxy.server.RegisteredServer;
import net.kyori.adventure.text.Component;
import net.rarsmp.rargate.RarGate;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class ClientGateListener {

    private final RarGate plugin;
    private final ClientGateService service;

    public ClientGateListener(RarGate plugin, ClientGateService service) {
        this.plugin = plugin;
        this.service = service;
    }

    @Subscribe
    public void onClientBrand(PlayerClientBrandEvent event) {
        if (!service.isEnabled()) {
            return;
        }
        service.onBrand(event.getPlayer(), event.getBrand());
    }

    @Subscribe
    public void onChannelRegister(PlayerChannelRegisterEvent event) {
        if (!service.isEnabled()) {
            return;
        }
        List<String> channels = new ArrayList<>();
        for (ChannelIdentifier identifier : event.getChannels()) {
            channels.add(identifier.getId());
        }
        service.onChannels(event.getPlayer(), channels);
    }

    @Subscribe
    public void onLogin(LoginEvent event) {
        if (!service.isEnabled()) {
            return;
        }
        Player player = event.getPlayer();
        if (service.canBypass(player)) {
            return;
        }
        service.activeBanMessage(player.getUniqueId()).ifPresent(message -> {
            plugin.getLogger().info("[RarGate] Denied login for {} — active ban", player.getUsername());
            event.setResult(LoginEvent.ComponentResult.denied(message));
        });
    }

    @Subscribe
    public void onPreConnect(ServerPreConnectEvent event) {
        if (!service.isEnabled()) {
            return;
        }
        Player player = event.getPlayer();
        if (service.canBypass(player)) {
            return;
        }
        RegisteredServer target = event.getOriginalServer();
        if (target == null || !service.shouldGateServer(target.getServerInfo().getName())) {
            return;
        }
        Optional<Component> banMessage = service.activeBanMessage(player.getUniqueId());
        if (banMessage.isPresent()) {
            player.disconnect(banMessage.get());
            return;
        }
        service.evaluate(player, false).ifPresent(detection -> {
            plugin.getLogger().info("[RarGate] Pre-connect block {} -> {} ({})",
                    player.getUsername(), target.getServerInfo().getName(), detection);
            service.handleDetectionPublic(player, detection, "pre-connect");
        });
        if (!service.hasPendingLoaderScan(player)) {
            return;
        }
        plugin.getLogger().info("[RarGate] Waiting for mod channels before gating {} -> {}",
                player.getUsername(), target.getServerInfo().getName());
    }

    @Subscribe
    public void onKickedFromServer(KickedFromServerEvent event) {
        if (!service.isEnabled() || !service.forceDisconnectOnKick()) {
            return;
        }
        String serverName = event.getServer().getServerInfo().getName();
        if (!service.shouldRouteKickFromServer(serverName)) {
            return;
        }
        Component reason = event.getServerKickReason()
                .orElse(Component.text("Disconnected"));
        plugin.getLogger().info("[RarGate] Kick -> server list for {} (from {}, duringConnect={})",
                event.getPlayer().getUsername(), serverName, event.kickedDuringServerConnect());
        event.setResult(KickedFromServerEvent.DisconnectPlayer.create(reason));
    }

    @Subscribe
    public void onDisconnect(DisconnectEvent event) {
        if (event.getPlayer() instanceof Player player) {
            service.onDisconnect(player);
        }
    }
}
