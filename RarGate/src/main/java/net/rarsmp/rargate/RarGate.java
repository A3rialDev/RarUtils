package net.rarsmp.rargate;

import com.google.inject.Inject;
import com.velocitypowered.api.event.Subscribe;
import com.velocitypowered.api.event.proxy.ProxyInitializeEvent;
import com.velocitypowered.api.event.proxy.ProxyShutdownEvent;
import com.velocitypowered.api.plugin.Plugin;
import com.velocitypowered.api.plugin.annotation.DataDirectory;
import com.velocitypowered.api.proxy.ProxyServer;
import net.rarsmp.rargate.feather.FeatherProxyBackgroundBridge;
import net.rarsmp.rargate.gate.ClientGateListener;
import net.rarsmp.rargate.gate.ClientGateService;
import net.rarsmp.rargate.gate.NetworkBanListener;
import net.rarsmp.rargate.gate.NetworkBanSyncService;
import net.rarsmp.rargate.gate.UnbanCommand;
import org.slf4j.Logger;

import java.nio.file.Path;

@Plugin(
        id = "rargate",
        name = "RarGate",
        version = "1.0.0",
        description = "Pre-join cheat client gate for RarSMP",
        authors = {"RarSMP"}
)
public final class RarGate {

    private final ProxyServer server;
    private final Logger logger;
    private final Path dataDirectory;
    private ClientGateService gateService;
    private NetworkBanSyncService banSyncService;
    private FeatherProxyBackgroundBridge featherBackgroundBridge;

    @Inject
    public RarGate(ProxyServer server, Logger logger, @DataDirectory Path dataDirectory) {
        this.server = server;
        this.logger = logger;
        this.dataDirectory = dataDirectory;
    }

    @Subscribe
    public void onProxyInitialize(ProxyInitializeEvent event) {
        gateService = new ClientGateService(this, dataDirectory);
        gateService.reload();
        featherBackgroundBridge = new FeatherProxyBackgroundBridge(this, server, logger, dataDirectory);
        featherBackgroundBridge.registerChannels();
        featherBackgroundBridge.reload();
        server.getEventManager().register(this, featherBackgroundBridge);
        server.getEventManager().register(this, new ClientGateListener(this, gateService));
        banSyncService = new NetworkBanSyncService(this, dataDirectory);
        banSyncService.reload();
        server.getEventManager().register(this, new NetworkBanListener(this, banSyncService));
        server.getCommandManager().register(
                server.getCommandManager().metaBuilder("unban").aliases("rarunban").plugin(this).build(),
                new UnbanCommand(server, gateService));
        logger.info("RarGate enabled — pre-join client screening active");
    }

    @Subscribe
    public void onProxyShutdown(ProxyShutdownEvent event) {
        if (gateService != null) {
            gateService.shutdown();
        }
        if (banSyncService != null) {
            banSyncService.shutdown();
        }
    }

    public ProxyServer getServer() {
        return server;
    }

    public Logger getLogger() {
        return logger;
    }

    public ClientGateService getGateService() {
        return gateService;
    }
}
