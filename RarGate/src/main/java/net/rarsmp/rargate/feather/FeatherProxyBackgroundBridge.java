package net.rarsmp.rargate.feather;

import com.velocitypowered.api.event.Subscribe;
import com.velocitypowered.api.event.connection.DisconnectEvent;
import com.velocitypowered.api.event.connection.PluginMessageEvent;
import com.velocitypowered.api.proxy.Player;
import com.velocitypowered.api.proxy.ProxyServer;
import com.velocitypowered.api.proxy.messages.ChannelIdentifier;
import com.velocitypowered.api.proxy.messages.MinecraftChannelIdentifier;
import net.digitalingot.feather.serverapi.messaging.Message;
import net.digitalingot.feather.serverapi.messaging.MessageDecoder;
import net.digitalingot.feather.serverapi.messaging.MessageEncoder;
import net.digitalingot.feather.serverapi.messaging.MessageFragmenter;
import net.digitalingot.feather.serverapi.messaging.ServerMessageHandler;
import net.digitalingot.feather.serverapi.messaging.messages.client.S2CHandshake;
import net.digitalingot.feather.serverapi.messaging.messages.client.S2CServerBackground;
import net.digitalingot.feather.serverapi.messaging.messages.server.C2SClientHello;
import net.digitalingot.feather.serverapi.messaging.messages.server.C2SHandshake;
import net.digitalingot.feather.serverapi.messaging.messages.server.C2SRequestServerBackground;
import net.rarsmp.rargate.RarGate;
import org.slf4j.Logger;
import org.yaml.snakeyaml.Yaml;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Serves Feather server-list backgrounds on the Velocity proxy.
 * Feather does not ship a working Velocity API, so RarGate handles the protocol here.
 */
public final class FeatherProxyBackgroundBridge {

    private static final ChannelIdentifier CHANNEL =
            MinecraftChannelIdentifier.create("feather", "client");
    private static final ChannelIdentifier CHANNEL_FRAG =
            MinecraftChannelIdentifier.create("feather", "client/frag");

    private static final int MAX_SINGLE_PACKET = 32766;

    private final RarGate plugin;
    private final ProxyServer server;
    private final Logger logger;
    private final Path dataDirectory;
    private final Map<UUID, HandshakeState> handshakes = new ConcurrentHashMap<>();
    private final Map<UUID, Session> sessions = new ConcurrentHashMap<>();

    private volatile byte[] backgroundBytes;
    private volatile byte[] backgroundHash;

    public FeatherProxyBackgroundBridge(RarGate plugin, ProxyServer server, Logger logger, Path dataDirectory) {
        this.plugin = plugin;
        this.server = server;
        this.logger = logger;
        this.dataDirectory = dataDirectory;
    }

    public void registerChannels() {
        server.getChannelRegistrar().register(CHANNEL, CHANNEL_FRAG);
    }

    public void reload() {
        handshakes.clear();
        ensureBackgroundFile();
        loadBackgroundBytes();
    }

    private void ensureBackgroundFile() {
        Path backgrounds = dataDirectory.resolve("backgrounds");
        Path target = backgrounds.resolve("server-background.png");
        try {
            Files.createDirectories(backgrounds);
            try (InputStream in = plugin.getClass().getClassLoader().getResourceAsStream("backgrounds/server-background.png")) {
                if (in != null) {
                    Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
                }
            }
        } catch (IOException ex) {
            logger.warn("Could not prepare proxy Feather background file", ex);
        }
    }

    private void loadBackgroundBytes() {
        Path file = dataDirectory.resolve("backgrounds").resolve("server-background.png");
        if (!Files.exists(file)) {
            backgroundBytes = null;
            backgroundHash = null;
            logger.warn("Proxy Feather background missing: {}", file);
            return;
        }
        try {
            ServerListBackgroundProcessor.Options options = loadBackgroundOptions();
            byte[] bytes = ServerListBackgroundProcessor.processToBytes(file, options);
            if (bytes.length > 512 * 1024) {
                logger.warn("Proxy Feather background exceeds 512KB ({} bytes)", bytes.length);
                return;
            }
            backgroundBytes = bytes;
            backgroundHash = sha1(bytes);
            logger.info("Proxy Feather background loaded ({} bytes, scale={}, brightness={})",
                    bytes.length, options.scaleMultiplier(), options.brightness());
        } catch (IOException ex) {
            logger.warn("Could not read proxy Feather background", ex);
        }
    }

    @SuppressWarnings("unchecked")
    private ServerListBackgroundProcessor.Options loadBackgroundOptions() {
        Path configPath = dataDirectory.resolve("config.yml");
        double scale = 1.0;
        double brightness = 0.90;
        if (Files.exists(configPath)) {
            try (InputStream in = Files.newInputStream(configPath)) {
                Object loaded = new Yaml().load(in);
                if (loaded instanceof Map<?, ?> root) {
                    Object section = root.get("server-list-background");
                    if (section instanceof Map<?, ?> bg) {
                        Object scaleValue = bg.get("scale-multiplier");
                        Object brightnessValue = bg.get("brightness");
                        if (scaleValue instanceof Number number) {
                            scale = number.doubleValue();
                        }
                        if (brightnessValue instanceof Number number) {
                            brightness = number.doubleValue();
                        }
                    }
                }
            } catch (IOException ex) {
                logger.warn("Could not read proxy background settings from config.yml", ex);
            }
        }
        return new ServerListBackgroundProcessor.Options(scale, brightness);
    }

    @Subscribe
    public void onDisconnect(DisconnectEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        handshakes.remove(id);
        sessions.remove(id);
    }

    @Subscribe
    public void onPluginMessage(PluginMessageEvent event) {
        if (backgroundBytes == null || backgroundHash == null) {
            return;
        }
        if (!CHANNEL.equals(event.getIdentifier())) {
            return;
        }
        if (!(event.getSource() instanceof Player player)) {
            return;
        }

        Message<ServerMessageHandler> message;
        try {
            message = MessageDecoder.SERVER_BOUND.decode(event.getData());
        } catch (Exception ex) {
            return;
        }

        UUID playerId = player.getUniqueId();
        Session session = sessions.get(playerId);
        if (session != null) {
            if (message instanceof C2SRequestServerBackground) {
                if (!session.backgroundSent) {
                    sendBackgroundData(player);
                    session.backgroundSent = true;
                }
                event.setResult(PluginMessageEvent.ForwardResult.handled());
            }
            return;
        }

        HandshakeState state = handshakes.getOrDefault(playerId, HandshakeState.EXPECTING_HANDSHAKE);
        if (state == HandshakeState.REJECTED) {
            return;
        }

        if (state == HandshakeState.EXPECTING_HANDSHAKE) {
            if (!(message instanceof C2SHandshake handshake)) {
                handshakes.put(playerId, HandshakeState.REJECTED);
                return;
            }
            handshakes.put(playerId, HandshakeState.EXPECTING_HELLO);
            sendMessage(player, new S2CHandshake());
            event.setResult(PluginMessageEvent.ForwardResult.handled());
            return;
        }

        if (state == HandshakeState.EXPECTING_HELLO && message instanceof C2SClientHello) {
            handshakes.remove(playerId);
            sessions.put(playerId, new Session());
            sendMessage(player, new S2CServerBackground(S2CServerBackground.Action.HASH, backgroundHash));
            event.setResult(PluginMessageEvent.ForwardResult.handled());
        }
    }

    private void sendBackgroundData(Player player) {
        sendMessage(player, new S2CServerBackground(S2CServerBackground.Action.DATA, backgroundBytes));
        logger.debug("Sent Feather background data to {}", player.getUsername());
    }

    private void sendMessage(Player player, Message<?> message) {
        byte[] encoded = MessageEncoder.CLIENT_BOUND.encode(message);
        if (encoded.length <= MAX_SINGLE_PACKET) {
            player.sendPluginMessage(CHANNEL, encoded);
            return;
        }
        List<byte[]> fragments = MessageFragmenter.CLIENT_BOUND.fragment(message);
        for (byte[] fragment : fragments) {
            player.sendPluginMessage(CHANNEL_FRAG, fragment);
        }
    }

    private static byte[] sha1(byte[] bytes) {
        try {
            return MessageDigest.getInstance("SHA-1").digest(bytes);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private enum HandshakeState {
        EXPECTING_HANDSHAKE,
        EXPECTING_HELLO,
        REJECTED
    }

    private static final class Session {
        private boolean backgroundSent;
    }
}
