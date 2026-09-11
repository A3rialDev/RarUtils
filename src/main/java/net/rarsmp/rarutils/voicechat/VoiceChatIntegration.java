package net.rarsmp.rarutils.voicechat;

import de.maxhenkel.voicechat.api.BukkitVoicechatService;
import net.rarsmp.rarutils.RarUtils;
import org.bukkit.Bukkit;

public final class VoiceChatIntegration {

    private final RarUtils plugin;
    private final VoiceChatModerationService moderationService;
    private final VoiceTosService tosService;
    private RarUtilsVoiceChatPlugin voiceChatPlugin;

    public VoiceChatIntegration(RarUtils plugin) {
        this.plugin = plugin;
        this.moderationService = new VoiceChatModerationService(plugin);
        this.tosService = new VoiceTosService(plugin);
    }

    public VoiceChatModerationService moderationService() {
        return moderationService;
    }

    public VoiceTosService tosService() {
        return tosService;
    }

    public void enable() {
        boolean moderation = plugin.getFeatureManager().isEnabled("voice-moderation")
                && plugin.getVoiceModerationConfig() != null
                && plugin.getVoiceModerationConfig().getBoolean("enabled", true);
        boolean tos = tosService.enabled();
        if (!moderation && !tos) {
            return;
        }
        if (!Bukkit.getPluginManager().isPluginEnabled("voicechat")) {
            if (moderation) {
                plugin.getLogger().warning("Voice moderation enabled but Simple Voice Chat is not installed.");
            }
            return;
        }
        BukkitVoicechatService service = Bukkit.getServer().getServicesManager().load(BukkitVoicechatService.class);
        if (service == null) {
            plugin.getLogger().warning("Simple Voice Chat API unavailable — BukkitVoicechatService missing.");
            return;
        }
        voiceChatPlugin = new RarUtilsVoiceChatPlugin(plugin, moderationService, tosService);
        service.registerPlugin(voiceChatPlugin);
        if (moderation) {
            Bukkit.getPluginManager().registerEvents(moderationService, plugin);
            plugin.getLogger().info("Simple Voice Chat AI moderation registered.");
        }
        if (tos) {
            Bukkit.getPluginManager().registerEvents(new VoiceTosListener(plugin, tosService), plugin);
            plugin.getLogger().info("Simple Voice Chat TOS acceptance registered.");
        }
    }

    public void disable() {
        if (voiceChatPlugin != null) {
            try {
                Bukkit.getServer().getServicesManager().unregister(voiceChatPlugin);
            } catch (Exception ignored) {
            }
            voiceChatPlugin = null;
        }
    }
}
