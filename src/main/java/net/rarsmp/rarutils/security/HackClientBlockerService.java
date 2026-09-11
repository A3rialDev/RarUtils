package net.rarsmp.rarutils.security;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.TextDecoration;
import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.punish.BanScreen;
import net.rarsmp.rarutils.punish.PunishType;
import net.rarsmp.rarutils.punish.Punishment;
import net.rarsmp.rarutils.punish.PunishmentManager;
import net.rarsmp.rarutils.util.ConfigLoader;
import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class HackClientBlockerService {

    private static final UUID CONSOLE_UUID = UUID.fromString("00000000-0000-0000-0000-000000000000");

    private record BlockedSignature(String pattern, String displayName) {
    }

    private final RarUtils plugin;
    private final Set<UUID> pendingKick = ConcurrentHashMap.newKeySet();
    private final Set<UUID> warnedPlayers = ConcurrentHashMap.newKeySet();
    private final java.util.Map<UUID, Integer> banCounts = new ConcurrentHashMap<>();
    private final java.util.Map<UUID, String> bypassPlayers = new ConcurrentHashMap<>();

    private FileConfiguration config;
    private FileConfiguration warnData;
    private FileConfiguration bypassData;
    private List<BlockedSignature> blockedSignatures = List.of();
    private List<String> allowedBrandPrefixes = List.of();
    private List<String> blockedBrandPrefixes = List.of();
    private List<String> banDurations = List.of("12h");
    private boolean blockedBrandsEnabled = true;
    private String blockedBrandName = "Unauthorized client modifications";
    private boolean vanillaSpoofEnabled = true;
    private String vanillaSpoofName = "Unauthorized client modifications";
    private List<String> ignoredChannelPrefixes = List.of();
    private long channelRecheckDelayTicks = 40L;
    private int maxDelayedPasses = 3;

    public HackClientBlockerService(RarUtils plugin) {
        this.plugin = plugin;
        reload();
    }

    public void reload() {
        config = ConfigLoader.load(plugin, "utils/gameplay/hackclient.yml");
        loadWarnings();
        List<BlockedSignature> loaded = new ArrayList<>();
        for (Object raw : config.getMapList("blocked-signatures")) {
            if (!(raw instanceof java.util.Map<?, ?> map)) {
                continue;
            }
            Object pattern = map.get("pattern");
            Object name = map.get("name");
            if (pattern == null || name == null) {
                continue;
            }
            String patternText = pattern.toString().trim().toLowerCase(Locale.ROOT);
            String displayName = name.toString().trim();
            if (patternText.isEmpty() || displayName.isEmpty()) {
                continue;
            }
            loaded.add(new BlockedSignature(patternText, displayName));
        }
        blockedSignatures = List.copyOf(loaded);
        allowedBrandPrefixes = config.getStringList("allowed-brand-prefixes").stream()
                .map(value -> value.toLowerCase(Locale.ROOT))
                .filter(value -> !value.isBlank())
                .toList();
        blockedBrandsEnabled = config.getBoolean("blocked-brands.enabled", true);
        blockedBrandName = config.getString("blocked-brands.display-name",
                "Unauthorized client modifications");
        blockedBrandPrefixes = config.getStringList("blocked-brands.prefixes").stream()
                .map(value -> value.toLowerCase(Locale.ROOT))
                .filter(value -> !value.isBlank())
                .toList();
        List<String> ladder = config.getStringList("repeat-ban.durations").stream()
                .filter(value -> value != null && !value.isBlank())
                .toList();
        if (ladder.isEmpty()) {
            String legacy = config.getString("repeat-ban.duration", "12h");
            ladder = List.of(legacy == null || legacy.isBlank() ? "12h" : legacy);
        }
        banDurations = ladder;
        vanillaSpoofEnabled = config.getBoolean("vanilla-spoof.enabled", true);
        vanillaSpoofName = config.getString("vanilla-spoof.display-name",
                "Unauthorized client modifications");
        ignoredChannelPrefixes = config.getStringList("vanilla-spoof.ignored-channel-prefixes").stream()
                .map(value -> value.toLowerCase(Locale.ROOT))
                .filter(value -> !value.isBlank())
                .toList();
        channelRecheckDelayTicks = Math.max(5L, config.getLong("channel-recheck-delay-ticks", 40L));
        maxDelayedPasses = Math.max(1, config.getInt("max-delayed-passes", 3));
        loadBypass();
    }

    public FileConfiguration getConfig() {
        return config;
    }

    public boolean isEnabled() {
        return config.getBoolean("enabled", true);
    }

    public boolean canBypass(Player player) {
        return player.isOp()
                || player.hasPermission(config.getString("bypass-permission", "rarutils.hackclient.bypass"))
                || bypassPlayers.containsKey(player.getUniqueId());
    }

    public boolean isBypassListed(UUID uuid) {
        return bypassPlayers.containsKey(uuid);
    }

    public boolean addBypass(UUID uuid, String name) {
        if (bypassPlayers.putIfAbsent(uuid, name) != null) {
            return false;
        }
        bypassData.set(uuid.toString(), name);
        plugin.getYamlBlobStore().saveYamlAsync("hackclient-bypass", bypassData, "hackclient-bypass");
        return true;
    }

    public boolean removeBypass(UUID uuid) {
        if (bypassPlayers.remove(uuid) == null) {
            return false;
        }
        bypassData.set(uuid.toString(), null);
        plugin.getYamlBlobStore().saveYamlAsync("hackclient-bypass", bypassData, "hackclient-bypass");
        return true;
    }

    public java.util.Map<UUID, String> bypassEntries() {
        return java.util.Map.copyOf(bypassPlayers);
    }

    public long brandDelayTicks() {
        return Math.max(1L, config.getLong("brand-delay-ticks", 40L));
    }

    public long channelRecheckDelayTicks() {
        return channelRecheckDelayTicks;
    }

    public int maxDelayedPasses() {
        return maxDelayedPasses;
    }

    /**
     * Full client scan. Loader brands (fabric/forge) only count when the client has zero
     * legitimate mod channels — Meteor's fingerprint. Hard cheat signatures always flag.
     */
    public Optional<String> evaluate(Player player) {
        return evaluate(player, true);
    }

    public Optional<String> evaluate(Player player, boolean includeLoaderFingerprint) {
        if (!isEnabled() || player == null || !player.isOnline() || canBypass(player)) {
            return Optional.empty();
        }
        String brand = player.getClientBrandName();
        if (brand != null && !brand.isBlank()) {
            Optional<String> brandSignature = matchBlocked(brand.toLowerCase(Locale.ROOT));
            if (brandSignature.isPresent()) {
                return brandSignature;
            }
        }
        for (String channel : player.getListeningPluginChannels()) {
            if (channel == null || channel.isBlank()) {
                continue;
            }
            Optional<String> channelHit = matchBlocked(channel.toLowerCase(Locale.ROOT));
            if (channelHit.isPresent()) {
                return channelHit;
            }
        }
        if (!includeLoaderFingerprint) {
            return Optional.empty();
        }
        if (brand != null && blockedBrandsEnabled && matchesBlockedBrand(brand) && !isAllowedBrand(brand)) {
            if (countLegitChannels(player) == 0) {
                return Optional.of(blockedBrandName);
            }
        }
        if (vanillaSpoofEnabled && brand != null && isVanillaBrand(brand)) {
            for (String channel : player.getListeningPluginChannels()) {
                if (channel == null || isIgnoredChannel(channel)) {
                    continue;
                }
                Optional<String> channelHit = matchBlocked(channel.toLowerCase(Locale.ROOT));
                if (channelHit.isPresent()) {
                    return channelHit;
                }
            }
        }
        return Optional.empty();
    }

    /** True while a loader-brand client may still be registering mod channels. */
    public boolean needsChannelRecheck(Player player) {
        if (!isEnabled() || player == null || !player.isOnline() || canBypass(player)) {
            return false;
        }
        String brand = player.getClientBrandName();
        if (brand == null || isAllowedBrand(brand.toLowerCase(Locale.ROOT))) {
            return false;
        }
        if (!blockedBrandsEnabled || !matchesBlockedBrand(brand)) {
            return false;
        }
        return countLegitChannels(player) == 0;
    }

    public void checkPlayer(Player player, String source) {
        checkPlayer(player, source, true);
    }

    public void checkPlayer(Player player, String source, boolean includeLoaderFingerprint) {
        evaluate(player, includeLoaderFingerprint).ifPresent(detection -> handleDetection(player, detection, source));
    }

    public Optional<String> detectBrand(String brand) {
        if (brand == null || brand.isBlank()) {
            return Optional.empty();
        }
        return matchBlocked(brand.toLowerCase(Locale.ROOT));
    }

    public Optional<String> detectChannel(String channel) {
        if (channel == null || channel.isBlank()) {
            return Optional.empty();
        }
        return matchBlocked(channel.toLowerCase(Locale.ROOT));
    }

    public void checkBrandAndKick(Player player) {
        checkPlayer(player, "brand-check");
    }

    public void checkVanillaSpoofAndKick(Player player) {
        if (!isEnabled() || !vanillaSpoofEnabled || player == null || !player.isOnline() || canBypass(player)) {
            return;
        }
        evaluate(player).ifPresent(detection -> handleDetection(player, detection, "vanilla-spoof"));
    }

    public void checkChannelAndKick(Player player, String channel) {
        if (!isEnabled() || player == null || !player.isOnline() || canBypass(player)) {
            return;
        }
        checkPlayer(player, "channel:" + channel);
    }

    public Component buildWarningKickMessage(String detection, UUID uuid) {
        return buildKickMessage("warning", detection, nextBanDurationLabel(uuid));
    }

    public Component buildKickMessage(String detection) {
        return buildKickMessage("kick", detection, durationLabel(banDurations.get(0)));
    }

    /** Ban duration for the player's next repeat offense (escalates per prior ban). */
    private String nextBanDurationArg(UUID uuid) {
        int index = Math.min(banCounts.getOrDefault(uuid, 0), banDurations.size() - 1);
        return banDurations.get(index);
    }

    private String nextBanDurationLabel(UUID uuid) {
        return durationLabel(nextBanDurationArg(uuid));
    }

    private static String durationLabel(String durationArg) {
        long expiresAt = Punishment.parseDuration(durationArg);
        if (expiresAt <= 0) {
            return "Permanent";
        }
        return Punishment.formatDuration(Math.max(0, expiresAt - System.currentTimeMillis())).trim();
    }

    private Component buildKickMessage(String section, String detection, String duration) {
        String safeDetection = detection == null || detection.isBlank() ? "Unauthorized modifications" : detection;
        Component result = Component.empty();
        String title = config.getString(section + ".title", "&#FF5555&lMODIFICATIONS BLOCKED");
        result = result.append(TextUtil.parse(title)).append(Component.newline());
        for (String line : config.getStringList(section + ".lines")) {
            if (line == null) {
                continue;
            }
            String formatted = line
                    .replace("{detection}", safeDetection)
                    .replace("{duration}", duration);
            if (formatted.contains("discord.gg/rarsmp")) {
                result = result.append(discordLink()).append(Component.newline());
                continue;
            }
            result = result.append(TextUtil.parse(formatted)).append(Component.newline());
        }
        return result;
    }

    private void handleDetection(Player player, String detection, String source) {
        UUID uuid = player.getUniqueId();
        if (!pendingKick.add(uuid)) {
            return;
        }
        normalizeCycle(uuid);
        if (!config.getBoolean("repeat-ban.enabled", false)) {
            kickOnly(player, detection, uuid);
            return;
        }
        if (!hasWarning(uuid) && banCounts.getOrDefault(uuid, 0) == 0) {
            markWarned(uuid);
            plugin.getLogger().info("[HackClient] Warned " + player.getName() + " (" + detection + ", " + source + ")");
            Component kick = buildWarningKickMessage(detection, uuid);
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (player.isOnline()) {
                    player.kick(kick);
                }
                pendingKick.remove(uuid);
            });
            return;
        }
        handleRepeatOffense(player, detection, source);
    }

    private void kickOnly(Player player, String detection, UUID uuid) {
        plugin.getLogger().info("[HackClient] Kicked " + player.getName() + " (" + detection + ")");
        Component kick = buildKickMessage(detection);
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (player.isOnline()) {
                player.kick(kick);
            }
            pendingKick.remove(uuid);
        });
    }

    /** After an unban or expired ban, restart at warning — not between 1st warn and 2nd strike. */
    private void normalizeCycle(UUID uuid) {
        if (!hasWarning(uuid)) {
            return;
        }
        PunishmentManager manager = plugin.getPunishmentManager();
        if (manager != null && manager.getActiveBan(uuid) != null) {
            return;
        }
        if (banCounts.getOrDefault(uuid, 0) > 0) {
            resetCycle(uuid);
        }
    }

    private void resetCycle(UUID uuid) {
        if (!warnedPlayers.remove(uuid)) {
            if (banCounts.remove(uuid) == null) {
                return;
            }
        } else {
            banCounts.remove(uuid);
            warnData.set(uuid.toString(), null);
        }
        warnData.set("ban-counts." + uuid, null);
        plugin.getYamlBlobStore().saveYamlAsync("hackclient-warnings", warnData, "hackclient-warnings");
    }

    private void handleRepeatOffense(Player player, String detection, String source) {
        UUID uuid = player.getUniqueId();
        String durationArg = nextBanDurationArg(uuid);
        plugin.getLogger().info("[HackClient] Repeat offense — banning " + player.getName()
                + " for " + durationArg + " (" + detection + ", " + source + ")");

        String reasonTemplate = config.getString("repeat-ban.reason",
                "Cheating — unauthorized client modifications ({detection})");
        String reason = reasonTemplate.replace("{detection}", detection);
        String staffName = config.getString("repeat-ban.staff-name", "Security");
        long expiresAt = Punishment.parseDuration(durationArg);

        Component kick;
        if (config.getBoolean("repeat-ban.enabled", true)) {
            PunishmentManager manager = plugin.getPunishmentManager();
            if (manager != null) {
                Punishment ban = manager.issue(uuid, player.getName(), PunishType.BAN, reason,
                        CONSOLE_UUID, staffName, expiresAt, false);
                recordBan(uuid);
                kick = BanScreen.build(ban, plugin);
            } else {
                plugin.getLogger().warning("[HackClient] Punish system disabled — kicking without formal ban for "
                        + player.getName());
                kick = buildKickMessage(detection);
            }
        } else {
            kick = buildKickMessage(detection);
        }

        Component finalKick = kick;
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (player.isOnline()) {
                player.kick(finalKick);
            }
            pendingKick.remove(uuid);
        });
    }

    private void loadWarnings() {
        warnData = plugin.getYamlBlobStore().loadYaml("hackclient-warnings", "data/hackclient-warnings.yml");
        warnedPlayers.clear();
        banCounts.clear();
        for (String key : warnData.getKeys(false)) {
            try {
                warnedPlayers.add(UUID.fromString(key));
            } catch (IllegalArgumentException ignored) {
                // skip non-uuid keys (e.g. ban-counts section)
            }
        }
        var countsSection = warnData.getConfigurationSection("ban-counts");
        if (countsSection != null) {
            for (String key : countsSection.getKeys(false)) {
                try {
                    banCounts.put(UUID.fromString(key), countsSection.getInt(key, 0));
                } catch (IllegalArgumentException ignored) {
                    // skip invalid keys
                }
            }
        }
    }

    private void loadBypass() {
        bypassData = plugin.getYamlBlobStore().loadYaml("hackclient-bypass", "data/hackclient-bypass.yml");
        bypassPlayers.clear();
        for (String key : bypassData.getKeys(false)) {
            try {
                bypassPlayers.put(UUID.fromString(key), bypassData.getString(key, "?"));
            } catch (IllegalArgumentException ignored) {
                // skip invalid keys
            }
        }
    }

    private void recordBan(UUID uuid) {
        int next = banCounts.merge(uuid, 1, Integer::sum);
        warnData.set("ban-counts." + uuid, next);
        plugin.getYamlBlobStore().saveYamlAsync("hackclient-warnings", warnData, "hackclient-warnings");
    }

    private boolean hasWarning(UUID uuid) {
        return warnedPlayers.contains(uuid);
    }

    private void markWarned(UUID uuid) {
        if (warnedPlayers.add(uuid)) {
            warnData.set(uuid.toString(), System.currentTimeMillis());
            plugin.getYamlBlobStore().saveYamlAsync("hackclient-warnings", warnData, "hackclient-warnings");
        }
    }

    private Optional<String> matchBlocked(String value) {
        for (BlockedSignature signature : blockedSignatures) {
            if (value.contains(signature.pattern())) {
                return Optional.of(signature.displayName());
            }
        }
        return Optional.empty();
    }

    private boolean isAllowedBrand(String brand) {
        for (String prefix : allowedBrandPrefixes) {
            if (brand.equals(prefix) || brand.startsWith(prefix + ":") || brand.startsWith(prefix + "/")) {
                return true;
            }
        }
        return false;
    }

    private boolean matchesBlockedBrand(String brand) {
        if (isAllowedBrand(brand.toLowerCase(Locale.ROOT))) {
            return false;
        }
        String normalized = brand.toLowerCase(Locale.ROOT);
        for (String prefix : blockedBrandPrefixes) {
            if (normalized.equals(prefix) || normalized.startsWith(prefix + ":") || normalized.startsWith(prefix + "/")) {
                return true;
            }
        }
        return false;
    }

    private int countLegitChannels(Player player) {
        int count = 0;
        for (String channel : player.getListeningPluginChannels()) {
            if (channel != null && !isIgnoredChannel(channel)) {
                count++;
            }
        }
        return count;
    }

    private boolean isVanillaBrand(String brand) {
        String normalized = brand.toLowerCase(Locale.ROOT);
        return normalized.equals("vanilla") || normalized.startsWith("vanilla:");
    }

    private boolean isIgnoredChannel(String channel) {
        if (channel == null || channel.isBlank()) {
            return true;
        }
        String normalized = channel.toLowerCase(Locale.ROOT);
        for (String prefix : ignoredChannelPrefixes) {
            if (normalized.equals(prefix) || normalized.startsWith(prefix)) {
                return true;
            }
        }
        return false;
    }

    private static Component discordLink() {
        return TextUtil.parse("&#55AAFFNeed help? &#FFFFFFdiscord.gg/rarsmp")
                .clickEvent(ClickEvent.openUrl("https://discord.gg/rarsmp"))
                .hoverEvent(net.kyori.adventure.text.event.HoverEvent.showText(
                        TextUtil.parse("&#55AAFFClick to open Discord")))
                .decoration(TextDecoration.UNDERLINED, true);
    }
}
