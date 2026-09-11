package net.rarsmp.rarutils.punish;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.security.SecureRandom;
import java.util.*;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

public class PunishmentManager {

    private static final SecureRandom ID_RANDOM = new SecureRandom();
    private static final char[] ID_CHARS = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789".toCharArray();
    private static final int ID_LENGTH = 7;

    private final RarUtils plugin;
    private FileConfiguration dataConfig;

    private final Map<String, Punishment> byId = new LinkedHashMap<>();

    private final Map<UUID, List<String>> byPlayer = new HashMap<>();

    private final AtomicInteger counter = new AtomicInteger(1);

    public PunishmentManager(RarUtils plugin) {
        this.plugin = plugin;
        load();
    }

    private void load() {
        dataConfig = plugin.getYamlBlobStore().loadYaml("punishments", "data/punishments.yml");

        byId.clear();
        byPlayer.clear();

        ConfigurationSection root = dataConfig.getConfigurationSection("punishments");
        if (root == null) return;

        int maxId = 0;
        for (String id : root.getKeys(false)) {
            ConfigurationSection s = root.getConfigurationSection(id);
            if (s == null) continue;

            PunishType type = PunishType.fromString(s.getString("type", "BAN"));
            if (type == null) type = PunishType.BAN;

            Punishment p = new Punishment(
                id,
                UUID.fromString(s.getString("uuid")),
                s.getString("name", "Unknown"),
                type,
                s.getString("reason", "No reason"),
                UUID.fromString(s.getString("staff-uuid", "00000000-0000-0000-0000-000000000000")),
                s.getString("staff-name", "Console"),
                s.getLong("issued-at"),
                s.getLong("expires-at", -1),
                s.getBoolean("active", true),
                s.getStringList("notes")
            );
            index(p);

            int parsed = parseIdNumber(id);
            if (parsed > maxId) {
                maxId = parsed;
            }
        }
        counter.set(maxId + 1);
    }

    public void save() {
        dataConfig.set("punishments", null);
        for (Punishment p : byId.values()) {
            String path = "punishments." + p.getId();
            dataConfig.set(path + ".uuid",       p.getPlayerUuid().toString());
            dataConfig.set(path + ".name",        p.getPlayerName());
            dataConfig.set(path + ".type",        p.getType().name());
            dataConfig.set(path + ".reason",      p.getReason());
            dataConfig.set(path + ".staff-uuid",  p.getStaffUuid().toString());
            dataConfig.set(path + ".staff-name",  p.getStaffName());
            dataConfig.set(path + ".issued-at",   p.getIssuedAt());
            dataConfig.set(path + ".expires-at",  p.getExpiresAt());
            dataConfig.set(path + ".active",      p.isActive());
            dataConfig.set(path + ".notes",       p.getNotes());
        }
        plugin.getYamlBlobStore().saveYamlSync("punishments", dataConfig);
    }

    public void saveAsync() {
        plugin.getAsyncExecutor().debouncedSave("punishments", this::save);
    }

    public void saveSync() { save(); }

    public Punishment issue(UUID playerUuid, String playerName, PunishType type,
                            String reason, UUID staffUuid, String staffName, long expiresAt) {
        return issue(playerUuid, playerName, type, reason, staffUuid, staffName, expiresAt, true);
    }

    public Punishment issue(UUID playerUuid, String playerName, PunishType type,
                            String reason, UUID staffUuid, String staffName, long expiresAt,
                            boolean broadcast) {
        String id = nextPunishmentId();
        Punishment p = new Punishment(id, playerUuid, playerName, type, reason,
                                      staffUuid, staffName, expiresAt);
        index(p);
        saveAsync();
        if (broadcast) {
            maybeBroadcastIssue(p);
        }
        return p;
    }

    private void maybeBroadcastIssue(Punishment p) {
        if (plugin.getGoliathService() != null) {
            plugin.getGoliathService().onPunishmentIssued(p);
        } else if (plugin.getDiscordLogService() != null) {
            plugin.getDiscordLogService().logPunishment(p);
        }
    }

    /**
     * Apply punishment received from another backend (same id across network).
     */
    public void applyRemotePunishment(Punishment remote) {
        Punishment old = byId.remove(remote.getId());
        if (old != null) {
            List<String> ids = byPlayer.get(old.getPlayerUuid());
            if (ids != null) {
                ids.remove(remote.getId());
            }
        }
        index(remote);
        bumpCounterFromId(remote.getId());
        saveAsync();
        Bukkit.getScheduler().runTask(plugin, () -> maybeKickForSyncedBan(remote));
    }

    /** If a ban/blacklist arrived from the network while the player is online, remove them. */
    private void maybeKickForSyncedBan(Punishment remote) {
        if (remote.getType() != PunishType.BAN && remote.getType() != PunishType.BLACKLIST) {
            return;
        }
        if (!remote.isActive() || remote.isExpired()) return;
        Player p = Bukkit.getPlayer(remote.getPlayerUuid());
        if (p == null || !p.isOnline()) return;
        if (plugin.isPunishBypass(p)) return;
        p.kick(BanScreen.build(remote, plugin));
    }

    public boolean revoke(String id, String revokedBy) {
        return revoke(id, revokedBy, true);
    }

    /**
     * @param broadcastToNetwork when true and sync is enabled, notifies other backends
     */
    public boolean revoke(String id, String revokedBy, boolean broadcastToNetwork) {
        Punishment p = byId.get(id);
        if (p == null || !p.isActive()) return false;
        p.setActive(false);
        p.addNote("Revoked by " + revokedBy + " on " + p.getFormattedIssuedAt());
        saveAsync();
        return true;
    }

    public void applyRemoteRevoke(String id, String revokedBy) {
        Punishment p = byId.get(id);
        if (p == null || !p.isActive()) return;
        p.setActive(false);
        p.addNote("Revoked by " + revokedBy + " (network sync)");
        saveAsync();
    }

    private void bumpCounterFromId(String id) {
        int parsed = parseIdNumber(id);
        if (parsed > 0) {
            counter.updateAndGet(c -> Math.max(c, parsed + 1));
        }
    }

    private String nextPunishmentId() {
        String id;
        do {
            char[] code = new char[ID_LENGTH];
            for (int i = 0; i < ID_LENGTH; i++) {
                code[i] = ID_CHARS[ID_RANDOM.nextInt(ID_CHARS.length)];
            }
            id = "#" + new String(code);
        } while (byId.containsKey(id));
        return id;
    }

    private static int parseIdNumber(String id) {
        if (id == null || id.isBlank()) {
            return 0;
        }
        try {
            if (id.startsWith("P-")) {
                return Integer.parseInt(id.substring(2));
            }
            if (id.startsWith("#")) {
                return Integer.parseInt(id.substring(1), 16);
            }
        } catch (NumberFormatException ignored) {
        }
        return 0;
    }

    public boolean extend(String id, long extraMs) {
        Punishment p = byId.get(id);
        if (p == null || !p.isActive()) return false;
        p.extend(extraMs);
        saveAsync();
        return true;
    }

    public boolean makePermanent(String id) {
        Punishment p = byId.get(id);
        if (p == null || !p.isActive()) return false;
        p.makePermanent();
        saveAsync();
        return true;
    }

    public boolean addNote(String id, String note) {
        Punishment p = byId.get(id);
        if (p == null) return false;
        p.addNote(note);
        saveAsync();
        return true;
    }

    public Punishment getById(String id) { return byId.get(id); }

    public Punishment findByIdentifier(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String trimmed = raw.trim();
        String normalized = normalizeIdentifier(trimmed);
        if (normalized != null) {
            Punishment match = byId.get(normalized);
            if (match != null) {
                return match;
            }
        }
        return byId.get(trimmed);
    }

    public String normalizeIdentifier(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String trimmed = raw.trim();
        if (trimmed.startsWith("P-")) {
            return trimmed;
        }
        if (trimmed.startsWith("#")) {
            return trimmed.toUpperCase(Locale.ROOT);
        }
        if (trimmed.matches("(?i)[0-9a-f]+")) {
            return "#" + trimmed.toUpperCase(Locale.ROOT);
        }
        return null;
    }

    public boolean matchesCheckType(Punishment punishment, PunishType checkType) {
        if (punishment == null) {
            return false;
        }
        if (punishment.getType() == checkType) {
            return true;
        }
        return checkType == PunishType.BAN && punishment.getType() == PunishType.BLACKLIST;
    }

    public List<Punishment> getForPlayer(UUID uuid) {
        List<String> ids = byPlayer.getOrDefault(uuid, Collections.emptyList());
        List<Punishment> list = new ArrayList<>(ids.size());
        for (int i = ids.size() - 1; i >= 0; i--) {
            Punishment p = byId.get(ids.get(i));
            if (p != null) list.add(p);
        }
        return list;
    }

    public boolean isBanned(UUID uuid) {
        return getActiveBan(uuid) != null;
    }

    public boolean isBlacklisted(UUID uuid) {
        return getActivePunishment(uuid, PunishType.BLACKLIST) != null;
    }

    public boolean isMuted(UUID uuid) {
        return getActivePunishment(uuid, PunishType.MUTE) != null;
    }

    public Punishment getActiveBan(UUID uuid) {
        Punishment bl = getActivePunishment(uuid, PunishType.BLACKLIST);
        if (bl != null) return bl;
        return getActivePunishment(uuid, PunishType.BAN);
    }

    public Punishment getActiveBlacklist(UUID uuid) { return getActivePunishment(uuid, PunishType.BLACKLIST); }
    public Punishment getActiveMute(UUID uuid)      { return getActivePunishment(uuid, PunishType.MUTE);      }

    public int countIssuedPunishments(UUID uuid, PunishType type) {
        return countIssuedPunishments(uuid, type, null);
    }

    public int countIssuedPunishments(UUID uuid, PunishType type, String reasonContains) {
        List<String> ids = byPlayer.get(uuid);
        if (ids == null) {
            return 0;
        }
        int count = 0;
        for (String id : ids) {
            Punishment p = byId.get(id);
            if (p == null || p.getType() != type) {
                continue;
            }
            if (reasonContains != null && !reasonContains.isBlank()) {
                String reason = p.getReason() == null ? "" : p.getReason();
                if (!reason.toLowerCase(Locale.ROOT).contains(reasonContains.toLowerCase(Locale.ROOT))) {
                    continue;
                }
            }
            count++;
        }
        return count;
    }

    public int countActiveWarns(UUID uuid) {
        List<String> ids = byPlayer.get(uuid);
        if (ids == null) {
            return 0;
        }
        int count = 0;
        for (String id : ids) {
            Punishment p = byId.get(id);
            if (p != null && p.getType() == PunishType.WARN && p.isActive() && !p.isExpired()) {
                count++;
            }
        }
        return count;
    }

    public Punishment getActivePunishment(UUID uuid, PunishType type) {
        List<String> ids = byPlayer.get(uuid);
        if (ids == null) return null;
        for (String id : ids) {
            Punishment p = byId.get(id);
            if (p != null && p.getType() == type && p.isActive() && !p.isExpired())
                return p;
        }
        return null;
    }

    public Punishment getActivePunishmentByName(String playerName, PunishType type) {
        if (playerName == null || playerName.isBlank()) {
            return null;
        }
        String needle = playerName.toLowerCase(Locale.ROOT);
        return byId.values().stream()
                .filter(p -> p.isActive() && !p.isExpired())
                .filter(p -> p.getType() == type)
                .filter(p -> p.getPlayerName() != null && p.getPlayerName().toLowerCase(Locale.ROOT).equals(needle))
                .findFirst()
                .orElse(null);
    }

    public List<Punishment> query(PunishType typeFilter, boolean activeOnly, String search) {
        String lowerSearch = search != null && !search.isBlank() ? search.toLowerCase() : null;
        return byId.values().stream()
                .filter(p -> typeFilter == null || p.getType() == typeFilter)
                .filter(p -> !activeOnly || (p.isActive() && !p.isExpired()))
                .filter(p -> lowerSearch == null || p.getPlayerName().toLowerCase().contains(lowerSearch))
                .sorted(Comparator.comparingLong(Punishment::getIssuedAt).reversed())
                .collect(Collectors.toList());
    }

    public Collection<Punishment> getAll() { return byId.values(); }

    private void index(Punishment p) {
        byId.put(p.getId(), p);
        byPlayer.computeIfAbsent(p.getPlayerUuid(), k -> new ArrayList<>()).add(p.getId());
    }
}
