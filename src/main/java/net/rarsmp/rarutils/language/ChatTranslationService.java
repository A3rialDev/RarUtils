package net.rarsmp.rarutils.language;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

public final class ChatTranslationService {

    private static final String BATCH_SEPARATOR = "\n\uE001\uE002\uE001\n";
    private static final int DEFAULT_PREWARM_BATCH_CHARS = 400;

    private final RarUtils plugin;
    private final LanguageRegistry registry;
    private final Map<String, String> cache = new ConcurrentHashMap<>();
    private final HttpClient httpClient;

    public ChatTranslationService(RarUtils plugin, LanguageRegistry registry) {
        this.plugin = plugin;
        this.registry = registry;
        int timeoutMs = Math.max(500, plugin.getLanguageConfig().getInt("chat-translation.timeout-ms", 5000));
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofMillis(timeoutMs))
                .build();
    }

    public void clearCache() {
        cache.clear();
    }

    public String peekCached(String text, String sourceLanguage, String targetLanguage) {
        if (text == null || text.isBlank()) {
            return null;
        }
        return cache.get(cacheKey(registry.normalize(sourceLanguage), registry.normalize(targetLanguage), text));
    }

    public String translate(String text, String sourceLanguage, String targetLanguage) {
        if (text == null || text.isBlank()) {
            return text;
        }
        String from = registry.normalize(sourceLanguage);
        String to = registry.normalize(targetLanguage);
        if (from.equals(to)) {
            return text;
        }
        FileConfiguration config = plugin.getLanguageConfig();
        if (!config.getBoolean("chat-translation.enabled", true)) {
            return text;
        }
        String cacheKey = cacheKey(from, to, text);
        String cached = cache.get(cacheKey);
        if (cached != null) {
            return cached;
        }
        if (Bukkit.isPrimaryThread()) {
            scheduleTranslation(text, from, to, config);
            return text;
        }
        return translateBlocking(text, from, to, config);
    }

    public void prewarmForPlayer(Player player, String targetLanguage, Runnable onComplete) {
        if (player == null || targetLanguage == null) {
            finish(onComplete);
            return;
        }
        prewarmStrings(collectDefaultSamples(), registry.defaultLanguage(), targetLanguage, onComplete);
    }

    public void prewarmStrings(Collection<String> texts, String sourceLanguage, String targetLanguage, Runnable onComplete) {
        String from = registry.normalize(sourceLanguage);
        String to = registry.normalize(targetLanguage);
        if (from.equals(to) || texts == null || texts.isEmpty()) {
            finish(onComplete);
            return;
        }
        FileConfiguration config = plugin.getLanguageConfig();
        if (!config.getBoolean("chat-translation.enabled", true)) {
            finish(onComplete);
            return;
        }
        LinkedHashSet<String> unique = new LinkedHashSet<>();
        for (String text : texts) {
            addTranslatableSample(unique, text);
        }
        if (unique.isEmpty()) {
            finish(onComplete);
            return;
        }
        List<String> pending = new ArrayList<>(unique.size());
        for (String sample : unique) {
            if (!cache.containsKey(cacheKey(from, to, sample))) {
                pending.add(sample);
            }
        }
        if (pending.isEmpty()) {
            finish(onComplete);
            return;
        }
        List<List<String>> batches = partitionForPrewarm(pending, config);
        List<CompletableFuture<Void>> futures = new ArrayList<>(batches.size());
        for (List<String> batch : batches) {
            futures.add(plugin.getAsyncExecutor().supplyAsync(() -> {
                prewarmBatch(batch, from, to, config);
                return null;
            }));
        }
        CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new))
                .thenRun(() -> finish(onComplete));
    }

    private List<List<String>> partitionForPrewarm(List<String> pending, FileConfiguration config) {
        int maxChars = Math.max(120, config.getInt("chat-translation.prewarm-batch-chars", DEFAULT_PREWARM_BATCH_CHARS));
        List<List<String>> batches = new ArrayList<>();
        List<String> current = new ArrayList<>();
        int currentLen = 0;
        for (String text : pending) {
            int separatorLen = current.isEmpty() ? 0 : BATCH_SEPARATOR.length();
            int added = text.length() + separatorLen;
            if (!current.isEmpty() && currentLen + added > maxChars) {
                batches.add(current);
                current = new ArrayList<>();
                currentLen = 0;
                separatorLen = 0;
                added = text.length();
            }
            current.add(text);
            currentLen += added;
        }
        if (!current.isEmpty()) {
            batches.add(current);
        }
        return batches;
    }

    private void prewarmBatch(List<String> batch, String from, String to, FileConfiguration config) {
        if (batch.isEmpty()) {
            return;
        }
        if (batch.size() == 1) {
            translateBlocking(batch.getFirst(), from, to, config);
            return;
        }
        String joined = String.join(BATCH_SEPARATOR, batch);
        String translatedJoined = requestTranslation(protectSpaces(joined), from, to, config);
        if (translatedJoined == null || translatedJoined.isBlank()) {
            for (String sample : batch) {
                translateBlocking(sample, from, to, config);
            }
            return;
        }
        translatedJoined = restoreSpaces(translatedJoined);
        String[] parts = translatedJoined.split(java.util.regex.Pattern.quote(BATCH_SEPARATOR), -1);
        if (parts.length != batch.size()) {
            for (String sample : batch) {
                translateBlocking(sample, from, to, config);
            }
            return;
        }
        for (int i = 0; i < batch.size(); i++) {
            String original = batch.get(i);
            String translated = parts[i];
            if (translated != null && !translated.isBlank() && !translated.equals(original)) {
                putCache(cacheKey(from, to, original), translated, config);
            }
        }
    }

    String translateBlocking(String text, String from, String to, FileConfiguration config) {
        String cacheKey = cacheKey(from, to, text);
        String cached = cache.get(cacheKey);
        if (cached != null) {
            return cached;
        }
        String protectedText = protectSpaces(text);
        String translated = requestTranslation(protectedText, from, to, config);
        if (translated != null && !translated.isBlank()) {
            translated = restoreSpaces(translated);
            putCache(cacheKey, translated, config);
            return translated;
        }
        return text;
    }

    private static String protectSpaces(String text) {
        if (text == null) {
            return null;
        }
        // NBSP survives translation APIs better than regular spaces.
        return text.replace(' ', '\u00A0');
    }

    private static String restoreSpaces(String text) {
        if (text == null) {
            return null;
        }
        return text.replace('\u00A0', ' ')
                .replace('\uE000', ' ')
                .replace('\u2007', ' ')
                .replace('\u202F', ' ');
    }

    private static String normalizeExtracted(String text) {
        if (text == null) {
            return null;
        }
        // Do not trim spaces — callers restore edge padding from the source string.
        return text.replace("\r\n", "\n").replace('\r', '\n');
    }

    private void finish(Runnable onComplete) {
        if (onComplete == null) {
            return;
        }
        plugin.getAsyncExecutor().sync(onComplete);
    }

    private static void addTranslatableSample(Collection<String> target, String text) {
        if (text == null || text.isBlank()) {
            return;
        }
        String stripped = TextUtil.stripLegacyColors(text.replaceAll("(?i)<[^>]+>", "")).trim();
        if (stripped.isBlank() || !containsLetter(stripped)) {
            return;
        }
        target.add(stripped);
    }

    private static boolean containsLetter(String text) {
        for (int i = 0; i < text.length(); i++) {
            if (Character.isLetter(text.charAt(i))) {
                return true;
            }
        }
        return false;
    }

    static List<String> collectDefaultSamples() {
        return List.of(
                "Pick your language below",
                "Tap a language to translate the server for you",
                "Scroll to see all languages",
                "Enabled",
                "Disabled",
                "Information:",
                "Click to confirm",
                "Close",
                "Language",
                "Status:",
                "Welcome",
                "Online",
                "Offline",
                "Previous Page",
                "Next Page",
                "Previous",
                "Next",
                "No Team",
                "Season",
                "Selected",
                "Click to select",
                "Your Language",
                "Languages",
                "Pick your preferred language",
                "Name:",
                "Rank:",
                "Team:",
                "Kills:",
                "Deaths:",
                "Playtime:",
                "Ping:",
                "Page",
                "Gem Shop",
                "Gems",
                "Earn gems",
                "You have",
                "Free Gems"
        );
    }

    private void scheduleTranslation(String text, String from, String to, FileConfiguration config) {
        String cacheKey = cacheKey(from, to, text);
        plugin.getAsyncExecutor().runAsync(() -> {
            String protectedText = protectSpaces(text);
            String translated = requestTranslation(protectedText, from, to, config);
            if (translated != null && !translated.isBlank() && !translated.equals(text)) {
                putCache(cacheKey, restoreSpaces(translated), config);
            }
        });
    }

    private static String cacheKey(String from, String to, String text) {
        return from + ">" + to + "|" + text;
    }

    private void putCache(String cacheKey, String translated, FileConfiguration config) {
        int maxEntries = Math.max(256, config.getInt("chat-translation.cache-size", 4096));
        if (cache.size() >= maxEntries) {
            int toRemove = Math.max(1, maxEntries / 4);
            Iterator<String> keys = cache.keySet().iterator();
            while (toRemove > 0 && keys.hasNext()) {
                keys.next();
                keys.remove();
                toRemove--;
            }
        }
        cache.put(cacheKey, translated);
    }

    private String requestTranslation(String text, String from, String to, FileConfiguration config) {
        String provider = config.getString("chat-translation.provider", "google").toLowerCase(Locale.ROOT);
        String translated = translateWithProvider(text, from, to, config, provider);
        if (needsFallback(translated, text) && config.getBoolean("chat-translation.fallback-enabled", true)) {
            String alternate = "google".equals(provider) ? "mymemory" : "google";
            String fallback = translateWithProvider(text, from, to, config, alternate);
            if (fallback != null && !fallback.isBlank()) {
                translated = fallback;
            }
        }
        return translated;
    }

    private static boolean needsFallback(String translated, String original) {
        return translated == null || translated.isBlank() || translated.equals(original);
    }

    private String translateWithProvider(String text, String from, String to, FileConfiguration config, String provider) {
        return switch (provider) {
            case "google" -> requestGoogleTranslate(text, from, to, config);
            case "mymemory" -> requestMyMemory(text, from, to, config);
            default -> requestGoogleTranslate(text, from, to, config);
        };
    }

    private String requestMyMemory(String text, String from, String to, FileConfiguration config) {
        try {
            String baseUrl = config.getString("chat-translation.mymemory-url",
                    "https://api.mymemory.translated.net/get");
            String langPair = apiLanguage(from) + "|" + apiLanguage(to);
            String query = URLEncoder.encode(text, StandardCharsets.UTF_8);
            URI uri = URI.create(baseUrl + "?q=" + query + "&langpair=" + langPair);
            int timeoutMs = Math.max(500, config.getInt("chat-translation.timeout-ms", 5000));
            HttpRequest request = HttpRequest.newBuilder(uri)
                    .timeout(Duration.ofMillis(timeoutMs))
                    .GET()
                    .header("User-Agent", "RarUtils-Language/1.0")
                    .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200 || response.body() == null) {
                return null;
            }
            return extractMyMemoryTranslation(response.body());
        } catch (Exception ignored) {
            return null;
        }
    }

    private String requestGoogleTranslate(String text, String from, String to, FileConfiguration config) {
        try {
            String baseUrl = config.getString("chat-translation.google-url",
                    "https://translate.googleapis.com/translate_a/single");
            String query = URLEncoder.encode(text, StandardCharsets.UTF_8);
            URI uri = URI.create(baseUrl + "?client=gtx&sl=" + apiLanguage(from) + "&tl=" + apiLanguage(to)
                    + "&dt=t&q=" + query);
            int timeoutMs = Math.max(500, config.getInt("chat-translation.timeout-ms", 5000));
            HttpRequest request = HttpRequest.newBuilder(uri)
                    .timeout(Duration.ofMillis(timeoutMs))
                    .GET()
                    .header("User-Agent", "RarUtils-Language/1.0")
                    .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200 || response.body() == null) {
                return null;
            }
            return extractGoogleTranslation(response.body());
        } catch (Exception ignored) {
            return null;
        }
    }

    private static String extractMyMemoryTranslation(String json) {
        int marker = json.indexOf("\"translatedText\":\"");
        if (marker < 0) {
            return null;
        }
        int start = marker + "\"translatedText\":\"".length();
        StringBuilder out = new StringBuilder();
        for (int i = start; i < json.length(); i++) {
            char c = json.charAt(i);
            if (c == '\\' && i + 1 < json.length()) {
                char next = json.charAt(i + 1);
                if (next == 'n') {
                    out.append('\n');
                    i++;
                    continue;
                }
                if (next == 'r') {
                    out.append('\r');
                    i++;
                    continue;
                }
                if (next == 't') {
                    out.append('\t');
                    i++;
                    continue;
                }
                if (next == '"') {
                    out.append('"');
                    i++;
                    continue;
                }
                if (next == '\\') {
                    out.append('\\');
                    i++;
                    continue;
                }
            }
            if (c == '"') {
                break;
            }
            out.append(c);
        }
        String translated = normalizeExtracted(out.toString());
        if (translated == null) {
            return null;
        }
        if (translated.equalsIgnoreCase("MYMEMORY WARNING: YOU USED ALL AVAILABLE FREE TRANSLATIONS FOR TODAY.")
                || translated.equalsIgnoreCase("QUERY LENGTH LIMIT EXCEEDED. MAX ALLOWED QUERY : 500 CHARS.")) {
            return null;
        }
        return translated;
    }

    private static String extractGoogleTranslation(String json) {
        int marker = json.indexOf("[[[\"");
        if (marker < 0) {
            return null;
        }
        // Pattern is [[[" — translation text begins immediately after the opening quote.
        int start = marker + 4;
        if (start < json.length() && json.charAt(start) == '"') {
            start++;
        }
        StringBuilder out = new StringBuilder();
        for (int i = start; i < json.length(); i++) {
            char c = json.charAt(i);
            if (c == '\\' && i + 1 < json.length()) {
                char next = json.charAt(i + 1);
                if (next == '"') {
                    out.append('"');
                    i++;
                    continue;
                }
                if (next == '\\') {
                    out.append('\\');
                    i++;
                    continue;
                }
                if (next == 'n') {
                    out.append('\n');
                    i++;
                    continue;
                }
            }
            if (c == '"') {
                break;
            }
            out.append(c);
        }
        return normalizeExtracted(out.toString());
    }

    static void collectConfigStrings(ConfigurationSection section, Collection<String> target) {
        if (section == null) {
            return;
        }
        for (String key : section.getKeys(false)) {
            if (section.isString(key)) {
                addTranslatableSample(target, section.getString(key));
            } else if (section.isList(key)) {
                for (String line : section.getStringList(key)) {
                    addTranslatableSample(target, line);
                }
            } else if (section.isConfigurationSection(key)) {
                collectConfigStrings(section.getConfigurationSection(key), target);
            }
        }
    }

    private static String apiLanguage(String code) {
        return switch (code) {
            case "zh_cn", "zh_tw" -> "zh";
            case "pt_br" -> "pt";
            default -> code.length() > 2 && code.contains("_") ? code.substring(0, code.indexOf('_')) : code;
        };
    }
}
