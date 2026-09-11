package net.rarsmp.rarutils.service;

import net.rarsmp.rarutils.chatfilter.CapsNormalizeResult;
import net.rarsmp.rarutils.chatfilter.ChatViolation;
import net.rarsmp.rarutils.chatfilter.ChatViolationFilter;
import net.rarsmp.rarutils.chatfilter.ChatViolationSort;
import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.MessageDelivery;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.SoundUtil;
import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.regex.Pattern;

public final class ChatFilterService {

    private final RarUtils plugin;
    private final Map<UUID, Long> warningCooldowns = new ConcurrentHashMap<>();
    private final Map<UUID, Long> chatCooldowns = new ConcurrentHashMap<>();
    private final Map<UUID, Long> spamWarningCooldowns = new ConcurrentHashMap<>();
    private final Map<UUID, Long> capsWarningIssuedAt = new ConcurrentHashMap<>();
    private final Map<UUID, String> lastNormalizedMessages = new ConcurrentHashMap<>();
    private final List<ChatViolation> violations = new ArrayList<>();
    private int nextId = 1;
    private List<String> blockedWords = List.of();
    private List<Pattern> blockedPatterns = List.of();
    private List<String> allowedLinks = List.of();
    private Pattern domainLinkPattern;
    private Pattern discordInvitePattern;
    private Pattern livePromotionPattern;

    public ChatFilterService(RarUtils plugin) {
        this.plugin = plugin;
        reload();
        loadStorage();
    }

    public void reload() {
        FileConfiguration config = plugin.getChatFilterConfig();
        blockedWords = config.getStringList("blocked-words").stream()
                .map(word -> word.toLowerCase(Locale.ROOT))
                .filter(word -> !word.isBlank())
                .toList();
        blockedPatterns = blockedWords.stream()
                .map(ChatFilterService::buildBypassPattern)
                .toList();
        allowedLinks = config.getStringList("link-blocker.allowed").stream()
                .map(link -> link.toLowerCase(Locale.ROOT).trim())
                .filter(link -> !link.isBlank())
                .toList();
        domainLinkPattern = Pattern.compile(
                "(?i)(?:https?://)?(?:www\\.)?[a-z0-9][-a-z0-9]*(?:\\.[a-z0-9][-a-z0-9]*)+(?:/[^\\s]*)?");
        discordInvitePattern = Pattern.compile("(?i)(?:discord\\.gg|discord\\.com/invite)/[a-z0-9-]+");
        livePromotionPattern = Pattern.compile("(?i)\\blive\\s+on\\s+\\S+");
    }

    public void loadStorage() {
        violations.clear();
        nextId = 1;
        YamlConfiguration yaml = plugin.getYamlBlobStore().loadYaml("chat-violations", "chat-violations.yml");
        if (!yaml.isList("records") && yaml.getInt("next-id", 1) == 1) {
            return;
        }
        nextId = yaml.getInt("next-id", 1);
        for (Map<?, ?> raw : yaml.getMapList("records")) {
            ChatViolation violation = fromMap(raw);
            if (violation != null) {
                violations.add(violation);
            }
        }
        violations.sort(Comparator.comparingLong(ChatViolation::timestamp).reversed());
    }

    public void saveStorageAsync() {
        plugin.getAsyncExecutor().debouncedSave("chat-violations", this::saveStorage);
    }

    private void saveStorage() {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("next-id", nextId);
        List<Map<String, Object>> records = new ArrayList<>(violations.size());
        for (ChatViolation violation : violations) {
            records.add(toMap(violation));
        }
        yaml.set("records", records);
        plugin.getYamlBlobStore().saveYamlSync("chat-violations", yaml);
    }

    public Optional<String> processOutgoingMessage(Player player, String plain) {
        if (plain == null || plain.isBlank()) {
            return Optional.empty();
        }
        if (plugin.getAdminSettingsService() != null && plugin.getAdminSettingsService().bypassesChatFilter(player)) {
            return Optional.of(plain);
        }
        if (!isEnglishOnlyMessage(plain)) {
            warnEnglishOnly(player);
            return Optional.empty();
        }
        if (isOnChatCooldown(player)) {
            warnChatCooldown(player);
            return Optional.empty();
        }
        if (!canBypassLinkBlocker(player) && findBlockedLink(plain).isPresent()) {
            logViolation(player, "link", plain);
            warnBlockedLink(player);
            markChatted(player);
            return Optional.empty();
        }
        if (findLivePromotion(plain).isPresent() && !canPromoteLive(player)) {
            logViolation(player, "live-promotion", plain);
            warnLivePromotion(player);
            markChatted(player);
            return Optional.empty();
        }
        if (isSimilarRepeat(player, plain)) {
            warnSimilarMessage(player);
            return Optional.empty();
        }
        Optional<String> blocked = findBlockedWord(plain);
        if (blocked.isPresent()) {
            logViolation(player, blocked.get(), plain);
            warnBlockedWord(player);
            markChatted(player);
            return Optional.empty();
        }
        CapsNormalizeResult capsResult = normalizeCaps(plain);
        if (exceedsCapsThreshold(plain)) {
            UUID uuid = player.getUniqueId();
            if (isCapsRepeatOffender(uuid)) {
                warnCapsRepeat(player);
                return Optional.empty();
            }
            markCapsWarningIssued(uuid);
            if (capsResult.warnAllCaps()) {
                warnCapsLock(player);
            }
            rememberMessage(player, plain);
            markChatted(player);
            return Optional.of(plain);
        }
        rememberMessage(player, plain);
        markChatted(player);
        if (plugin.getChatFilterConfig().getBoolean("caps.auto-capitalize-first", false)) {
            return Optional.of(capsResult.message());
        }
        return Optional.of(plain);
    }

    private String themedBody(FileConfiguration config, String body) {
        String accent = config.getString("accent", "&#2ba9fb");
        if (accent == null || accent.isBlank()) {
            accent = "&#2ba9fb";
        }
        return body.replace("{accent}", accent);
    }

    private boolean isCapsRepeatOffender(UUID uuid) {
        Long warnedAt = capsWarningIssuedAt.get(uuid);
        if (warnedAt == null) {
            return false;
        }
        long resetMs = plugin.getChatFilterConfig().getLong("caps.strike-reset-seconds", 600L) * 1000L;
        if (System.currentTimeMillis() - warnedAt >= resetMs) {
            capsWarningIssuedAt.remove(uuid);
            return false;
        }
        return true;
    }

    private void markCapsWarningIssued(UUID uuid) {
        capsWarningIssuedAt.put(uuid, System.currentTimeMillis());
    }

    private void warnSimilarMessage(Player player) {
        FileConfiguration config = plugin.getChatFilterConfig();
        ConfigurationSection section = config.getConfigurationSection("similar-messages");
        String prefix = config.getString("prefix", "&#2ba9fb&lCHAT &#888888▶");
        String body = section != null
                ? section.getString("message", "{prefix} &#FF5555Please do not repeat the same message.")
                : "{prefix} &#FF5555Please do not repeat the same message.";
        MessageDelivery delivery = section != null
                ? MessageDelivery.fromConfig(section.getString("delivery", "BOTH"))
                : MessageDelivery.BOTH;
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            MessageUtil.sendPrefixed(player, prefix, themedBody(config, body), delivery);
            SoundUtil.play(player, section != null ? section : config, "sound");
        });
    }

    private void warnCapsRepeat(Player player) {
        FileConfiguration config = plugin.getChatFilterConfig();
        ConfigurationSection repeatWarning = config.getConfigurationSection("caps.block-repeat");
        String prefix = config.getString("prefix", "&#2ba9fb&lCHAT &#888888▶");
        String body = repeatWarning != null
                ? repeatWarning.getString("message", "{prefix} &#FF5555Your message was blocked stop using too many caps.")
                : "{prefix} &#FF5555Your message was blocked stop using too many caps.";
        MessageDelivery delivery = repeatWarning != null
                ? MessageDelivery.fromConfig(repeatWarning.getString("delivery", "BOTH"))
                : MessageDelivery.BOTH;
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            MessageUtil.sendPrefixed(player, prefix, themedBody(config, body), delivery);
            SoundUtil.play(player, repeatWarning != null ? repeatWarning : config, "sound");
        });
    }

    private void warnCapsLock(Player player) {
        FileConfiguration config = plugin.getChatFilterConfig();
        ConfigurationSection capsWarning = config.getConfigurationSection("caps.all-caps-warning");
        String prefix = config.getString("prefix", "&#2ba9fb&lCHAT &#888888▶");
        String body = capsWarning != null
                ? capsWarning.getString("message", "{prefix} &#FF5555Please stop using caps.")
                : "{prefix} &#FF5555Please stop using caps.";
        MessageDelivery delivery = capsWarning != null
                ? MessageDelivery.fromConfig(capsWarning.getString("delivery", "BOTH"))
                : MessageDelivery.BOTH;
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            MessageUtil.sendPrefixed(player, prefix, themedBody(config, body), delivery);
            SoundUtil.play(player, capsWarning != null ? capsWarning : config, "sound");
        });
    }

    private void warnChatCooldown(Player player) {
        FileConfiguration config = plugin.getChatFilterConfig();
        ConfigurationSection spam = config.getConfigurationSection("spam");
        String prefix = config.getString("prefix", "&#2ba9fb&lCHAT &#888888▶");
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (canSendSpamWarning(player)) {
                markSpamWarned(player);
                String body = spam != null
                        ? spam.getString("message", "{prefix} &#FFFFFFPlease wait &#2ba9fb{time}&#FFFFFF.")
                        : "{prefix} &#FFFFFFPlease wait &#2ba9fb{time}&#FFFFFF.";
                body = body.replace("{time}", remainingChatCooldownFormatted(player));
                MessageDelivery delivery = spam != null
                        ? MessageDelivery.fromConfig(spam.getString("delivery", "CHAT"))
                        : MessageDelivery.CHAT;
                MessageUtil.sendPrefixed(player, prefix, themedBody(config, body), delivery);
            }
            playFilterSound(player, config);
        });
    }

    private void warnBlockedWord(Player player) {
        FileConfiguration config = plugin.getChatFilterConfig();
        ConfigurationSection warning = config.getConfigurationSection("warning");
        String prefix = config.getString("prefix", "&#2ba9fb&lCHAT &#888888▶");
        String body = warning != null
                ? warning.getString("message", "{prefix} &#FF5555This word is against the rules.")
                : "{prefix} &#FF5555This word is against the rules.";
        MessageDelivery delivery = warning != null
                ? MessageDelivery.fromConfig(warning.getString("delivery", "CHAT"))
                : MessageDelivery.CHAT;
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            MessageUtil.sendPrefixed(player, prefix, themedBody(config, body), delivery);
            playFilterSound(player, config);
        });
    }

    private void warnEnglishOnly(Player player) {
        FileConfiguration config = plugin.getChatFilterConfig();
        ConfigurationSection section = config.getConfigurationSection("language-only-english");
        String prefix = config.getString("prefix", "&#2ba9fb&lCHAT &#888888▶");
        String body = section != null
                ? section.getString("message", "{prefix} &#FF5555Please speak only in English.")
                : "{prefix} &#FF5555Please speak only in English.";
        MessageDelivery delivery = section != null
                ? MessageDelivery.fromConfig(section.getString("delivery", "CHAT"))
                : MessageDelivery.CHAT;
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            MessageUtil.sendPrefixed(player, prefix, themedBody(config, body), delivery);
            SoundUtil.play(player, section != null ? section : config, "sound");
        });
    }

    private void warnBlockedLink(Player player) {
        sendFilterWarning(player, "link-blocker");
    }

    private void warnLivePromotion(Player player) {
        sendFilterWarning(player, "live-promotion");
    }

    private void sendFilterWarning(Player player, String sectionKey) {
        FileConfiguration config = plugin.getChatFilterConfig();
        ConfigurationSection section = config.getConfigurationSection(sectionKey);
        String prefix = config.getString("prefix", "&#2ba9fb&lCHAT &#888888▶");
        String body = section != null
                ? section.getString("message", "{prefix} &#FF5555This message is not allowed in chat.")
                : "{prefix} &#FF5555This message is not allowed in chat.";
        MessageDelivery delivery = section != null
                ? MessageDelivery.fromConfig(section.getString("delivery", "BOTH"))
                : MessageDelivery.BOTH;
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            MessageUtil.sendPrefixed(player, prefix, themedBody(config, body), delivery);
            SoundUtil.play(player, section != null ? section : config, "sound");
        });
    }

    private void playFilterSound(Player player, FileConfiguration config) {
        ConfigurationSection warning = config.getConfigurationSection("warning");
        SoundUtil.play(player, warning != null ? warning : config, "sound");
    }

    public Optional<String> findBlockedWord(String message) {
        if (message == null || message.isBlank()) {
            return Optional.empty();
        }
        String compact = normalizeForFilter(message);
        for (int i = 0; i < blockedPatterns.size(); i++) {
            String word = blockedWords.get(i);
            if (word.length() >= 5 && blockedPatterns.get(i).matcher(message).find()) {
                return Optional.of(word);
            }
        }
        for (String word : blockedWords) {
            if (word.length() < 4) {
                continue;
            }
            if (containsWholeWord(message, word) || containsWholeWord(compact, word)) {
                return Optional.of(word);
            }
        }
        return Optional.empty();
    }

    public Optional<String> findBlockedLink(String message) {
        FileConfiguration config = plugin.getChatFilterConfig();
        if (!config.getBoolean("link-blocker.enabled", true)) {
            return Optional.empty();
        }
        String normalized = normalizeLinkText(message);
        java.util.regex.Matcher discordMatcher = discordInvitePattern.matcher(normalized);
        while (discordMatcher.find()) {
            String invite = discordMatcher.group().toLowerCase(Locale.ROOT);
            if (!isAllowedLink(invite)) {
                return Optional.of(invite);
            }
        }
        java.util.regex.Matcher domainMatcher = domainLinkPattern.matcher(normalized);
        while (domainMatcher.find()) {
            String domain = domainMatcher.group().toLowerCase(Locale.ROOT);
            if (!isAllowedLink(domain)) {
                return Optional.of(domain);
            }
        }
        return Optional.empty();
    }

    public Optional<String> findLivePromotion(String message) {
        FileConfiguration config = plugin.getChatFilterConfig();
        if (!config.getBoolean("live-promotion.enabled", true)) {
            return Optional.empty();
        }
        if (livePromotionPattern.matcher(message).find()) {
            return Optional.of("live-promotion");
        }
        return Optional.empty();
    }

    public boolean canPromoteLive(Player player) {
        FileConfiguration config = plugin.getChatFilterConfig();
        String bypass = config.getString("live-promotion.bypass-permission", "rarutils.chatfilter.live.bypass");
        if (player.hasPermission(bypass)) {
            return true;
        }
        for (String group : config.getStringList("live-promotion.media-groups")) {
            if (group == null || group.isBlank()) {
                continue;
            }
            String target = group.toLowerCase(Locale.ROOT);
            for (String owned : LuckPermsHook.getGroups(player)) {
                if (owned != null && owned.equalsIgnoreCase(target)) {
                    return true;
                }
            }
        }
        return false;
    }

    private boolean canBypassLinkBlocker(Player player) {
        FileConfiguration config = plugin.getChatFilterConfig();
        return player.hasPermission(config.getString("link-blocker.bypass-permission", "rarutils.chatfilter.link.bypass"));
    }

    private boolean isAllowedLink(String link) {
        String normalized = link.toLowerCase(Locale.ROOT);
        for (String allowed : allowedLinks) {
            if (normalized.equals(allowed) || normalized.startsWith(allowed + "/")) {
                return true;
            }
        }
        return false;
    }

    private static String normalizeLinkText(String message) {
        String lower = message.toLowerCase(Locale.ROOT);
        String collapsed = lower.replaceAll("(?<=\\w)[\\s·•|]+(?=\\w)", "");
        return collapsed.replaceAll("[^a-z0-9./:_\\-]", "");
    }

    private static boolean containsWholeWord(String text, String word) {
        if (text == null || word == null || word.isBlank()) {
            return false;
        }
        return Pattern.compile("(?i)(?<![a-z])" + Pattern.quote(word) + "(?![a-z])").matcher(text).find();
    }

    private static Pattern buildBypassPattern(String word) {
        StringBuilder regex = new StringBuilder();
        for (int i = 0; i < word.length(); i++) {
            if (i > 0) {
                regex.append("[^a-zA-Z]*");
            }
            regex.append(Pattern.quote(String.valueOf(word.charAt(i))));
        }
        return Pattern.compile("(?i)" + regex);
    }

    private static String normalizeForFilter(String message) {
        StringBuilder compact = new StringBuilder(message.length());
        for (char raw : message.toLowerCase(Locale.ROOT).toCharArray()) {
            char mapped = mapLeetChar(raw);
            if (Character.isLetter(mapped)) {
                compact.append(mapped);
            }
        }
        return compact.toString();
    }

    private static char mapLeetChar(char character) {
        return switch (character) {
            case '@' -> 'a';
            case '$' -> 's';
            case '0' -> 'o';
            case '1', '!' -> 'i';
            case '3' -> 'e';
            case '4' -> 'a';
            case '5' -> 's';
            case '7' -> 't';
            case '+' -> 't';
            default -> character;
        };
    }

    public boolean canWarn(Player player) {
        FileConfiguration config = plugin.getChatFilterConfig();
        long cooldownMs = config.getLong("warning.cooldown-seconds", 3L) * 1000L;
        long now = System.currentTimeMillis();
        Long last = warningCooldowns.get(player.getUniqueId());
        return last == null || now - last >= cooldownMs;
    }

    public void markWarned(Player player) {
        warningCooldowns.put(player.getUniqueId(), System.currentTimeMillis());
    }

    public long remainingWarningCooldownMillis(Player player) {
        FileConfiguration config = plugin.getChatFilterConfig();
        long cooldownMs = config.getLong("warning.cooldown-seconds", 3L) * 1000L;
        Long last = warningCooldowns.get(player.getUniqueId());
        if (last == null) {
            return 0L;
        }
        long remaining = cooldownMs - (System.currentTimeMillis() - last);
        return Math.max(0L, remaining);
    }

    public String remainingWarningCooldownFormatted(Player player) {
        long millis = remainingWarningCooldownMillis(player);
        if (millis <= 0) {
            return "0.0s";
        }
        return String.format(Locale.US, "%.1fs", millis / 1000.0);
    }

    public boolean isOnChatCooldown(Player player) {
        Long last = chatCooldowns.get(player.getUniqueId());
        if (last == null) {
            return false;
        }
        return System.currentTimeMillis() - last < chatCooldownMillis();
    }

    public long remainingChatCooldownMillis(Player player) {
        Long last = chatCooldowns.get(player.getUniqueId());
        if (last == null) {
            return 0L;
        }
        long remaining = chatCooldownMillis() - (System.currentTimeMillis() - last);
        return Math.max(0L, remaining);
    }

    public String remainingChatCooldownFormatted(Player player) {
        long millis = remainingChatCooldownMillis(player);
        if (millis <= 0) {
            return "0.0s";
        }
        return String.format(java.util.Locale.US, "%.1fs", millis / 1000.0);
    }

    public long remainingChatCooldownSeconds(Player player) {
        return remainingChatCooldownMillis(player) / 1000L;
    }

    public long remainingChatCooldownMillisPart(Player player) {
        return remainingChatCooldownMillis(player) % 1000L;
    }

    public void markChatted(Player player) {
        chatCooldowns.put(player.getUniqueId(), System.currentTimeMillis());
    }

    public boolean isSimilarRepeat(Player player, String message) {
        if (!plugin.getChatFilterConfig().getBoolean("similar-messages.enabled", true)) {
            return false;
        }
        String normalized = normalizeSimilar(message);
        if (normalized.isEmpty()) {
            return false;
        }
        String previous = lastNormalizedMessages.get(player.getUniqueId());
        if (previous == null) {
            return false;
        }
        if (normalized.equals(previous)) {
            return true;
        }
        if (plugin.getChatFilterConfig().getBoolean("similar-messages.exact-only", true)) {
            return false;
        }
        double threshold = plugin.getChatFilterConfig().getDouble("similar-messages.similarity-threshold", 0.82);
        return similarity(normalized, previous) >= threshold;
    }

    public void rememberMessage(Player player, String message) {
        lastNormalizedMessages.put(player.getUniqueId(), normalizeSimilar(message));
    }

    public boolean isEnglishOnlyMessage(String message) {
        FileConfiguration config = plugin.getChatFilterConfig();
        if (!config.getBoolean("language-only-english.enabled", true)) {
            return true;
        }
        for (int i = 0; i < message.length(); ) {
            int codePoint = message.codePointAt(i);
            i += Character.charCount(codePoint);
            if (!Character.isLetter(codePoint)) {
                continue;
            }
            if (Character.UnicodeScript.of(codePoint) != Character.UnicodeScript.LATIN) {
                return false;
            }
        }
        return true;
    }

    private static String normalizeSimilar(String message) {
        return message.toLowerCase(Locale.ROOT).replaceAll("\\s+", " ").trim();
    }

    private static double similarity(String a, String b) {
        if (a.isEmpty() || b.isEmpty()) {
            return 0;
        }
        if (a.equals(b)) {
            return 1;
        }
        if (a.contains(b) || b.contains(a)) {
            return 0.9;
        }
        int max = Math.max(a.length(), b.length());
        return 1.0 - ((double) levenshtein(a, b) / max);
    }

    private static int levenshtein(String a, String b) {
        int[] costs = new int[b.length() + 1];
        for (int j = 0; j < costs.length; j++) {
            costs[j] = j;
        }
        for (int i = 1; i <= a.length(); i++) {
            costs[0] = i;
            int nw = i - 1;
            for (int j = 1; j <= b.length(); j++) {
                int cj = Math.min(
                        1 + Math.min(costs[j], costs[j - 1]),
                        a.charAt(i - 1) == b.charAt(j - 1) ? nw : nw + 1);
                nw = costs[j];
                costs[j] = cj;
            }
        }
        return costs[b.length()];
    }

    public boolean canSendSpamWarning(Player player) {
        FileConfiguration config = plugin.getChatFilterConfig();
        long cooldownMs = config.getLong("spam.warning-cooldown-seconds", 1L) * 1000L;
        long now = System.currentTimeMillis();
        Long previous = spamWarningCooldowns.get(player.getUniqueId());
        return previous == null || now - previous >= cooldownMs;
    }

    public void markSpamWarned(Player player) {
        spamWarningCooldowns.put(player.getUniqueId(), System.currentTimeMillis());
    }

    private long chatCooldownMillis() {
        return plugin.getChatFilterConfig().getLong("spam.cooldown-seconds", 1L) * 1000L;
    }

    public ChatViolation logViolation(Player player, String word, String message) {
        ChatViolation violation = new ChatViolation(
                nextId++,
                player.getUniqueId(),
                player.getName(),
                word,
                message,
                System.currentTimeMillis()
        );
        violations.add(0, violation);
        saveStorageAsync();
        if (plugin.getGoliathService() != null) {
            plugin.getGoliathService().onChatViolation(violation);
        } else if (plugin.getDiscordLogService() != null) {
            plugin.getDiscordLogService().logChatViolation(violation);
        }
        return violation;
    }

    public List<ChatViolation> getViolationsForPlayer(UUID uuid) {
        List<ChatViolation> result = new ArrayList<>();
        for (ChatViolation violation : violations) {
            if (violation.playerUuid().equals(uuid)) {
                result.add(violation);
            }
        }
        return result;
    }

    public List<ChatViolation> queryForPlayer(UUID uuid, ChatViolationSort sort, ChatViolationFilter filter, String search) {
        return query(violations.stream().filter(v -> v.playerUuid().equals(uuid)).toList(), sort, filter, search);
    }

    public List<ChatViolation> queryMonitor(ChatViolationSort sort, ChatViolationFilter filter, String search) {
        return query(violations, sort, filter, search);
    }

    private List<ChatViolation> query(List<ChatViolation> source, ChatViolationSort sort,
                                      ChatViolationFilter filter, String search) {
        FilterContext context = new FilterContext();
        String needle = search == null ? "" : search.trim().toLowerCase(Locale.ROOT);
        List<ChatViolation> result = new ArrayList<>();
        for (ChatViolation violation : source) {
            if (!filter.matches(violation, context)) {
                continue;
            }
            if (!needle.isEmpty() && !matchesSearch(violation, needle)) {
                continue;
            }
            result.add(violation);
        }
        Comparator<ChatViolation> comparator = Comparator.comparingLong(ChatViolation::timestamp);
        if (sort == ChatViolationSort.NEWEST) {
            result.sort(comparator.reversed());
        } else {
            result.sort(comparator);
        }
        return result;
    }

    private boolean matchesSearch(ChatViolation violation, String needle) {
        return violation.playerName().toLowerCase(Locale.ROOT).contains(needle)
                || violation.word().toLowerCase(Locale.ROOT).contains(needle)
                || violation.message().toLowerCase(Locale.ROOT).contains(needle);
    }

    public record FilterContext() {
        public long recentCutoff() {
            return System.currentTimeMillis() - (7L * 24 * 60 * 60 * 1000);
        }

        public boolean isOnline(UUID uuid) {
            return Bukkit.getPlayer(uuid) != null;
        }
    }

    public List<ChatViolation> getRecentViolations(int limit) {
        if (violations.size() <= limit) {
            return List.copyOf(violations);
        }
        return List.copyOf(violations.subList(0, limit));
    }

    public Optional<ChatViolation> getViolation(int id) {
        for (ChatViolation violation : violations) {
            if (violation.id() == id) {
                return Optional.of(violation);
            }
        }
        return Optional.empty();
    }

    public int pageCount(int total, int pageSize) {
        if (pageSize <= 0) {
            return 1;
        }
        return Math.max(1, (int) Math.ceil(total / (double) pageSize));
    }

    public List<ChatViolation> page(List<ChatViolation> entries, int page, int pageSize) {
        if (entries.isEmpty() || pageSize <= 0) {
            return Collections.emptyList();
        }
        int start = page * pageSize;
        if (start >= entries.size()) {
            return Collections.emptyList();
        }
        int end = Math.min(start + pageSize, entries.size());
        return entries.subList(start, end);
    }

    public boolean exceedsCapsThreshold(String message) {
        FileConfiguration config = plugin.getChatFilterConfig();
        if (!config.getBoolean("caps.enabled", true)) {
            return false;
        }
        double maxRatio = config.getDouble("caps.max-uppercase-ratio", 0.60);
        return isAllCaps(message) || exceedsUppercaseRatio(message, maxRatio);
    }

    public CapsNormalizeResult normalizeCaps(String message) {
        FileConfiguration config = plugin.getChatFilterConfig();
        if (!config.getBoolean("caps.enabled", true)) {
            return new CapsNormalizeResult(message, false);
        }

        double maxRatio = config.getDouble("caps.max-uppercase-ratio", 0.60);
        boolean autoFirst = config.getBoolean("caps.auto-capitalize-first", true);

        if (isAllCaps(message)) {
            String normalized = message.toLowerCase(Locale.ROOT);
            if (autoFirst) {
                normalized = capitalizeFirst(normalized);
            }
            return new CapsNormalizeResult(normalized, config.getBoolean("caps.warn-all-caps", true));
        }

        if (exceedsUppercaseRatio(message, maxRatio)) {
            String normalized = message.toLowerCase(Locale.ROOT);
            if (autoFirst) {
                normalized = capitalizeFirst(normalized);
            }
            return new CapsNormalizeResult(normalized, config.getBoolean("caps.warn-all-caps", true));
        }

        if (autoFirst) {
            return new CapsNormalizeResult(capitalizeFirstIfNeeded(message), false);
        }

        return new CapsNormalizeResult(message, false);
    }

    private boolean exceedsUppercaseRatio(String message, double maxRatio) {
        int shoutingLetters = 0;
        int countedLetters = 0;
        boolean atWordStart = true;
        for (char character : message.toCharArray()) {
            if (Character.isWhitespace(character)) {
                atWordStart = true;
                continue;
            }
            if (!Character.isLetter(character)) {
                continue;
            }
            if (atWordStart) {
                atWordStart = false;
                continue;
            }
            countedLetters++;
            if (Character.isUpperCase(character)) {
                shoutingLetters++;
            }
        }
        if (countedLetters == 0) {
            return false;
        }
        return ((double) shoutingLetters / countedLetters) > maxRatio;
    }

    private boolean isAllCaps(String message) {
        boolean hasLetter = false;
        for (char character : message.toCharArray()) {
            if (Character.isLetter(character)) {
                hasLetter = true;
                if (Character.isLowerCase(character)) {
                    return false;
                }
            }
        }
        return hasLetter;
    }

    private String capitalizeFirstIfNeeded(String message) {
        for (int index = 0; index < message.length(); index++) {
            char character = message.charAt(index);
            if (Character.isLetter(character)) {
                if (Character.isUpperCase(character)) {
                    return message;
                }
                return message.substring(0, index)
                        + Character.toUpperCase(character)
                        + message.substring(index + 1);
            }
        }
        return message;
    }

    private String capitalizeFirst(String message) {
        for (int index = 0; index < message.length(); index++) {
            char character = message.charAt(index);
            if (Character.isLetter(character)) {
                return message.substring(0, index)
                        + Character.toUpperCase(character)
                        + message.substring(index + 1);
            }
        }
        return message;
    }

    private ChatViolation fromMap(Map<?, ?> raw) {
        Object idValue = raw.get("id");
        Object uuidValue = raw.get("uuid");
        Object nameValue = raw.get("name");
        Object wordValue = raw.get("word");
        Object messageValue = raw.get("message");
        Object timeValue = raw.get("time");
        if (idValue == null || uuidValue == null || nameValue == null || wordValue == null || messageValue == null || timeValue == null) {
            return null;
        }
        return new ChatViolation(
                ((Number) idValue).intValue(),
                UUID.fromString(String.valueOf(uuidValue)),
                String.valueOf(nameValue),
                String.valueOf(wordValue),
                String.valueOf(messageValue),
                ((Number) timeValue).longValue()
        );
    }

    private Map<String, Object> toMap(ChatViolation violation) {
        return Map.of(
                "id", violation.id(),
                "uuid", violation.playerUuid().toString(),
                "name", violation.playerName(),
                "word", violation.word(),
                "message", violation.message(),
                "time", violation.timestamp()
        );
    }
}
