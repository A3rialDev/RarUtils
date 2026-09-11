package net.rarsmp.rargate.gate;

import com.velocitypowered.api.proxy.Player;
import com.velocitypowered.api.scheduler.ScheduledTask;
import net.kyori.adventure.text.Component;
import net.rarsmp.rargate.RarGate;
import net.rarsmp.rargate.util.TextUtil;
import org.yaml.snakeyaml.Yaml;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class ClientGateService {

    private record BlockedSignature(String pattern, String displayName) {
    }

    private record PlayerScan(
            UUID uuid,
            String brand,
            Set<String> channels,
            boolean removed,
            long firstSeenAt,
            int delayedPasses
    ) {
        PlayerScan withBrand(String newBrand) {
            return new PlayerScan(uuid, newBrand, channels, removed, firstSeenAt, delayedPasses);
        }

        PlayerScan withChannel(String channel) {
            Set<String> next = ConcurrentHashMap.newKeySet();
            next.addAll(channels);
            next.add(channel);
            return new PlayerScan(uuid, brand, next, removed, firstSeenAt, delayedPasses);
        }

        PlayerScan asRemoved() {
            return new PlayerScan(uuid, brand, channels, true, firstSeenAt, delayedPasses);
        }

        PlayerScan withDelayedPass() {
            return new PlayerScan(uuid, brand, channels, removed, firstSeenAt, delayedPasses + 1);
        }
    }

    private final RarGate plugin;
    private final Path dataDirectory;
    private final Path configPath;
    private final java.util.Map<UUID, PlayerScan> scans = new ConcurrentHashMap<>();
    private final Set<UUID> pendingKick = ConcurrentHashMap.newKeySet();
    private final java.util.Map<UUID, ScheduledTask> delayedChecks = new ConcurrentHashMap<>();

    private Map<String, Object> config = Map.of();
    private List<BlockedSignature> blockedSignatures = List.of();
    private List<String> blockedBrandPrefixes = List.of();
    private List<String> allowedBrandPrefixes = List.of();
    private List<String> gatedServers = List.of();
    private List<String> kickRouteServers = List.of();
    private List<String> ignoredChannelPrefixes = List.of();
    private long scanDelayMs = 1800L;
    private int maxDelayedPasses = 2;
    private boolean enabled = true;
    private boolean blockedBrandsEnabled = true;
    private boolean vanillaSpoofEnabled = true;
    private boolean forceDisconnectOnKick = true;
    private boolean logClientInfo = true;
    private String blockedBrandName = "Unauthorized client modifications";
    private String vanillaSpoofName = "Unauthorized client modifications";
    private String bypassPermission = "rargate.bypass";
    private GateEnforcementStore enforcement;
    private List<String> banDurations = List.of("12h");
    private boolean repeatBanEnabled = true;
    private String repeatBanReason = "Unauthorized client modifications ({detection})";

    public ClientGateService(RarGate plugin, Path dataDirectory) {
        this.plugin = plugin;
        this.dataDirectory = dataDirectory;
        this.configPath = dataDirectory.resolve("config.yml");
        this.enforcement = new GateEnforcementStore(dataDirectory);
    }

    @SuppressWarnings("unchecked")
    public void reload() {
        try {
            Files.createDirectories(dataDirectory);
            if (!Files.exists(configPath)) {
                try (InputStream in = getClass().getResourceAsStream("/config.yml")) {
                    if (in != null) {
                        Files.copy(in, configPath);
                    }
                }
            }
            try (InputStream in = Files.newInputStream(configPath)) {
                Object loaded = new Yaml().load(in);
                config = loaded instanceof Map<?, ?> map ? (Map<String, Object>) map : Map.of();
            }
        } catch (IOException e) {
            plugin.getLogger().error("Failed to load RarGate config", e);
            config = Map.of();
        }

        enabled = bool(config, "enabled", true);
        bypassPermission = str(config, "bypass-permission", "rargate.bypass");
        scanDelayMs = Math.max(50L, num(config, "scan-delay-ms", 1800L));
        maxDelayedPasses = Math.max(1, (int) num(config, "max-delayed-passes", 2L));
        logClientInfo = bool(config, "log-client-info", true);

        gatedServers = list(config, "gated-servers").stream()
                .map(value -> value.toString().toLowerCase(Locale.ROOT))
                .filter(value -> !value.isBlank())
                .toList();

        Map<String, Object> kickRouting = map(config, "kick-routing");
        forceDisconnectOnKick = bool(kickRouting, "force-disconnect", true);
        kickRouteServers = list(kickRouting, "servers").stream()
                .map(Object::toString)
                .map(value -> value.toLowerCase(Locale.ROOT))
                .filter(value -> !value.isBlank())
                .toList();

        List<BlockedSignature> loaded = new ArrayList<>();
        for (Object raw : list(config, "blocked-signatures")) {
            if (!(raw instanceof Map<?, ?> map)) {
                continue;
            }
            String pattern = str(map, "pattern", "");
            String name = str(map, "name", "");
            if (!pattern.isBlank() && !name.isBlank()) {
                loaded.add(new BlockedSignature(pattern.trim().toLowerCase(Locale.ROOT), name.trim()));
            }
        }
        blockedSignatures = List.copyOf(loaded);

        Map<String, Object> blockedBrands = map(config, "blocked-brands");
        blockedBrandsEnabled = bool(blockedBrands, "enabled", true);
        blockedBrandName = str(blockedBrands, "display-name", "Unauthorized client modifications");
        blockedBrandPrefixes = list(blockedBrands, "prefixes").stream()
                .map(Object::toString)
                .map(value -> value.toLowerCase(Locale.ROOT))
                .filter(value -> !value.isBlank())
                .toList();

        allowedBrandPrefixes = list(config, "allowed-brand-prefixes").stream()
                .map(Object::toString)
                .map(value -> value.toLowerCase(Locale.ROOT))
                .filter(value -> !value.isBlank())
                .toList();

        Map<String, Object> vanillaSpoof = map(config, "vanilla-spoof");
        vanillaSpoofEnabled = bool(vanillaSpoof, "enabled", true);
        vanillaSpoofName = str(vanillaSpoof, "display-name", "Unauthorized client modifications");
        ignoredChannelPrefixes = list(vanillaSpoof, "ignored-channel-prefixes").stream()
                .map(Object::toString)
                .map(value -> value.toLowerCase(Locale.ROOT))
                .filter(value -> !value.isBlank())
                .toList();

        Map<String, Object> repeatBan = map(config, "repeat-ban");
        repeatBanEnabled = bool(repeatBan, "enabled", true);
        repeatBanReason = str(repeatBan, "reason", "Unauthorized client modifications ({detection})");
        List<String> ladder = list(repeatBan, "durations").stream()
                .map(Object::toString)
                .filter(value -> !value.isBlank())
                .toList();
        banDurations = ladder.isEmpty() ? List.of("12h") : ladder;

        enforcement = new GateEnforcementStore(dataDirectory);
    }

    public void shutdown() {
        delayedChecks.values().forEach(ScheduledTask::cancel);
        delayedChecks.clear();
        scans.clear();
    }

    public boolean isEnabled() {
        return enabled;
    }

    public boolean canBypass(Player player) {
        return player.hasPermission(bypassPermission);
    }

    public boolean shouldGateServer(String serverName) {
        if (gatedServers.isEmpty()) {
            return true;
        }
        return gatedServers.contains(serverName.toLowerCase(Locale.ROOT));
    }

    public boolean forceDisconnectOnKick() {
        return forceDisconnectOnKick;
    }

    public boolean shouldRouteKickFromServer(String serverName) {
        if (kickRouteServers.isEmpty()) {
            return true;
        }
        return kickRouteServers.contains(serverName.toLowerCase(Locale.ROOT));
    }

    public Optional<Component> activeBanMessage(UUID uuid) {
        return enforcement.activeBan(uuid).map(this::buildBanScreen);
    }

    public void onBrand(Player player, String brand) {
        if (!isEnabled() || canBypass(player)) {
            return;
        }
        UUID uuid = player.getUniqueId();
        scans.compute(uuid, (id, existing) -> {
            long now = System.currentTimeMillis();
            PlayerScan scan = existing == null
                    ? new PlayerScan(id, brand, ConcurrentHashMap.newKeySet(), false, now, 0)
                    : existing.withBrand(brand);
            return scan;
        });
        // Only hard cheat signatures in the brand string (e.g. "meteor", "baritone") flag
        // immediately. Loader brands (fabric/forge) are judged in the delayed check, once the
        // client's mod channels have arrived, so legitimate modpacks aren't false-flagged.
        matchBlocked(brand.toLowerCase(Locale.ROOT))
                .ifPresent(detection -> handleDetection(player, detection, "brand:" + brand));
        scheduleDelayedCheck(player);
    }

    public void onChannels(Player player, List<String> channels) {
        if (!isEnabled() || canBypass(player)) {
            return;
        }
        UUID uuid = player.getUniqueId();
        for (String channel : channels) {
            if (channel == null || channel.isBlank()) {
                continue;
            }
            String normalized = channel.toLowerCase(Locale.ROOT);
            scans.compute(uuid, (id, existing) -> {
                long now = System.currentTimeMillis();
                PlayerScan scan = existing == null
                        ? new PlayerScan(id, null, ConcurrentHashMap.newKeySet(), false, now, 0)
                        : existing;
                return scan.withChannel(normalized);
            });
            matchBlocked(normalized).ifPresent(detection -> handleDetection(player, detection, "channel:" + channel));
        }
        scheduleDelayedCheck(player);
    }

    public void onDisconnect(Player player) {
        UUID uuid = player.getUniqueId();
        scans.remove(uuid);
        pendingKick.remove(uuid);
        ScheduledTask task = delayedChecks.remove(uuid);
        if (task != null) {
            task.cancel();
        }
    }

    public Optional<String> evaluate(Player player) {
        return evaluate(player, true);
    }

    /**
     * @param includeLoaderFingerprint when false, loader-brand / vanilla-spoof checks are skipped
     *                                 so mod channels can arrive before judging (pre-connect safety).
     */
    public Optional<String> evaluate(Player player, boolean includeLoaderFingerprint) {
        if (!isEnabled() || canBypass(player)) {
            return Optional.empty();
        }
        PlayerScan scan = scans.get(player.getUniqueId());
        if (scan == null || scan.removed()) {
            return Optional.empty();
        }
        String brand = scan.brand();
        Optional<String> signatureHit = matchBlocked(brand == null ? "" : brand.toLowerCase(Locale.ROOT));
        if (signatureHit.isPresent()) {
            return signatureHit;
        }
        for (String channel : scan.channels()) {
            Optional<String> channelHit = matchBlocked(channel);
            if (channelHit.isPresent()) {
                return channelHit;
            }
        }
        if (!includeLoaderFingerprint) {
            return Optional.empty();
        }
        if (blockedBrandsEnabled && brand != null && matchesBlockedBrand(brand) && !isAllowedBrand(brand)) {
            long legitChannels = scan.channels().stream().filter(c -> !isIgnoredChannel(c)).count();
            if (legitChannels == 0) {
                return Optional.of(blockedBrandName);
            }
        }
        if (vanillaSpoofEnabled && brand != null && isVanillaBrand(brand)) {
            for (String channel : scan.channels()) {
                if (isIgnoredChannel(channel)) {
                    continue;
                }
                Optional<String> channelHit = matchBlocked(channel);
                if (channelHit.isPresent()) {
                    return channelHit;
                }
            }
        }
        if (logClientInfo) {
            plugin.getLogger().info("[RarGate] {} brand={} channels={}",
                    player.getUsername(), brand, scan.channels());
        }
        return Optional.empty();
    }

    public boolean hasPendingLoaderScan(Player player) {
        PlayerScan scan = scans.get(player.getUniqueId());
        if (scan == null || scan.removed()) {
            return false;
        }
        String brand = scan.brand();
        if (brand == null || isAllowedBrand(brand)) {
            return false;
        }
        if (!blockedBrandsEnabled || !matchesBlockedBrand(brand)) {
            return false;
        }
        long legitChannels = scan.channels().stream().filter(c -> !isIgnoredChannel(c)).count();
        return legitChannels == 0 && scan.delayedPasses() < maxDelayedPasses;
    }

    public Component buildKickMessage(String detection) {
        return buildWarningMessage(detection);
    }

    private void disconnect(Player player, Component message) {
        UUID uuid = player.getUniqueId();
        scans.computeIfPresent(uuid, (id, scan) -> scan.asRemoved());
        player.disconnect(message);
    }

    public void handleDetectionPublic(Player player, String detection, String source) {
        handleDetection(player, detection, source);
    }

    private void disconnect(Player player, String detection, String source) {
        handleDetection(player, detection, source);
    }

    private void scheduleDelayedCheck(Player player) {
        UUID uuid = player.getUniqueId();
        ScheduledTask existing = delayedChecks.remove(uuid);
        if (existing != null) {
            existing.cancel();
        }
        ScheduledTask task = plugin.getServer().getScheduler()
                .buildTask(plugin, () -> runDelayedCheck(player))
                .delay(java.time.Duration.ofMillis(scanDelayMs))
                .schedule();
        delayedChecks.put(uuid, task);
    }

    private void runDelayedCheck(Player player) {
        delayedChecks.remove(player.getUniqueId());
        if (!player.isActive() || !isEnabled() || canBypass(player)) {
            return;
        }
        UUID uuid = player.getUniqueId();
        PlayerScan updated = scans.computeIfPresent(uuid, (id, scan) -> scan.withDelayedPass());
        // Loader-brand fingerprint only counts on the final pass, once the client has had the
        // full window to register its mod channels — earlier passes check hard signatures only.
        boolean finalPass = updated == null || updated.delayedPasses() >= maxDelayedPasses;
        Optional<String> detection = evaluate(player, finalPass);
        if (detection.isPresent()) {
            handleDetection(player, detection.get(), "delayed-check");
            return;
        }
        if (hasPendingLoaderScan(player)) {
            scheduleDelayedCheck(player);
        }
    }

    private void handleDetection(Player player, String detection, String source) {
        UUID uuid = player.getUniqueId();
        if (!pendingKick.add(uuid)) {
            return;
        }
        try {
            Optional<GateEnforcementStore.ActiveBan> existing = enforcement.activeBan(uuid);
            if (existing.isPresent()) {
                plugin.getLogger().info("[RarGate] Blocked {} — active ban ({})", player.getUsername(), detection);
                disconnect(player, buildBanScreen(existing.get()));
                return;
            }
            normalizeCycle(uuid);
            if (!repeatBanEnabled) {
                plugin.getLogger().info("[RarGate] Kicked {} ({}, {})", player.getUsername(), detection, source);
                disconnect(player, buildKickMessage(detection));
                return;
            }
            // First offense: warn instead of banning, so the player can remove the mod and rejoin.
            if (!enforcement.hasWarning(uuid) && enforcement.priorBanCount(uuid) == 0) {
                enforcement.markWarned(uuid);
                plugin.getLogger().info("[RarGate] Warned {} ({}, {})", player.getUsername(), detection, source);
                disconnect(player, buildWarningMessage(detection));
                return;
            }
            String durationArg = nextBanDurationArg(uuid);
            String durationLabel = GateDurationUtil.label(durationArg);
            long expiresAt = GateDurationUtil.parseDuration(durationArg);
            String reason = repeatBanReason.replace("{detection}", detection);
            if (!reason.toLowerCase(Locale.ROOT).contains("cheat")) {
                reason = "Cheating — " + reason;
            }
            GateEnforcementStore.ActiveBan ban = enforcement.recordBan(uuid, player.getUsername(), detection, reason, expiresAt);
            plugin.getLogger().info("[RarGate] Banned {} for {} ({}, {})",
                    player.getUsername(), durationArg, detection, source);
            disconnect(player, buildBanScreen(ban, durationLabel, reason));
        } finally {
            pendingKick.remove(uuid);
        }
    }

    public Component buildWarningMessage(String detection) {
        return buildSectionMessage(map(config, "warning"), detection, Map.of());
    }

    public Component buildBanScreen(GateEnforcementStore.ActiveBan ban) {
        String durationLabel = ban.expiresAt() < 0L ? "Permanent"
                : GateDurationUtil.formatDuration(Math.max(0L, ban.expiresAt() - System.currentTimeMillis()));
        return buildBanScreen(ban, durationLabel, ban.reason());
    }

    private Component buildBanScreen(GateEnforcementStore.ActiveBan ban, String durationLabel, String reason) {
        return buildSectionMessage(map(config, "ban"), ban.detection(), Map.of(
                "reason", reason,
                "duration", durationLabel,
                "status", ban.expiresAt() < 0L ? "You are banned" : "You are temporarily banned",
                "id", ban.id() == null ? "—" : ban.id()
        ));
    }

    /** Removes an active RarGate ban (and warning/offense history) for the given player. */
    public boolean unbanPlayer(UUID uuid) {
        return enforcement.resetCycle(uuid);
    }

    /** Finds an active ban by player name (case-insensitive) or ban id, e.g. "#AB12CD3". */
    public Optional<UUID> findBan(String query) {
        return enforcement.findBan(query);
    }

    private Component buildSectionMessage(Map<String, Object> section, String detection, Map<String, String> extra) {
        String safeDetection = detection == null || detection.isBlank()
                ? "Unauthorized modifications" : detection;
        Component result = Component.empty();
        String title = str(section, "title", "&#FF8C42&lRarSMP&#FFFFFF.com");
        result = result.append(TextUtil.parse(title)).append(Component.newline());
        for (Object lineObj : list(section, "lines")) {
            if (lineObj == null) {
                continue;
            }
            String line = lineObj.toString().replace("{detection}", safeDetection);
            for (Map.Entry<String, String> entry : extra.entrySet()) {
                line = line.replace("{" + entry.getKey() + "}", entry.getValue());
            }
            result = result.append(TextUtil.parse(line)).append(Component.newline());
        }
        return result;
    }

    private String nextBanDurationArg(UUID uuid) {
        int index = Math.min(enforcement.nextBanIndex(uuid), banDurations.size() - 1);
        return banDurations.get(index);
    }

    private void normalizeCycle(UUID uuid) {
        if (enforcement.activeBan(uuid).isPresent()) {
            return;
        }
        if (enforcement.hasWarning(uuid) && enforcement.priorBanCount(uuid) > 0) {
            enforcement.resetCycle(uuid);
        }
    }

    private Optional<String> evaluateBrand(String brand) {
        if (brand == null || brand.isBlank()) {
            return Optional.empty();
        }
        Optional<String> signature = matchBlocked(brand.toLowerCase(Locale.ROOT));
        if (signature.isPresent()) {
            return signature;
        }
        if (blockedBrandsEnabled && matchesBlockedBrand(brand)) {
            return Optional.of(blockedBrandName);
        }
        return Optional.empty();
    }

    private Optional<String> matchBlocked(String value) {
        if (value == null || value.isBlank()) {
            return Optional.empty();
        }
        String normalized = value.toLowerCase(Locale.ROOT);
        for (BlockedSignature signature : blockedSignatures) {
            if (normalized.contains(signature.pattern())) {
                return Optional.of(signature.displayName());
            }
        }
        return Optional.empty();
    }

    private boolean matchesBlockedBrand(String brand) {
        if (isAllowedBrand(brand)) {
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

    private boolean isAllowedBrand(String brand) {
        if (brand == null || brand.isBlank()) {
            return false;
        }
        String normalized = brand.toLowerCase(Locale.ROOT);
        for (String prefix : allowedBrandPrefixes) {
            if (normalized.equals(prefix) || normalized.startsWith(prefix + ":") || normalized.startsWith(prefix + "/")) {
                return true;
            }
        }
        return false;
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

    @SuppressWarnings("unchecked")
    private static Map<String, Object> map(Map<String, Object> root, String key) {
        Object value = root.get(key);
        return value instanceof Map<?, ?> map ? (Map<String, Object>) map : Map.of();
    }

    private static List<Object> list(Map<String, Object> root, String key) {
        Object value = root.get(key);
        return value instanceof List<?> list ? new ArrayList<>(list) : List.of();
    }

    private static String str(Map<?, ?> map, String key, String fallback) {
        Object value = map.get(key);
        return value == null ? fallback : value.toString();
    }

    private static boolean bool(Map<?, ?> map, String key, boolean fallback) {
        Object value = map.get(key);
        return value instanceof Boolean b ? b : fallback;
    }

    private static long num(Map<?, ?> map, String key, long fallback) {
        Object value = map.get(key);
        if (value instanceof Number number) {
            return number.longValue();
        }
        return fallback;
    }
}
