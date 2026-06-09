package net.rarsmp.rarutils.service;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.PlayerMatchUtil;
import org.bukkit.OfflinePlayer;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;

import java.io.File;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;

public final class AltService implements Listener {

    private final RarUtils plugin;
    private final Map<UUID, PlayerRecord> players = new LinkedHashMap<>();
    private final Map<String, Set<UUID>> ipIndex = new LinkedHashMap<>();
    private File storageFile;

    public AltService(RarUtils plugin) {
        this.plugin = plugin;
    }

    public void load() {
        players.clear();
        ipIndex.clear();
        storageFile = new File(plugin.getDataFolder(), "alts.yml");
        if (!storageFile.exists()) {
            return;
        }

        FileConfiguration config = YamlConfiguration.loadConfiguration(storageFile);
        if (!config.isConfigurationSection("players")) {
            return;
        }
        for (String uuidKey : config.getConfigurationSection("players").getKeys(false)) {
            UUID uuid = UUID.fromString(uuidKey);
            String name = config.getString("players." + uuidKey + ".name", "Unknown");
            List<String> ips = config.getStringList("players." + uuidKey + ".ips");
            List<String> names = config.getStringList("players." + uuidKey + ".names");
            PlayerRecord record = new PlayerRecord(uuid, name, new LinkedHashSet<>(names), new LinkedHashSet<>(ips));
            players.put(uuid, record);
            for (String ip : ips) {
                ipIndex.computeIfAbsent(ip, ignored -> new LinkedHashSet<>()).add(uuid);
            }
        }
    }

    public void save() {
        if (storageFile == null) {
            storageFile = new File(plugin.getDataFolder(), "alts.yml");
        }
        FileConfiguration config = new YamlConfiguration();
        for (PlayerRecord record : players.values()) {
            String path = "players." + record.uuid();
            config.set(path + ".name", record.latestName());
            config.set(path + ".names", new ArrayList<>(record.knownNames()));
            config.set(path + ".ips", new ArrayList<>(record.ips()));
        }
        try {
            config.save(storageFile);
        } catch (IOException exception) {
            plugin.getLogger().log(Level.WARNING, "Could not save alts.yml", exception);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onJoin(PlayerJoinEvent event) {
        if (!plugin.getFeatureManager().isEnabled("alts")) {
            return;
        }
        Player player = event.getPlayer();
        String ip = resolveIp(player);
        if (ip == null) {
            return;
        }
        recordLogin(player.getUniqueId(), player.getName(), ip);
    }

    public void recordLogin(UUID uuid, String name, String ip) {
        PlayerRecord record = players.computeIfAbsent(uuid, ignored -> new PlayerRecord(uuid, name));
        record.setLatestName(name);
        record.knownNames().add(name);
        record.ips().add(ip);
        ipIndex.computeIfAbsent(ip, ignored -> new LinkedHashSet<>()).add(uuid);
        plugin.getAsyncExecutor().debouncedSave("alts", this::save);
    }

    public UUID findUuid(String input) {
        Player online = PlayerMatchUtil.resolvePlayer(input);
        if (online != null) {
            return online.getUniqueId();
        }

        UUID unique = findUuidFromRecords(input);
        if (unique != null) {
            return unique;
        }

        if (PlayerMatchUtil.hasMultipleMatches(input)) {
            return null;
        }
        OfflinePlayer offline = Bukkit.getOfflinePlayer(input);
        if ((offline.hasPlayedBefore() || offline.isOnline()) && offline.getName() != null
                && offline.getName().equalsIgnoreCase(input)) {
            return offline.getUniqueId();
        }
        return null;
    }

    public List<String> matchKnownNames(String prefix) {
        String needle = prefix.toLowerCase(Locale.ROOT);
        LinkedHashSet<String> names = new LinkedHashSet<>();
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (player.getName().toLowerCase(Locale.ROOT).startsWith(needle)) {
                names.add(player.getName());
            }
        }
        for (PlayerRecord record : players.values()) {
            if (record.latestName().toLowerCase(Locale.ROOT).startsWith(needle)) {
                names.add(record.latestName());
            }
            for (String name : record.knownNames()) {
                if (name.toLowerCase(Locale.ROOT).startsWith(needle)) {
                    names.add(name);
                }
            }
        }
        return new ArrayList<>(names);
    }

    private UUID findUuidFromRecords(String input) {
        String needle = input.toLowerCase(Locale.ROOT);
        UUID unique = null;
        for (PlayerRecord record : players.values()) {
            if (matchesRecord(record, needle)) {
                if (unique != null && !unique.equals(record.uuid())) {
                    return null;
                }
                unique = record.uuid();
            }
        }
        return unique;
    }

    public boolean hasMultipleMatches(String input) {
        if (PlayerMatchUtil.hasMultipleMatches(input)) {
            return true;
        }
        String needle = input.toLowerCase(Locale.ROOT);
        UUID match = null;
        for (PlayerRecord record : players.values()) {
            if (matchesRecord(record, needle)) {
                if (match != null && !match.equals(record.uuid())) {
                    return true;
                }
                match = record.uuid();
            }
        }
        return false;
    }

    public AltLookup lookup(UUID uuid) {
        PlayerRecord primary = players.get(uuid);
        if (primary == null) {
            Player online = Bukkit.getPlayer(uuid);
            if (online != null) {
                return new AltLookup(uuid, online.getName(), List.of(), Map.of(), List.of());
            }
            OfflinePlayer offline = Bukkit.getOfflinePlayer(uuid);
            String name = offline.getName() != null ? offline.getName() : "Unknown";
            return new AltLookup(uuid, name, List.of(), Map.of(), List.of());
        }

        Set<UUID> linkedUuids = new LinkedHashSet<>();
        for (String ip : primary.ips()) {
            Set<UUID> linked = ipIndex.get(ip);
            if (linked != null) {
                linkedUuids.addAll(linked);
            }
        }
        linkedUuids.add(uuid);

        Map<String, List<String>> accountsByIp = new LinkedHashMap<>();
        for (String ip : primary.ips()) {
            List<String> accounts = new ArrayList<>();
            for (UUID linkedUuid : ipIndex.getOrDefault(ip, Set.of())) {
                PlayerRecord record = players.get(linkedUuid);
                if (record != null) {
                    accounts.add(record.latestName());
                }
            }
            accountsByIp.put(ip, accounts);
        }

        List<AltAccount> accounts = new ArrayList<>();
        for (UUID linkedUuid : linkedUuids) {
            PlayerRecord record = players.get(linkedUuid);
            if (record == null) {
                continue;
            }
            accounts.add(new AltAccount(
                    record.latestName(),
                    new ArrayList<>(record.knownNames()),
                    new ArrayList<>(record.ips())
            ));
        }

        return new AltLookup(uuid, primary.latestName(), new ArrayList<>(primary.ips()), accountsByIp, accounts);
    }

    private boolean matchesRecord(PlayerRecord record, String needle) {
        if (record.latestName().toLowerCase(Locale.ROOT).startsWith(needle)) {
            return true;
        }
        for (String name : record.knownNames()) {
            if (name.toLowerCase(Locale.ROOT).startsWith(needle)) {
                return true;
            }
        }
        return false;
    }

    private String resolveIp(Player player) {
        if (player.getAddress() == null) {
            return null;
        }
        InetSocketAddress address = player.getAddress();
        if (address.getAddress() == null) {
            return null;
        }
        return address.getAddress().getHostAddress();
    }

    public static final class PlayerRecord {
        private final UUID uuid;
        private String latestName;
        private final Set<String> knownNames;
        private final Set<String> ips;

        public PlayerRecord(UUID uuid, String latestName) {
            this.uuid = uuid;
            this.latestName = latestName;
            this.knownNames = new LinkedHashSet<>();
            this.ips = new LinkedHashSet<>();
            this.knownNames.add(latestName);
        }

        public PlayerRecord(UUID uuid, String latestName, Set<String> knownNames, Set<String> ips) {
            this.uuid = uuid;
            this.latestName = latestName;
            this.knownNames = knownNames;
            this.ips = ips;
        }

        public UUID uuid() {
            return uuid;
        }

        public String latestName() {
            return latestName;
        }

        public void setLatestName(String latestName) {
            this.latestName = latestName;
        }

        public Set<String> knownNames() {
            return knownNames;
        }

        public Set<String> ips() {
            return ips;
        }
    }

    public record AltAccount(String latestName, List<String> knownNames, List<String> ips) {
    }

    public record AltLookup(
            UUID uuid,
            String primaryName,
            List<String> ips,
            Map<String, List<String>> accountsByIp,
            List<AltAccount> linkedAccounts
    ) {
    }
}
