package net.rarsmp.rarutils.goliath;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.stats.LeaderboardType;
import net.rarsmp.rarutils.stats.PlayerStats;
import net.rarsmp.rarutils.stats.PlayerStatsService;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.configuration.file.FileConfiguration;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.Executors;

public final class GoliathHttpServer {

    private final RarUtils plugin;
    private HttpServer server;

    public GoliathHttpServer(RarUtils plugin) {
        this.plugin = plugin;
    }

    public void start() {
        FileConfiguration config = plugin.getGoliathConfig();
        if (!config.getBoolean("http.enabled", true)) {
            return;
        }
        try {
            String host = config.getString("http.host", "0.0.0.0");
            int port = config.getInt("http.port", 8877);
            server = HttpServer.create(new InetSocketAddress(host, port), 0);
            server.createContext("/leaderboards", this::handleLeaderboards);
            server.createContext("/player/", this::handlePlayer);
            server.setExecutor(Executors.newCachedThreadPool());
            server.start();
            plugin.getLogger().info("Goliath internal API listening on " + host + ":" + port);
        } catch (IOException ex) {
            plugin.getLogger().warning("Could not start Goliath internal API: " + ex.getMessage());
        }
    }

    public void stop() {
        if (server != null) {
            server.stop(0);
            server = null;
        }
    }

    private void handleLeaderboards(HttpExchange exchange) throws IOException {
        if (!authorize(exchange)) {
            write(exchange, 401, "{\"error\":\"Unauthorized\"}");
            return;
        }
        if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
            write(exchange, 405, "{\"error\":\"Method not allowed\"}");
            return;
        }
        String query = exchange.getRequestURI().getRawQuery();
        String category = readQuery(query, "category", "player-kills");
        int limit = Math.min(100, Math.max(1, parseInt(readQuery(query, "limit", "10"), 10)));
        LeaderboardType type = resolveType(category);
        if (type == null) {
            write(exchange, 400, "{\"error\":\"Unknown category\"}");
            return;
        }
        PlayerStatsService statsService = plugin.getPlayerStatsService();
        if (statsService == null) {
            write(exchange, 503, "{\"error\":\"Stats unavailable\"}");
            return;
        }
        List<PlayerStats> top = statsService.top(type, limit);
        StringBuilder json = new StringBuilder("{\"category\":\"").append(type.key()).append("\",\"entries\":[");
        for (int i = 0; i < top.size(); i++) {
            PlayerStats entry = top.get(i);
            if (i > 0) {
                json.append(',');
            }
            json.append('{')
                    .append(GoliathJson.string("uuid", entry.uuid().toString())).append(',')
                    .append(GoliathJson.string("name", entry.name())).append(',')
                    .append(GoliathJson.number("rank", i + 1L)).append(',')
                    .append(GoliathJson.string("value", statsService.formatValue(type, entry)))
                    .append('}');
        }
        json.append("]}");
        write(exchange, 200, json.toString());
    }

    private void handlePlayer(HttpExchange exchange) throws IOException {
        if (!authorize(exchange)) {
            write(exchange, 401, "{\"error\":\"Unauthorized\"}");
            return;
        }
        if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
            write(exchange, 405, "{\"error\":\"Method not allowed\"}");
            return;
        }
        String path = exchange.getRequestURI().getPath();
        String name = path.substring("/player/".length());
        if (name.isBlank()) {
            write(exchange, 400, "{\"error\":\"Player name required\"}");
            return;
        }
        PlayerStatsService statsService = plugin.getPlayerStatsService();
        if (statsService == null) {
            write(exchange, 503, "{\"error\":\"Stats unavailable\"}");
            return;
        }
        OfflinePlayer offline = Bukkit.getOfflinePlayer(name);
        PlayerStats stats = statsService.get(offline.getUniqueId());
        if (stats == null) {
            write(exchange, 404, "{\"error\":\"Player not found\"}");
            return;
        }
        String json = "{" +
                GoliathJson.string("uuid", stats.uuid().toString()) + "," +
                GoliathJson.string("name", stats.name()) + "," +
                GoliathJson.number("playerKills", stats.playerKills()) + "," +
                GoliathJson.number("mobKills", stats.mobKills()) + "," +
                GoliathJson.number("deaths", stats.deaths()) + "," +
                GoliathJson.number("playtimeSeconds", stats.playtimeSeconds()) + "," +
                GoliathJson.number("blocksBroken", stats.blocksBroken()) +
                "}";
        write(exchange, 200, json);
    }

    private boolean authorize(HttpExchange exchange) {
        String secret = plugin.getGoliathConfig().getString("webhook.shared-secret", "");
        String provided = exchange.getRequestHeaders().getFirst("X-Goliath-Secret");
        return secret != null && !secret.isBlank() && secret.equals(provided);
    }

    private static LeaderboardType resolveType(String key) {
        return LeaderboardType.fromKey(key);
    }

    private static String readQuery(String query, String key, String fallback) {
        if (query == null || query.isBlank()) {
            return fallback;
        }
        for (String part : query.split("&")) {
            String[] kv = part.split("=", 2);
            if (kv.length == 2 && kv[0].equalsIgnoreCase(key)) {
                return kv[1];
            }
        }
        return fallback;
    }

    private static int parseInt(String value, int fallback) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException ex) {
            return fallback;
        }
    }

    private static void write(HttpExchange exchange, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream stream = exchange.getResponseBody()) {
            stream.write(bytes);
        }
    }
}
