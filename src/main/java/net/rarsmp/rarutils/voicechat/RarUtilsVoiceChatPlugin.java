package net.rarsmp.rarutils.voicechat;

import de.maxhenkel.voicechat.api.VoicechatApi;
import de.maxhenkel.voicechat.api.VoicechatPlugin;
import de.maxhenkel.voicechat.api.VoicechatServerApi;
import de.maxhenkel.voicechat.api.events.EntitySoundPacketEvent;
import de.maxhenkel.voicechat.api.events.EventRegistration;
import de.maxhenkel.voicechat.api.events.LocationalSoundPacketEvent;
import de.maxhenkel.voicechat.api.events.MicrophonePacketEvent;
import de.maxhenkel.voicechat.api.events.PlayerConnectedEvent;
import de.maxhenkel.voicechat.api.events.StaticSoundPacketEvent;
import de.maxhenkel.voicechat.api.events.VoicechatServerStartedEvent;
import de.maxhenkel.voicechat.api.VoicechatConnection;
import de.maxhenkel.voicechat.api.opus.OpusDecoder;
import de.maxhenkel.voicechat.api.packets.MicrophonePacket;
import net.rarsmp.rarutils.RarUtils;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

public final class RarUtilsVoiceChatPlugin implements VoicechatPlugin {

    private final RarUtils plugin;
    private final VoiceChatModerationService moderationService;
    private final VoiceTosService tosService;

    public RarUtilsVoiceChatPlugin(RarUtils plugin, VoiceChatModerationService moderationService,
                                   VoiceTosService tosService) {
        this.plugin = plugin;
        this.moderationService = moderationService;
        this.tosService = tosService;
    }

    @Override
    public String getPluginId() {
        return "rarutils_voice_moderation";
    }

    @Override
    public void initialize(VoicechatApi api) {
    }

    @Override
    public void registerEvents(EventRegistration registration) {
        registration.registerEvent(VoicechatServerStartedEvent.class, event ->
                moderationService.bindApi(event.getVoicechat()));
        registration.registerEvent(PlayerConnectedEvent.class, this::onPlayerConnected);
        registration.registerEvent(MicrophonePacketEvent.class, this::onMicrophonePacket);
        if (tosService != null && tosService.enabled()) {
            registration.registerEvent(EntitySoundPacketEvent.class, this::onIncomingSoundPacket);
            registration.registerEvent(LocationalSoundPacketEvent.class, this::onIncomingSoundPacket);
            registration.registerEvent(StaticSoundPacketEvent.class, this::onIncomingSoundPacket);
        }
    }

    private void onIncomingSoundPacket(de.maxhenkel.voicechat.api.events.PacketEvent<?> event) {
        if (tosService == null || !tosService.enabled()) {
            return;
        }
        VoicechatConnection receiver = event.getReceiverConnection();
        if (receiver == null || receiver.getPlayer() == null) {
            return;
        }
        if (!(receiver.getPlayer().getPlayer() instanceof Player player)) {
            return;
        }
        if (tosService.mustAcceptBeforeVoice(player)) {
            event.cancel();
        }
    }

    private void onPlayerConnected(PlayerConnectedEvent event) {
        if (tosService == null || !tosService.enabled()) {
            return;
        }
        if (event.getConnection() == null || !event.getConnection().isInstalled()) {
            return;
        }
        if (event.getConnection().getPlayer() == null
                || !(event.getConnection().getPlayer().getPlayer() instanceof Player player)) {
            return;
        }
        Bukkit.getScheduler().runTask(plugin, () -> {
            tosService.onModDetected(player);
            if (tosService.mustAcceptBeforeVoice(player)) {
                moderationService.applyVoiceTosConnectionState(player, false);
            }
        });
    }

    private void onMicrophonePacket(MicrophonePacketEvent event) {
        if (!moderationService.enabled() && (tosService == null || !tosService.enabled())) {
            return;
        }
        if (event.getSenderConnection() == null) {
            return;
        }
        if (!(event.getSenderConnection().getPlayer().getPlayer() instanceof Player player)) {
            return;
        }
        if (moderationService.shouldBlockVoice(player)) {
            event.cancel();
            moderationService.onVoicePacketBlocked(player);
            return;
        }
        if (!moderationService.enabled()) {
            return;
        }
        VoicechatServerApi api = event.getVoicechat();
        MicrophonePacket packet = event.getPacket();
        if (api == null || packet == null) {
            return;
        }
        byte[] opus = packet.getOpusEncodedData();
        if (opus == null || opus.length == 0) {
            return;
        }
        OpusDecoder decoder = api.createDecoder();
        try {
            short[] pcm = decoder.decode(opus);
            moderationService.ingestAudio(player, pcm);
        } catch (Exception ignored) {
        } finally {
            try {
                decoder.close();
            } catch (Exception ignored) {
            }
        }
    }
}
