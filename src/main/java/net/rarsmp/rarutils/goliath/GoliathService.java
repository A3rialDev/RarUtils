package net.rarsmp.rarutils.goliath;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.economy.EconomyService;
import net.rarsmp.rarutils.punish.Punishment;
import net.rarsmp.rarutils.voicechat.VoicePunishmentLog;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.configuration.file.FileConfiguration;

import java.security.SecureRandom;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class GoliathService {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final RarUtils plugin;
    private final ApiTokenRepository tokenRepository;
    private final DuelReplayRepository replayRepository;
    private final GoliathWebhookService webhookService;
    private final GoliathHttpServer httpServer;
    private final Map<UUID, ApiToken> playerTokens = new ConcurrentHashMap<>();
    private boolean jdbcReady;

    public GoliathService(RarUtils plugin) {
        this.plugin = plugin;
        this.tokenRepository = new ApiTokenRepository(plugin);
        this.replayRepository = new DuelReplayRepository(plugin);
        this.webhookService = new GoliathWebhookService(plugin);
        this.httpServer = new GoliathHttpServer(plugin);
    }

    public void enable() {
        try {
            tokenRepository.connect();
            replayRepository.connect();
            jdbcReady = true;
            loadPlayerTokens();
        } catch (Exception ex) {
            jdbcReady = false;
            plugin.getLogger().warning("Goliath JDBC tables unavailable, using YAML fallback for replays: "
                    + ex.getMessage());
        }
        httpServer.start();
    }

    private void loadPlayerTokens() {
        playerTokens.clear();
        if (!jdbcReady) {
            return;
        }
        try {
            playerTokens.putAll(tokenRepository.loadAllByPlayer());
        } catch (Exception ex) {
            plugin.getLogger().warning("Could not load API tokens: " + ex.getMessage());
        }
    }

    public void shutdown() {
        httpServer.stop();
    }

    public GoliathWebhookService getWebhookService() {
        return webhookService;
    }

    public void onBanIssued(Punishment punishment) {
        onPunishmentIssued(punishment);
    }

    public void onPunishmentIssued(Punishment punishment) {
        if (plugin.getDiscordLogService() != null) {
            plugin.getDiscordLogService().logPunishment(punishment);
        } else {
            webhookService.postPunishment(punishment);
        }
    }

    public void onVoicePunishmentIssued(VoicePunishmentLog log, String transcript, String matchedWord, byte[] wavBytes) {
        webhookService.postVoicePunishment(log, transcript, matchedWord, wavBytes);
    }

    /** @deprecated use {@link #onVoicePunishmentIssued(VoicePunishmentLog, String, String, byte[])} */
    public void onVoicePunishmentIssued(Punishment punishment, String transcript, String matchedWord, byte[] wavBytes) {
        if (punishment == null) {
            return;
        }
        VoicePunishmentLog log = new VoicePunishmentLog(
                punishment.getId(),
                punishment.getPlayerUuid(),
                punishment.getPlayerName(),
                punishment.getReason(),
                punishment.getStaffName(),
                punishment.getIssuedAt(),
                punishment.isPermanent() ? -1L : punishment.getExpiresAt());
        onVoicePunishmentIssued(log, transcript, matchedWord, wavBytes);
    }

    public void onChatViolation(net.rarsmp.rarutils.chatfilter.ChatViolation violation) {
        if (plugin.getDiscordLogService() != null) {
            plugin.getDiscordLogService().logChatViolation(violation);
        } else {
            webhookService.postChatViolation(violation);
        }
    }

    public void onDuelFinished(Player winner, Player loser, double wager, boolean forfeit) {
        onDuelFinished(winner, loser, wager, forfeit, null);
    }

    public void onDuelFinished(Player winner, Player loser, double wager, boolean forfeit, String replayId) {
        if (winner == null || loser == null) {
            return;
        }
        String id = replayId != null && !replayId.isBlank() ? replayId : replayRepository.nextId();
        DuelReplay replay = new DuelReplay(
                id,
                winner.getUniqueId(),
                winner.getName(),
                loser.getUniqueId(),
                loser.getName(),
                wager,
                System.currentTimeMillis(),
                forfeit
        );
        persistReplay(replay);
        EconomyService economy = plugin.getEconomyService();
        String wagerLabel = wager > 0 && economy != null ? economy.format(wager) : "None";
        webhookService.postReplay(replay, wagerLabel);
    }

    public Optional<DuelReplay> findReplay(String id) {
        try {
            if (jdbcReady) {
                return replayRepository.find(id);
            }
        } catch (Exception ignored) {
        }
        return replayRepository.findYaml(id);
    }

    public void requestToken(Player player) {
        if (findTokenFor(player.getUniqueId()).isPresent()) {
            player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 1.0f, 1.0f);
            MessageUtil.sendFeature(player, plugin.getGoliathConfig(), "already-have");
            return;
        }
        createAndShowToken(player);
    }

    public void regenerateToken(Player player) {
        revokeTokenInternal(player.getUniqueId());
        createAndShowToken(player);
    }

    public void revokeToken(Player player) {
        if (!revokeTokenInternal(player.getUniqueId())) {
            MessageUtil.sendFeature(player, plugin.getGoliathConfig(), "no-token");
            return;
        }
        player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1.0f, 1.0f);
        MessageUtil.sendFeature(player, plugin.getGoliathConfig(), "revoked");
        MessageUtil.sendFeature(player, plugin.getGoliathConfig(), "revoked-actionbar");
    }

    public Optional<ApiToken> findTokenFor(UUID playerUuid) {
        ApiToken cached = playerTokens.get(playerUuid);
        if (cached != null) {
            return Optional.of(cached);
        }
        if (!jdbcReady) {
            return Optional.empty();
        }
        try {
            Optional<ApiToken> loaded = tokenRepository.findByPlayerUuid(playerUuid);
            loaded.ifPresent(token -> playerTokens.put(playerUuid, token));
            return loaded;
        } catch (Exception ex) {
            plugin.getLogger().warning("Could not look up API token: " + ex.getMessage());
            return Optional.empty();
        }
    }

    private void createAndShowToken(Player player) {
        String token = "rar_" + randomHex(24);
        String color = pickColor();
        ApiToken apiToken = new ApiToken(token, player.getUniqueId(), player.getName(), color, System.currentTimeMillis());
        try {
            if (jdbcReady) {
                tokenRepository.deleteByPlayerUuid(player.getUniqueId());
                tokenRepository.save(apiToken);
            }
        } catch (Exception ex) {
            plugin.getLogger().warning("Could not save API token: " + ex.getMessage());
        }
        playerTokens.put(player.getUniqueId(), apiToken);
        webhookService.syncToken(apiToken);
        sendTokenMessage(player, apiToken);
    }

    private boolean revokeTokenInternal(UUID playerUuid) {
        ApiToken removed = playerTokens.remove(playerUuid);
        if (!jdbcReady) {
            return removed != null;
        }
        try {
            boolean deleted = tokenRepository.deleteByPlayerUuid(playerUuid);
            return deleted || removed != null;
        } catch (Exception ex) {
            plugin.getLogger().warning("Could not revoke API token: " + ex.getMessage());
            return removed != null;
        }
    }

    private void sendTokenMessage(Player player, ApiToken token) {
        FileConfiguration config = plugin.getGoliathConfig();
        MessageUtil.sendFeature(player, config, "generated");
        String colored = "&#" + token.colorHex() + token.token();
        String line = config.getString("messages.token-line.message", "{token}")
                .replace("{token}", colored);
        player.sendMessage(TextUtil.parseLinkLine(
                line,
                token.token(),
                token.token(),
                null,
                TextUtil.parse("&#55FF55Click to copy your API token"),
                "copy"
        ));
    }

    private void persistReplay(DuelReplay replay) {
        try {
            if (jdbcReady) {
                replayRepository.save(replay);
                return;
            }
        } catch (Exception ignored) {
        }
        replayRepository.saveYaml(replay);
    }

    private String pickColor() {
        List<String> colors = plugin.getGoliathConfig().getStringList("token-colors");
        if (colors.isEmpty()) {
            return "55AAFF";
        }
        return colors.get(RANDOM.nextInt(colors.size())).replace("#", "");
    }

    private static String randomHex(int bytes) {
        byte[] data = new byte[bytes];
        RANDOM.nextBytes(data);
        StringBuilder builder = new StringBuilder(bytes * 2);
        for (byte value : data) {
            builder.append(String.format("%02x", value));
        }
        return builder.toString();
    }
}
