package net.rarsmp.rarpremium;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.inject.Inject;
import com.velocitypowered.api.event.EventTask;
import com.velocitypowered.api.event.PostOrder;
import com.velocitypowered.api.event.Subscribe;
import com.velocitypowered.api.event.connection.LoginEvent;
import com.velocitypowered.api.event.connection.PreLoginEvent;
import com.velocitypowered.api.event.connection.PreLoginEvent.PreLoginComponentResult;
import com.velocitypowered.api.event.proxy.ProxyInitializeEvent;
import com.velocitypowered.api.plugin.Plugin;
import com.velocitypowered.api.plugin.annotation.DataDirectory;
import com.velocitypowered.api.proxy.Player;
import net.kyori.adventure.text.Component;
import net.rarsmp.rarpremium.util.TextUtil;
import org.slf4j.Logger;
import org.yaml.snakeyaml.Yaml;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Plugin(id = "rarpremium", name = "RarPremium", version = "1.0.0",
        description = "Proxy-side premium detection so premium users auto-login and cracked users cannot steal premium names.",
        authors = {"RarSMP"})
public final class RarPremium {

    private static final String MOJANG_API = "https://api.mojang.com/users/profiles/minecraft/";
    private static final long CACHE_TTL_MS = 6L * 60L * 60L * 1000L;
    private static final int TIMEOUT_MS = 4000;

    private enum LookupStatus {
        PREMIUM,
        CRACKED,
        UNAVAILABLE
    }

    private final Logger logger;
    private final Path dataDirectory;
    private final Map<String, CacheEntry> cache = new ConcurrentHashMap<>();
    private Map<String, Object> config = Map.of();
    private UsernameSuggestionService suggestionService;

    private record CacheEntry(LookupStatus status, UUID mojangUuid, long expiresAt) {}

    @Inject
    public RarPremium(Logger logger, @DataDirectory Path dataDirectory) {
        this.logger = logger;
        this.dataDirectory = dataDirectory;
    }

    @Subscribe
    public void onProxyInitialize(ProxyInitializeEvent event) {
        reloadConfig();
        suggestionService = new UsernameSuggestionService(name -> lookupStatus(name) == LookupStatus.PREMIUM);
        logger.info("RarPremium enabled — proxy-side premium detection active.");
    }

    @Subscribe(order = PostOrder.LAST)
    public EventTask onPreLogin(PreLoginEvent event) {
        return EventTask.async(() -> {
            String name = event.getUsername();
            if (!event.getResult().isAllowed()) {
                logger.info("[RarPremium] {} already denied by another handler, skipping.", name);
                return;
            }
            LookupStatus status = lookupStatus(name);
            switch (status) {
                case PREMIUM -> handlePremiumPreLogin(event, name);
                case CRACKED -> {
                    event.setResult(PreLoginComponentResult.forceOfflineMode());
                    logger.info("[RarPremium] {} -> cracked/offline name, allowing offline join.", name);
                }
                case UNAVAILABLE -> {
                    event.setResult(PreLoginComponentResult.denied(buildMessage("auth-unavailable")));
                    logger.warn("[RarPremium] {} -> Mojang lookup unavailable, denying join.", name);
                }
            }
        });
    }

    /**
     * Cracked clients joining with a Mojang premium username present an offline UUID in the
     * handshake. Deny them here with a friendly message instead of forcing online-mode, which
     * would fail Mojang auth and show a generic "invalid session" error.
     */
    private void handlePremiumPreLogin(PreLoginEvent event, String name) {
        UUID joiningUuid = event.getUniqueId();
        UUID offlineUuid = offlineUuidFor(name);
        UUID mojangUuid = mojangUuidFor(name);

        if (joiningUuid != null && joiningUuid.equals(offlineUuid)) {
            List<String> suggestions = suggestionService.suggest(name, suggestionCount());
            event.setResult(PreLoginComponentResult.denied(buildPremiumNameInUseMessage(name, suggestions)));
            logger.info("[RarPremium] Denied {} at pre-login — premium name with cracked/offline UUID ({} suggestions).",
                    name, suggestions.size());
            return;
        }

        if (joiningUuid != null && mojangUuid != null && joiningUuid.equals(mojangUuid)) {
            event.setResult(PreLoginComponentResult.forceOnlineMode());
            logger.info("[RarPremium] {} -> PREMIUM name with Mojang UUID, forcing online-mode.", name);
            return;
        }

        event.setResult(PreLoginComponentResult.forceOnlineMode());
        logger.info("[RarPremium] {} -> PREMIUM name, forcing online-mode (Mojang auth required).", name);
    }

    @Subscribe
    public EventTask onLogin(LoginEvent event) {
        return EventTask.async(() -> {
            Player player = event.getPlayer();
            String name = player.getUsername();
            if (lookupStatus(name) != LookupStatus.PREMIUM) {
                return;
            }
            if (!usesOfflineUuid(player.getUniqueId(), name)) {
                return;
            }
            List<String> suggestions = suggestionService.suggest(name, suggestionCount());
            logger.info("[RarPremium] Denied {} at login — premium name with cracked/offline UUID ({} suggestions).",
                    name, suggestions.size());
            event.setResult(LoginEvent.ComponentResult.denied(buildPremiumNameInUseMessage(name, suggestions)));
        });
    }

    @SuppressWarnings("unchecked")
    private void reloadConfig() {
        try {
            Files.createDirectories(dataDirectory);
            Path configPath = dataDirectory.resolve("config.yml");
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
        } catch (IOException ex) {
            logger.warn("Failed to load RarPremium config: {}", ex.getMessage());
            config = Map.of();
        }
    }

    private LookupStatus lookupStatus(String name) {
        CacheEntry entry = lookupEntry(name);
        return entry.status();
    }

    private UUID mojangUuidFor(String name) {
        return lookupEntry(name).mojangUuid();
    }

    private CacheEntry lookupEntry(String name) {
        String key = name.toLowerCase(Locale.ROOT);
        long now = System.currentTimeMillis();
        CacheEntry cached = cache.get(key);
        if (cached != null && cached.expiresAt() > now) {
            return cached;
        }
        CacheEntry resolved = queryMojang(name);
        if (resolved.status() != LookupStatus.UNAVAILABLE) {
            cache.put(key, new CacheEntry(resolved.status(), resolved.mojangUuid(), now + CACHE_TTL_MS));
            return resolved;
        }
        if (cached != null) {
            return cached;
        }
        return resolved;
    }

    private CacheEntry queryMojang(String name) {
        java.net.HttpURLConnection connection = null;
        try {
            java.net.URI uri = java.net.URI.create(MOJANG_API + java.net.URLEncoder.encode(name, StandardCharsets.UTF_8));
            connection = (java.net.HttpURLConnection) uri.toURL().openConnection();
            connection.setConnectTimeout(TIMEOUT_MS);
            connection.setReadTimeout(TIMEOUT_MS);
            connection.setRequestMethod("GET");
            int status = connection.getResponseCode();
            if (status == 200) {
                try (java.io.InputStreamReader reader = new java.io.InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8)) {
                    JsonObject object = JsonParser.parseReader(reader).getAsJsonObject();
                    if (!object.has("id")) {
                        return new CacheEntry(LookupStatus.CRACKED, null, 0L);
                    }
                    return new CacheEntry(LookupStatus.PREMIUM, parseMojangUuid(object.get("id").getAsString()), 0L);
                }
            }
            if (status == 204 || status == 404) {
                return new CacheEntry(LookupStatus.CRACKED, null, 0L);
            }
            logger.warn("Mojang returned HTTP {} for '{}'.", status, name);
            return new CacheEntry(LookupStatus.UNAVAILABLE, null, 0L);
        } catch (Exception ex) {
            logger.warn("Mojang lookup failed for '{}' ({}).", name, ex.getMessage());
            return new CacheEntry(LookupStatus.UNAVAILABLE, null, 0L);
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    private UUID parseMojangUuid(String plain) {
        return UUID.fromString(plain.replaceFirst(
                "(\\w{8})(\\w{4})(\\w{4})(\\w{4})(\\w{12})",
                "$1-$2-$3-$4-$5"
        ));
    }

    private boolean usesOfflineUuid(UUID uuid, String name) {
        return uuid.equals(offlineUuidFor(name)) || uuid.equals(offlineUuidFor(name.toLowerCase(Locale.ROOT)));
    }

    private UUID offlineUuidFor(String name) {
        return UUID.nameUUIDFromBytes(("OfflinePlayer:" + name).getBytes(StandardCharsets.UTF_8));
    }

    private Component buildPremiumNameInUseMessage(String name, List<String> suggestions) {
        Component result = Component.empty();
        result = result.append(TextUtil.parse(messageHeader())).append(Component.newline());
        for (String line : messageLines("premium-name-in-use")) {
            if (line.contains("{suggestions}")) {
                if (suggestions != null) {
                    for (String suggestion : suggestions) {
                        result = result.append(TextUtil.parse("&#FF8900▪ &#FFFFFF" + suggestion))
                                .append(Component.newline());
                    }
                }
                continue;
            }
            result = result.append(TextUtil.parse(line.replace("{name}", name == null ? "" : name)))
                    .append(Component.newline());
        }
        return result;
    }

    private Component buildMessage(String section) {
        Component result = Component.empty();
        result = result.append(TextUtil.parse(messageHeader())).append(Component.newline());
        for (String line : messageLines(section)) {
            result = result.append(TextUtil.parse(line)).append(Component.newline());
        }
        return result;
    }

    private int suggestionCount() {
        Object premium = config.get("premium");
        if (premium instanceof Map<?, ?> map) {
            Object count = map.get("suggestion-count");
            if (count instanceof Number number) {
                return Math.max(1, number.intValue());
            }
        }
        return 3;
    }

    private String messageHeader() {
        Object messages = config.get("messages");
        if (messages instanceof Map<?, ?> root) {
            Object header = root.get("header");
            if (header != null && !header.toString().isBlank()) {
                return header.toString();
            }
        }
        return "&#FF8900&lRARSMP.COM";
    }

    @SuppressWarnings("unchecked")
    private List<String> messageLines(String section) {
        Object messages = config.get("messages");
        if (!(messages instanceof Map<?, ?> root)) {
            return defaultLines(section);
        }
        Object lines = root.get(section);
        if (!(lines instanceof List<?> list)) {
            return defaultLines(section);
        }
        List<String> out = new ArrayList<>();
        for (Object line : list) {
            if (line != null) {
                out.add(line.toString());
            }
        }
        return out.isEmpty() ? defaultLines(section) : out;
    }

    private List<String> defaultLines(String section) {
        if ("premium-name-in-use".equals(section)) {
            return List.of(
                    "",
                    "&#FF5555The username &#FFFFFF{name} &#FF5555is already in use.",
                    "&#FFFFFFThat name belongs to a premium account.",
                    "",
                    "&#FFFFFFPlease choose a different username:",
                    "&#AAAAAAYou can use one of these examples:",
                    "{suggestions}",
                    "",
                    "&#AAAAAAReconnect with a different username to play."
            );
        }
        return List.of(
                "",
                "&#FF5555Could not verify your account right now.",
                "&#FFFFFFPlease try again in a moment."
        );
    }
}
