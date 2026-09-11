package net.rarsmp.limbobar;

import com.google.inject.Inject;
import com.velocitypowered.api.event.Subscribe;
import com.velocitypowered.api.event.connection.DisconnectEvent;
import com.velocitypowered.api.event.player.KickedFromServerEvent;
import com.velocitypowered.api.event.player.ServerConnectedEvent;
import com.velocitypowered.api.event.player.ServerPreConnectEvent;
import com.velocitypowered.api.event.proxy.ProxyInitializeEvent;
import com.velocitypowered.api.plugin.Plugin;
import com.velocitypowered.api.plugin.annotation.DataDirectory;
import com.velocitypowered.api.proxy.ProxyServer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import org.slf4j.Logger;

import java.nio.file.Path;
import java.time.Duration;

@Plugin(id = "limbobar", name = "LimboBar", version = "1.1.0",
        description = "RarSMP limbo failover and waiting notice", authors = {"RarSMP"})
public class LimboBar {

    private static final String LIMBO_SERVER = "limbo";
    private static final Component NOTICE = Component.text(
            "The server is currently undergoing works. Please wait patiently and do not leave.",
            TextColor.color(0xFF0000));

    private final ProxyServer proxy;
    private final Logger logger;
    private final LimboFailoverService failover;

    @Inject
    public LimboBar(ProxyServer proxy, Logger logger, @DataDirectory Path dataDirectory) {
        this.proxy = proxy;
        this.logger = logger;
        this.failover = new LimboFailoverService(proxy, logger, dataDirectory);
    }

    @Subscribe
    public void onProxyInitialize(ProxyInitializeEvent event) {
        failover.reload();
        proxy.getScheduler().buildTask(this, this::broadcastNotice)
                .repeat(Duration.ofSeconds(2))
                .schedule();
        proxy.getScheduler().buildTask(this, failover::pollReturns)
                .repeat(Duration.ofSeconds(1))
                .schedule();
        logger.info("[LimboBar] Limbo failover enabled");
    }

    @Subscribe
    public void onPreConnect(ServerPreConnectEvent event) {
        failover.handlePreConnect(event);
    }

    @Subscribe(order = com.velocitypowered.api.event.PostOrder.LAST)
    public void onKickedFromServer(KickedFromServerEvent event) {
        failover.handleKickedFromServer(event);
    }

    @Subscribe
    public void onServerConnected(ServerConnectedEvent event) {
        String serverName = event.getServer().getServerInfo().getName();
        if (serverName.equalsIgnoreCase(LIMBO_SERVER)) {
            event.getPlayer().sendActionBar(NOTICE);
        }
        failover.handleServerConnected(
                event.getPlayer(),
                serverName.toLowerCase(),
                event.getPreviousServer());
    }

    @Subscribe
    public void onDisconnect(DisconnectEvent event) {
        failover.handleDisconnect(event.getPlayer());
    }

    private void broadcastNotice() {
        proxy.getServer(LIMBO_SERVER).ifPresent(server ->
                server.getPlayersConnected().forEach(player -> player.sendActionBar(NOTICE)));
    }
}
