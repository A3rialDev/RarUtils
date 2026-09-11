package net.rarsmp.rarutils.voicechat;

import net.kyori.adventure.text.Component;
import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.language.LanguageRenderContext;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.SoundUtil;
import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class VoiceTosService {

    private final RarUtils plugin;
    private final VoiceTosGuiService guiService;
    private FileConfiguration storage;
    private final Set<UUID> pendingPrompt = ConcurrentHashMap.newKeySet();
    private final Set<UUID> skipCloseReopen = ConcurrentHashMap.newKeySet();
    private final Map<UUID, Long> reopenScheduledAt = new ConcurrentHashMap<>();

    private final Set<UUID> firstGuiOpenSoundPlayed = ConcurrentHashMap.newKeySet();

    public VoiceTosService(RarUtils plugin) {
        this.plugin = plugin;
        this.guiService = new VoiceTosGuiService(plugin);
        load();
    }

    public void load() {
        storage = plugin.getYamlBlobStore().loadYaml("voice-tos", "voice-tos-acceptance.yml");
    }

    private void saveAsync() {
        plugin.getYamlBlobStore().saveYamlAsync("voice-tos", storage, "voice-tos");
    }

    public boolean enabled() {
        FileConfiguration config = plugin.getVoiceModerationConfig();
        return config != null && config.getBoolean("tos.enabled", true);
    }

    public boolean mustAcceptBeforeVoice(Player player) {
        if (!enabled() || player == null) {
            return false;
        }
        return !hasAccepted(player.getUniqueId());
    }

    public boolean hasAccepted(UUID playerId) {
        int version = currentVersion();
        return storage.getInt("accepted." + playerId + ".version", 0) >= version;
    }

    public boolean hasDeclined(UUID playerId) {
        int version = currentVersion();
        return storage.getInt("declined." + playerId + ".version", 0) >= version;
    }

    public void accept(Player player) {
        if (player == null) {
            return;
        }
        UUID id = player.getUniqueId();
        skipCloseReopen.add(id);
        storage.set("accepted." + id + ".version", currentVersion());
        storage.set("accepted." + id + ".at", System.currentTimeMillis());
        storage.set("accepted." + id + ".name", player.getName());
        storage.set("declined." + id, null);
        saveAsync();
        pendingPrompt.remove(id);
        reopenScheduledAt.remove(id);
        FileConfiguration config = plugin.getVoiceModerationConfig();
        MessageUtil.sendFeature(player, config, "tos-accepted");
        SoundUtil.play(player, config, "tos-accept");
        applyVoiceConnection(player, true);
        Bukkit.getScheduler().runTaskLater(plugin, () -> skipCloseReopen.remove(id), 5L);
    }

    public void decline(Player player) {
        if (player == null) {
            return;
        }
        UUID id = player.getUniqueId();
        skipCloseReopen.add(id);
        pendingPrompt.remove(id);
        reopenScheduledAt.remove(id);
        storage.set("declined." + id + ".version", currentVersion());
        storage.set("declined." + id + ".at", System.currentTimeMillis());
        storage.set("declined." + id + ".name", player.getName());
        storage.set("accepted." + id, null);
        saveAsync();
        player.sendActionBar(Component.empty());
        FileConfiguration config = plugin.getVoiceModerationConfig();
        sendDeclinedChat(player, config);
        if (plugin.getMuteEnforcementService() != null) {
            plugin.getMuteEnforcementService().markVoiceTalkFeedback(player);
        }
        applyVoiceConnection(player, false);
        Bukkit.getScheduler().runTaskLater(plugin, () -> skipCloseReopen.remove(id), 5L);
    }

    public void onModDetected(Player player) {
        if (!enabled() || player == null || !player.isOnline()) {
            return;
        }
        if (hasAccepted(player.getUniqueId()) || hasDeclined(player.getUniqueId())) {
            return;
        }
        schedulePrompt(player, promptDelayTicks());
    }

    public void notifyVoiceBlocked(Player player) {
        if (player == null || !mustAcceptBeforeVoice(player)) {
            return;
        }
        if (hasDeclined(player.getUniqueId())) {
            notifyDeclinedTalkBlocked(player);
            return;
        }
        if (plugin.getMuteEnforcementService() != null) {
            plugin.getMuteEnforcementService().notifyVoiceBlockThrottled(
                    player, plugin.getVoiceModerationConfig(), "tos-voice-blocked",
                    plugin.getMuteEnforcementService().voiceFeedbackCooldownMs());
        }
    }

    private void notifyDeclinedTalkBlocked(Player player) {
        FileConfiguration config = plugin.getVoiceModerationConfig();
        if (plugin.getMuteEnforcementService() == null) {
            return;
        }
        long cooldownMs = declinedFeedbackCooldownMs();
        plugin.getMuteEnforcementService().notifyVoiceBlockThrottled(
                player, config, "tos-declined-talk", cooldownMs);
    }

    private void sendDeclinedChat(Player player, FileConfiguration config) {
        if (plugin.getMuteEnforcementService() != null) {
            plugin.getMuteEnforcementService().showVoiceBlockChat(player, config, "tos-declined-chat");
        }
    }

    public void openTermsGui(Player player) {
        if (player == null || !player.isOnline()) {
            return;
        }
        pendingPrompt.remove(player.getUniqueId());
        guiService.open(player);
        pendingPrompt.add(player.getUniqueId());
    }

    public void openPrompt(Player player) {
        if (player == null || !player.isOnline() || hasAccepted(player.getUniqueId())) {
            return;
        }
        if (player.getOpenInventory().getTopInventory().getHolder() instanceof VoiceTosHolder) {
            pendingPrompt.add(player.getUniqueId());
            return;
        }
        if (!pendingPrompt.add(player.getUniqueId())) {
            return;
        }
        guiService.open(player);
    }

    public void clearPending(UUID playerId) {
        pendingPrompt.remove(playerId);
    }

    public void markClosingForChoice(UUID playerId) {
        skipCloseReopen.add(playerId);
    }

    public boolean shouldSkipCloseReopen(UUID playerId) {
        return skipCloseReopen.contains(playerId);
    }

    public void handleClosedWithoutChoice(Player player) {
        if (player == null || skipCloseReopen.contains(player.getUniqueId())) {
            return;
        }
        if (hasAccepted(player.getUniqueId()) || hasDeclined(player.getUniqueId())) {
            clearPending(player.getUniqueId());
            return;
        }
        clearPending(player.getUniqueId());
        schedulePrompt(player, reopenDelayTicks());
    }

    private void applyVoiceConnection(Player player, boolean allowed) {
        if (plugin.getVoiceChatIntegration() == null) {
            return;
        }
        plugin.getVoiceChatIntegration().moderationService().applyVoiceTosConnectionState(player, allowed);
    }

    private void schedulePrompt(Player player, long delayTicks) {
        if (player == null || hasAccepted(player.getUniqueId())) {
            return;
        }
        UUID id = player.getUniqueId();
        long now = System.currentTimeMillis();
        Long scheduled = reopenScheduledAt.get(id);
        if (scheduled != null && now - scheduled < 1500L) {
            return;
        }
        reopenScheduledAt.put(id, now);
        pendingPrompt.remove(id);
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (player.isOnline() && mustAcceptBeforeVoice(player)) {
                openPrompt(player);
            }
        }, Math.max(20L, delayTicks));
    }

    private int currentVersion() {
        FileConfiguration config = plugin.getVoiceModerationConfig();
        return config == null ? 1 : config.getInt("tos.version", 1);
    }

    private long promptDelayTicks() {
        FileConfiguration config = plugin.getVoiceModerationConfig();
        return config == null ? 40L : Math.max(1L, config.getLong("tos.prompt-delay-ticks", 40L));
    }

    private long declinedFeedbackCooldownMs() {
        FileConfiguration config = plugin.getVoiceModerationConfig();
        if (config == null) {
            return 30_000L;
        }
        return Math.max(1000L, config.getLong("tos.declined-feedback-cooldown-ms", 30_000L));
    }

    private long reopenDelayTicks() {
        FileConfiguration config = plugin.getVoiceModerationConfig();
        return config == null ? 100L : Math.max(20L, config.getLong("tos.reopen-on-decline-ticks", 100L));
    }

    public int confirmSlot() {
        return plugin.getVoiceModerationConfig().getInt("tos.gui.confirm-slot", 15);
    }

    public int declineSlot() {
        return plugin.getVoiceModerationConfig().getInt("tos.gui.decline-slot", 11);
    }

    private final class VoiceTosGuiService {

        private VoiceTosGuiService(RarUtils plugin) {
            this.plugin = plugin;
        }

        private final RarUtils plugin;

        void open(Player player) {
            LanguageRenderContext.withViewer(player, () -> openLocalized(player));
        }

        private void openLocalized(Player player) {
            if (VoiceTosService.this.firstGuiOpenSoundPlayed.add(player.getUniqueId())) {
                SoundUtil.play(player, plugin.getVoiceModerationConfig(), "gui-open");
            }
            FileConfiguration config = plugin.getVoiceModerationConfig();
            ConfigurationSection gui = config.getConfigurationSection("tos.gui");
            int size = gui != null ? gui.getInt("size", 27) : 27;
            String title = gui != null ? gui.getString("title", "&8Voice Chat Terms") : "&8Voice Chat Terms";

            VoiceTosHolder holder = new VoiceTosHolder();
            Inventory inventory = Bukkit.createInventory(holder, size, TextUtil.parseGuiTitle(title));
            holder.bind(inventory);

            int infoSlot = gui != null ? gui.getInt("info-slot", 13) : 13;
            int confirmSlot = gui != null ? gui.getInt("confirm-slot", 15) : 15;
            int declineSlot = gui != null ? gui.getInt("decline-slot", 11) : 11;

            inventory.setItem(infoSlot, itemFromSection(gui != null ? gui.getConfigurationSection("info") : null,
                    Material.JUKEBOX, "&f&lVoice Chat Terms"));
            inventory.setItem(confirmSlot, itemFromSection(gui != null ? gui.getConfigurationSection("confirm") : null,
                    Material.LIME_STAINED_GLASS_PANE, TextUtil.GUI_CONFIRM_COLOR + "&lAccept"));
            inventory.setItem(declineSlot, itemFromSection(gui != null ? gui.getConfigurationSection("decline") : null,
                    Material.RED_STAINED_GLASS_PANE, "&#FF0000&lDecline"));

            player.openInventory(inventory);
        }

        private ItemStack itemFromSection(ConfigurationSection section, Material fallback, String fallbackName) {
            Material material = fallback;
            String name = fallbackName;
            List<String> lore = List.of();
            if (section != null) {
                Material parsed = Material.matchMaterial(section.getString("material", fallback.name()));
                if (parsed != null) {
                    material = parsed;
                }
                name = section.getString("name", fallbackName);
                lore = section.getStringList("lore");
            }
            ItemStack stack = new ItemStack(material);
            ItemMeta meta = stack.getItemMeta();
            if (meta == null) {
                return stack;
            }
            meta.displayName(TextUtil.parseGuiItemName(name));
            if (!lore.isEmpty()) {
                meta.lore(TextUtil.parseGuiLoreList(lore));
            }
            stack.setItemMeta(meta);
            return stack;
        }
    }
}
