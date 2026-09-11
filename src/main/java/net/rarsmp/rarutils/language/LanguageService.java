package net.rarsmp.rarutils.language;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.service.PlayerSettingsService;
import net.rarsmp.rarutils.tab.TabService;
import net.rarsmp.rarutils.util.ConfigLoader;
import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

public final class LanguageService {

    private final RarUtils plugin;
    private final LanguageRegistry registry;
    private final ChatTranslationService chatTranslation;
    private final Map<UUID, String> selectedByPlayer = new ConcurrentHashMap<>();
    // Players who picked a language explicitly (/language); client-locale sync never overrides them.
    private final java.util.Set<UUID> manualSelection = ConcurrentHashMap.newKeySet();

    public LanguageService(RarUtils plugin) {
        this.plugin = plugin;
        this.registry = new LanguageRegistry(plugin);
        this.registry.reload();
        this.chatTranslation = new ChatTranslationService(plugin, registry);
        load();
    }

    public void reload() {
        registry.reload();
        chatTranslation.clearCache();
        load();
    }

    public LanguageRegistry registry() {
        return registry;
    }

    public ChatTranslationService chatTranslation() {
        return chatTranslation;
    }

    public void load() {
        selectedByPlayer.clear();
        manualSelection.clear();
        FileConfiguration config = plugin.getYamlBlobStore().loadYaml("player-languages", "data/player-languages.yml");
        for (String key : config.getKeys(false)) {
            try {
                UUID uuid = UUID.fromString(key);
                String language = registry.normalize(config.getString(key + ".language", registry.defaultLanguage()));
                if (registry.isSupported(language)) {
                    selectedByPlayer.put(uuid, language);
                    if (config.getBoolean(key + ".manual", false)) {
                        manualSelection.add(uuid);
                    }
                }
            } catch (IllegalArgumentException ignored) {
            }
        }
    }

    public void applyClientLocaleOnJoin(Player player) {
        if (player == null) {
            return;
        }
        if (syncFromClientLocale(player)) {
            refreshAfterClientLocaleSync(player);
        } else {
            prewarmInBackground(player);
        }
    }

    /** Maps the Minecraft client locale to a supported language when possible. */
    public boolean syncFromClientLocale(Player player) {
        if (player == null) {
            return false;
        }
        UUID uuid = player.getUniqueId();
        // An explicit /language choice always wins over the client's language setting.
        if (manualSelection.contains(uuid)) {
            return false;
        }
        String mapped = registry.mapClientLocale(player.locale().toString());
        if (!registry.isSupported(mapped)) {
            return false;
        }
        String current = selectedByPlayer.get(uuid);
        if (mapped.equals(current)) {
            return false;
        }
        selectedByPlayer.put(uuid, mapped);
        saveAsync(uuid);
        return true;
    }

    public String getLanguage(UUID uuid) {
        return selectedByPlayer.getOrDefault(uuid, registry.defaultLanguage());
    }

    public String getLanguage(Player player) {
        return player == null ? registry.defaultLanguage() : getLanguage(player.getUniqueId());
    }

    public void setLanguage(Player player, String languageId) {
        setLanguage(player, languageId, null);
    }

    public void setLanguage(Player player, String languageId, Runnable afterRefresh) {
        if (player == null || languageId == null || !registry.isSupported(languageId)) {
            return;
        }
        UUID uuid = player.getUniqueId();
        String normalized = registry.normalize(languageId);
        selectedByPlayer.put(uuid, normalized);
        manualSelection.add(uuid);
        saveAsync(uuid);
        if (normalized.equalsIgnoreCase(registry.defaultLanguage())) {
            refreshLocalizedUi(player);
            if (afterRefresh != null) {
                afterRefresh.run();
            }
            return;
        }
        prewarmUi(player, () -> {
            refreshLocalizedUi(player);
            if (afterRefresh != null) {
                afterRefresh.run();
            }
        });
    }

    /** Prefetches common UI strings off-thread, then runs {@code after} on the main thread. */
    public void prewarmUi(Player player, Runnable after) {
        if (player == null) {
            if (after != null) {
                after.run();
            }
            return;
        }
        String target = getLanguage(player);
        if (target.equalsIgnoreCase(registry.defaultLanguage())) {
            if (after != null) {
                after.run();
            }
            return;
        }
        chatTranslation.prewarmStrings(collectTranslatableStrings(), registry.defaultLanguage(), target, after);
    }

    public void prewarmInBackground(Player player) {
        if (player == null || !player.isOnline()) {
            return;
        }
        String target = getLanguage(player);
        if (target.equalsIgnoreCase(registry.defaultLanguage())) {
            return;
        }
        chatTranslation.prewarmStrings(collectTranslatableStrings(), registry.defaultLanguage(), target, null);
    }

    private List<String> collectTranslatableStrings() {
        LinkedHashSet<String> samples = new LinkedHashSet<>(ChatTranslationService.collectDefaultSamples());
        FileConfiguration languageConfig = plugin.getLanguageConfig();
        for (String line : languageConfig.getStringList("dialog.body")) {
            samples.add(line);
        }
        ConfigurationSection messages = languageConfig.getConfigurationSection("messages");
        if (messages != null) {
            for (String key : messages.getKeys(false)) {
                ConfigurationSection entry = messages.getConfigurationSection(key);
                if (entry != null) {
                    ChatTranslationService.collectConfigStrings(entry, samples);
                }
            }
        }
        FileConfiguration english = registry.bundle("en");
        if (english != null) {
            ChatTranslationService.collectConfigStrings(english, samples);
        }
        FileConfiguration tabConfig = ConfigLoader.load(plugin, "utils/player/tab.yml");
        if (tabConfig != null) {
            for (String key : List.of("header", "footer", "scoreboard.lines")) {
                for (String line : tabConfig.getStringList(key)) {
                    samples.add(line);
                }
            }
            samples.add(tabConfig.getString("scoreboard.title", ""));
            ConfigurationSection animations = tabConfig.getConfigurationSection("animations");
            if (animations != null) {
                for (String animationKey : animations.getKeys(false)) {
                    ConfigurationSection animation = animations.getConfigurationSection(animationKey);
                    if (animation != null) {
                        for (String frame : animation.getStringList("frames")) {
                            samples.add(frame);
                        }
                    }
                }
            }
        }
        for (LanguageDefinition language : registry.languages()) {
            samples.add(language.displayName());
            samples.add(registry.bundleText("en", "language-name." + language.id(), language.displayName()));
        }
        FileConfiguration shardshopConfig = plugin.getShardshopConfig();
        if (shardshopConfig != null) {
            ChatTranslationService.collectConfigStrings(shardshopConfig, samples);
        }
        FileConfiguration freemoneyConfig = ConfigLoader.load(plugin, "utils/gameplay/freemoney.yml");
        if (freemoneyConfig != null) {
            ChatTranslationService.collectConfigStrings(freemoneyConfig, samples);
        }
        FileConfiguration linksConfig = ConfigLoader.load(plugin, "utils/guis/links.yml");
        if (linksConfig != null) {
            ChatTranslationService.collectConfigStrings(linksConfig.getConfigurationSection("chat-messages"), samples);
        }
        return new ArrayList<>(samples);
    }

    public String displayNameFor(Player viewer, LanguageDefinition language) {
        if (language == null) {
            return "";
        }
        return translateKey(viewer, "language-name." + language.id(), language.displayName());
    }

    /** Translates static config text before placeholders are resolved (keeps {@code %tokens%} intact). */
    public String translateTemplate(Player viewer, String input) {
        if (viewer == null || input == null || input.isBlank()) {
            return input;
        }
        if (getLanguage(viewer).equalsIgnoreCase(registry.defaultLanguage())) {
            return input;
        }
        java.util.regex.Matcher matcher = java.util.regex.Pattern.compile("(%[^%]+%)").matcher(input);
        StringBuilder out = new StringBuilder();
        int last = 0;
        while (matcher.find()) {
            if (matcher.start() > last) {
                out.append(translateFormatted(viewer, input.substring(last, matcher.start())));
            }
            out.append(matcher.group(1));
            last = matcher.end();
        }
        if (last < input.length()) {
            out.append(translateFormatted(viewer, input.substring(last)));
        }
        return out.toString();
    }

    /** Translates visible text in formatted tab/scoreboard strings while preserving color and MiniMessage tags. */
    public String translateFormatted(Player viewer, String input) {
        if (viewer == null || input == null || input.isBlank()) {
            return input;
        }
        String target = getLanguage(viewer);
        if (target.equalsIgnoreCase(registry.defaultLanguage())) {
            return input;
        }
        return translateFormattedWith(viewer, input, false);
    }

    private String translateFormattedWith(Player viewer, String input, boolean blocking) {
        String target = getLanguage(viewer);
        String from = registry.defaultLanguage();
        FileConfiguration config = plugin.getLanguageConfig();

        StringBuilder output = new StringBuilder(input.length() + 32);
        StringBuilder textRun = new StringBuilder();
        Runnable flush = () -> flushFormattedRun(output, textRun, from, target, blocking, false, config);

        for (int i = 0; i < input.length(); i++) {
            if (isFormatStart(input, i)) {
                flush.run();
                int next = advanceFormat(input, i);
                output.append(input, i, next);
                i = next - 1;
                continue;
            }
            textRun.append(input.charAt(i));
        }
        flush.run();
        return output.toString();
    }

    private void flushFormattedRun(StringBuilder output, StringBuilder textRun, String from, String target,
                                   boolean blocking, boolean cacheOnly, FileConfiguration config) {
        if (textRun.length() == 0) {
            return;
        }
        String segment = textRun.toString();
        textRun.setLength(0);
        String stripped = TextUtil.stripLegacyColorsKeepEdges(segment.replaceAll("(?i)<[^>]+>", ""));
        String core = TranslationWhitespace.core(stripped);
        if (core.isEmpty() || !TranslationFilters.shouldTranslateSegment(core)) {
            output.append(segment);
            return;
        }
        String labelOnly = TranslationFilters.splitLabelValue(core);
        if (labelOnly != null) {
            if (cacheOnly && chatTranslation.peekCached(labelOnly, from, target) == null) {
                throw new CacheMissException();
            }
            String translatedLabel = blocking
                    ? chatTranslation.translateBlocking(labelOnly, from, target, config)
                    : chatTranslation.translate(labelOnly, from, target);
            if (!cacheOnly && translatedLabel.equals(labelOnly)) {
                output.append(segment);
                return;
            }
            int colonIdx = stripped.indexOf(':');
            String labelPart = colonIdx >= 0 ? stripped.substring(0, colonIdx) : stripped;
            String suffixPart = colonIdx >= 0 ? stripped.substring(colonIdx) : "";
            appendSegmentPrefix(output, segment);
            output.append(TranslationWhitespace.preserveEdges(labelPart, translatedLabel))
                    .append(normalizeColonSuffix(suffixPart));
            return;
        }
        if (cacheOnly && chatTranslation.peekCached(core, from, target) == null) {
            throw new CacheMissException();
        }
        String translatedCore = translateTextPreservingLinks(core, from, target, blocking, cacheOnly, config);
        String merged = TranslationWhitespace.preserveEdges(stripped, translatedCore);
        if (merged.equals(stripped)) {
            output.append(segment);
            return;
        }
        appendSegmentPrefix(output, segment);
        output.append(merged);
    }

    private static String normalizeColonSuffix(String suffixPart) {
        if (suffixPart == null || suffixPart.isEmpty() || suffixPart.charAt(0) != ':') {
            return suffixPart;
        }
        if (suffixPart.length() == 1) {
            return ": ";
        }
        if (!Character.isWhitespace(suffixPart.charAt(1))) {
            return ": " + suffixPart.substring(1);
        }
        return suffixPart;
    }

    private void appendSegmentPrefix(StringBuilder output, String segment) {
        int idx = 0;
        while (idx < segment.length() && isFormatStart(segment, idx)) {
            idx = advanceFormat(segment, idx);
        }
        output.append(segment, 0, idx);
        String trailColor = TextUtil.extractLastLegacyColor(segment.substring(0, idx));
        if (trailColor != null && !trailColor.isBlank()) {
            output.append(trailColor);
        }
    }

    private static boolean containsFormatting(String text) {
        if (text == null || text.isBlank()) {
            return false;
        }
        return text.indexOf('&') >= 0 || text.indexOf('§') >= 0 || text.indexOf('<') >= 0;
    }

    private static boolean isFormatStart(String input, int index) {
        char c = input.charAt(index);
        if (c == '<') {
            return true;
        }
        if (c == '&' || c == '§') {
            return index + 1 < input.length();
        }
        return false;
    }

    private static int advanceFormat(String input, int index) {
        char marker = input.charAt(index);
        if (marker == '<') {
            int end = input.indexOf('>', index);
            return end >= 0 ? end + 1 : input.length();
        }
        if (marker == '&' || marker == '§') {
            if (index + 1 < input.length() && input.charAt(index + 1) == '#') {
                if (index + 8 <= input.length()) {
                    return index + 8;
                }
            }
            if (index + 2 <= input.length()) {
                return index + 2;
            }
        }
        return index + 1;
    }

    public void refreshLocalizedUi(Player player) {
        if (player == null || !player.isOnline()) {
            return;
        }
        TabService tabService = plugin.getTabService();
        if (tabService != null) {
            tabService.refreshPlayerLocalizedUi(player);
        }
    }

    public void refreshAfterClientLocaleSync(Player player) {
        if (player == null || !player.isOnline()) {
            return;
        }
        String target = getLanguage(player);
        if (target.equalsIgnoreCase(registry.defaultLanguage())) {
            refreshLocalizedUi(player);
            return;
        }
        prewarmUi(player, () -> refreshLocalizedUi(player));
    }

    public boolean shouldTranslateChat(Player viewer) {
        if (viewer == null) {
            return false;
        }
        PlayerSettingsService settings = plugin.getPlayerSettingsService();
        if (settings != null && !settings.getBooleanOrDefault(viewer, "chat-translation", true)) {
            return false;
        }
        return plugin.getLanguageConfig().getBoolean("chat-translation.enabled", true);
    }

    public String translatePlain(Player viewer, String text) {
        if (viewer == null || text == null || text.isBlank()) {
            return text;
        }
        String target = getLanguage(viewer);
        if (target.equalsIgnoreCase(registry.defaultLanguage())) {
            return text;
        }
        if (containsFormatting(text)) {
            return translateFormatted(viewer, text);
        }
        return translatePlainToLanguage(text, registry.defaultLanguage(), target);
    }

    /** Returns a translated string when fully cached; {@code null} if an API fetch is required. */
    public String translateIfCached(Player viewer, String text) {
        if (viewer == null || text == null || text.isBlank()) {
            return text;
        }
        String target = getLanguage(viewer);
        if (target.equalsIgnoreCase(registry.defaultLanguage())) {
            return text;
        }
        String from = registry.defaultLanguage();
        if (containsFormatting(text)) {
            return translateFormattedCachedOnly(viewer, text, from, target);
        }
        String stripped = TextUtil.stripLegacyColors(text);
        String core = TranslationWhitespace.core(stripped);
        if (core.isBlank()) {
            return text;
        }
        String cached = chatTranslation.peekCached(core, from, target);
        return cached != null ? mergePlainTranslation(text, stripped, core, cached) : null;
    }

    private String translateFormattedCachedOnly(Player viewer, String input, String from, String target) {
        FileConfiguration config = plugin.getLanguageConfig();
        StringBuilder output = new StringBuilder(input.length() + 32);
        StringBuilder textRun = new StringBuilder();
        Runnable flush = () -> flushFormattedRun(output, textRun, from, target, true, true, config);

        try {
            for (int i = 0; i < input.length(); i++) {
                if (isFormatStart(input, i)) {
                    flush.run();
                    int next = advanceFormat(input, i);
                    output.append(input, i, next);
                    i = next - 1;
                    continue;
                }
                textRun.append(input.charAt(i));
            }
            flush.run();
            return output.toString();
        } catch (CacheMissException missed) {
            return null;
        }
    }

    private static final class CacheMissException extends RuntimeException {
    }

    /** Delivers instantly when cached; otherwise one async fetch (no double thread hop). */
    public void translatePlainFast(Player viewer, String text, Consumer<String> callback) {
        if (callback == null) {
            return;
        }
        String cached = translateIfCached(viewer, text);
        if (cached != null) {
            callback.accept(cached);
            return;
        }
        translatePlainAsync(viewer, text, callback);
    }

    /** Fetches a translation off-thread when needed, then delivers the result on the main thread. */
    public void translatePlainAsync(Player viewer, String text, Consumer<String> callback) {
        if (callback == null) {
            return;
        }
        if (viewer == null || text == null || text.isBlank()) {
            callback.accept(text);
            return;
        }
        String target = getLanguage(viewer);
        if (target.equalsIgnoreCase(registry.defaultLanguage())) {
            callback.accept(text);
            return;
        }
        if (containsFormatting(text)) {
            plugin.getAsyncExecutor().supplyAsync(() -> translateFormattedWith(viewer, text, true))
                    .thenAccept(translated -> plugin.getAsyncExecutor().sync(() -> callback.accept(translated)));
            return;
        }
        String stripped = TextUtil.stripLegacyColors(text);
        String core = TranslationWhitespace.core(stripped);
        if (core.isBlank()) {
            callback.accept(text);
            return;
        }
        String cached = chatTranslation.peekCached(core, registry.defaultLanguage(), target);
        if (cached != null) {
            callback.accept(mergePlainTranslation(text, stripped, core, cached));
            return;
        }
        FileConfiguration config = plugin.getLanguageConfig();
        plugin.getAsyncExecutor().supplyAsync(() ->
                translateTextPreservingLinks(core, registry.defaultLanguage(), target, true, false, config)
        ).thenAccept(translated -> plugin.getAsyncExecutor().sync(() ->
                callback.accept(mergePlainTranslation(text, stripped, core, translated))));
    }

    private static String mergePlainTranslation(String original, String strippedPlain, String core, String translatedCore) {
        if (translatedCore == null || translatedCore.isBlank()) {
            return original;
        }
        if (translatedCore.equals(core)) {
            return original;
        }
        String merged = TranslationWhitespace.preserveEdges(strippedPlain, translatedCore);
        String color = TextUtil.extractLastLegacyColor(original);
        if (color == null || color.isBlank()) {
            return merged;
        }
        int visibleStart = 0;
        while (visibleStart < original.length()) {
            if (original.charAt(visibleStart) == '&' || original.charAt(visibleStart) == '§') {
                visibleStart = advancePlainFormat(original, visibleStart);
                continue;
            }
            break;
        }
        return original.substring(0, visibleStart) + color + merged;
    }

    private static int advancePlainFormat(String input, int index) {
        char marker = input.charAt(index);
        if (marker == '&' || marker == '§') {
            if (index + 1 < input.length() && input.charAt(index + 1) == '#') {
                if (index + 8 <= input.length()) {
                    return index + 8;
                }
            }
            if (index + 2 <= input.length()) {
                return index + 2;
            }
        }
        return index + 1;
    }

    public String translatePlainToLanguage(String text, String sourceLanguage, String targetLanguage) {
        if (text == null || text.isBlank()) {
            return text;
        }
        String from = registry.normalize(sourceLanguage);
        String to = registry.normalize(targetLanguage);
        if (from.equals(to)) {
            return text;
        }
        String stripped = TextUtil.stripLegacyColors(text);
        String core = TranslationWhitespace.core(stripped);
        if (core.isBlank()) {
            return text;
        }
        FileConfiguration config = plugin.getLanguageConfig();
        String translated = translateTextPreservingLinks(core, from, to, false, false, config);
        if (translated.equals(core)) {
            return text;
        }
        return mergePlainTranslation(text, stripped, core, translated);
    }

    /** Native language name plus the same name in the viewer's selected language, e.g. {@code Español (Spanish)}. */
    public String languageChoiceLabel(Player viewer, LanguageDefinition language) {
        if (language == null) {
            return "";
        }
        String nativeName = language.displayName();
        String viewerLang = viewer == null ? registry.defaultLanguage() : getLanguage(viewer);
        if (language.id().equalsIgnoreCase(viewerLang)) {
            return nativeName;
        }
        String localizedName = LanguageLocales.displayLanguageName(language.id(), viewerLang);
        if (localizedName == null || localizedName.isBlank()) {
            localizedName = registry.bundleText("en", "language-name." + language.id(), nativeName);
        }
        if (localizedName.equalsIgnoreCase(nativeName)) {
            return nativeName;
        }
        return nativeName + " (" + localizedName + ")";
    }

    public String translateKey(Player viewer, String key, String fallback, String... replacements) {
        String language = viewer == null ? registry.defaultLanguage() : getLanguage(viewer);
        FileConfiguration bundle = registry.bundle(language);
        String text;
        if (bundle != null && bundle.contains(key)) {
            text = bundle.getString(key, fallback);
        } else {
            text = registry.bundleText(language, key, fallback);
            if (viewer != null && !language.equalsIgnoreCase(registry.defaultLanguage())) {
                text = containsFormatting(text)
                        ? translateFormatted(viewer, text)
                        : translatePlain(viewer, text);
            }
        }
        if (replacements != null) {
            for (int i = 0; i + 1 < replacements.length; i += 2) {
                text = text.replace(replacements[i], replacements[i + 1]);
            }
        }
        return text;
    }

    public Component translateChatComponent(Player source, Component message, Player viewer) {
        if (message == null) {
            return Component.empty();
        }
        if (viewer == null || !shouldTranslateChat(viewer)) {
            return message;
        }
        String target = getLanguage(viewer);
        if (target.equalsIgnoreCase(registry.defaultLanguage())) {
            return message;
        }
        String plain = PlainTextComponentSerializer.plainText().serialize(message);
        String core = TranslationWhitespace.core(plain);
        if (core.isBlank()) {
            return message;
        }
        FileConfiguration config = plugin.getLanguageConfig();
        String from = registry.defaultLanguage();
        String translated = translateTextPreservingLinks(core, from, target, true, false, config);
        if (translated.equals(core)) {
            return message;
        }
        return Component.text(TranslationWhitespace.preserveEdges(plain, translated)).style(message.style());
    }

    private String translateTextPreservingLinks(String core, String from, String target,
                                                boolean blocking, boolean cacheOnly,
                                                FileConfiguration config) {
        return TranslationLinks.translatePreservingLinks(core, part -> {
            String partCore = TranslationWhitespace.core(part);
            if (partCore.isEmpty() || !TranslationFilters.shouldTranslateSegment(partCore)) {
                return part;
            }
            if (cacheOnly && chatTranslation.peekCached(partCore, from, target) == null) {
                throw new CacheMissException();
            }
            String translated = blocking
                    ? chatTranslation.translateBlocking(partCore, from, target, config)
                    : chatTranslation.translate(partCore, from, target);
            return TranslationWhitespace.preserveEdges(part, translated);
        });
    }

    private void saveAsync(UUID uuid) {
        plugin.getAsyncExecutor().debouncedSave("player-languages", this::saveAll);
    }

    private void saveAll() {
        YamlConfiguration yaml = new YamlConfiguration();
        for (Map.Entry<UUID, String> entry : selectedByPlayer.entrySet()) {
            String key = entry.getKey().toString();
            yaml.set(key + ".language", entry.getValue());
            if (manualSelection.contains(entry.getKey())) {
                yaml.set(key + ".manual", true);
            }
        }
        plugin.getYamlBlobStore().saveYamlSync("player-languages", yaml);
    }
}
