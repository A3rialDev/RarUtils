package net.rarsmp.rarutils.service;

import net.rarsmp.rarutils.chatfilter.CapsNormalizeResult;
import net.rarsmp.rarutils.chatfilter.ChatViolation;
import net.rarsmp.rarutils.chatfilter.ChatViolationFilter;
import net.rarsmp.rarutils.chatfilter.ChatViolationSort;
import net.rarsmp.rarutils.RarUtils;
import org.bukkit.Bukkit;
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
    private final Map<UUID, Long> capsWarningCooldowns = new ConcurrentHashMap<>();
    private final List<ChatViolation> violations = new ArrayList<>();
    private File storageFile;
    private int nextId = 1;
    private List<String> blockedWords = List.of();
    private List<Pattern> blockedPatterns = List.of();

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
                .map(word -> Pattern.compile("\\b" + Pattern.quote(word) + "\\b", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE))
                .toList();
    }

    public void loadStorage() {
        storageFile = new File(plugin.getDataFolder(), "chat-violations.yml");
        violations.clear();
        nextId = 1;
        if (!storageFile.exists()) {
            return;
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(storageFile);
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
        if (storageFile == null) {
            storageFile = new File(plugin.getDataFolder(), "chat-violations.yml");
        }
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("next-id", nextId);
        List<Map<String, Object>> records = new ArrayList<>(violations.size());
        for (ChatViolation violation : violations) {
            records.add(toMap(violation));
        }
        yaml.set("records", records);
        try {
            yaml.save(storageFile);
        } catch (IOException exception) {
            plugin.getLogger().log(Level.WARNING, "Could not save chat-violations.yml", exception);
        }
    }

    public Optional<String> findBlockedWord(String message) {
        for (int i = 0; i < blockedPatterns.size(); i++) {
            if (blockedPatterns.get(i).matcher(message).find()) {
                return Optional.of(blockedWords.get(i));
            }
        }
        return Optional.empty();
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

    public boolean canCapsWarn(Player player) {
        FileConfiguration config = plugin.getChatFilterConfig();
        long cooldownMs = config.getLong("caps.all-caps-warning.cooldown-seconds", 3L) * 1000L;
        long now = System.currentTimeMillis();
        Long last = capsWarningCooldowns.get(player.getUniqueId());
        return last == null || now - last >= cooldownMs;
    }

    public void markCapsWarned(Player player) {
        capsWarningCooldowns.put(player.getUniqueId(), System.currentTimeMillis());
    }

    public CapsNormalizeResult normalizeCaps(String message) {
        FileConfiguration config = plugin.getChatFilterConfig();
        if (!config.getBoolean("caps.enabled", true)) {
            return new CapsNormalizeResult(message, false);
        }

        double maxRatio = config.getDouble("caps.max-uppercase-ratio", 0.10);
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
            return new CapsNormalizeResult(normalized, false);
        }

        if (autoFirst) {
            return new CapsNormalizeResult(capitalizeFirstIfNeeded(message), false);
        }

        return new CapsNormalizeResult(message, false);
    }

    private boolean exceedsUppercaseRatio(String message, double maxRatio) {
        int letters = 0;
        int uppercase = 0;
        for (char character : message.toCharArray()) {
            if (Character.isLetter(character)) {
                letters++;
                if (Character.isUpperCase(character)) {
                    uppercase++;
                }
            }
        }
        if (letters == 0) {
            return false;
        }
        return ((double) uppercase / letters) > maxRatio;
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
