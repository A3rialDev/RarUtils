package net.rarsmp.rarutils.home;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

public final class HomeService {

    private final RarUtils plugin;
    private final HomeRepository repository;
    private final Map<UUID, List<Home>> cache = new ConcurrentHashMap<>();
    private final Map<UUID, String> renamingPlayers = new ConcurrentHashMap<>();

    public HomeService(RarUtils plugin, HomeRepository repository) {
        this.plugin = plugin;
        this.repository = repository;
    }

    public void connect() throws Exception {
        repository.connect();
    }

    public CompletableFuture<Void> loadPlayer(UUID uuid) {
        return repository.loadForPlayer(uuid).thenAccept(homes -> cache.put(uuid, new ArrayList<>(homes)));
    }

    public void preloadOnlinePlayers() {
        for (Player player : plugin.getServer().getOnlinePlayers()) {
            loadPlayer(player.getUniqueId());
        }
    }

    public List<String> getHomeNames(UUID uuid) {
        return getHomes(uuid).stream().map(Home::getName).toList();
    }

    public List<Home> getHomes(UUID uuid) {
        return new ArrayList<>(cache.getOrDefault(uuid, List.of()));
    }

    public Optional<Home> getHome(UUID uuid, String name) {
        return getHomes(uuid).stream().filter(h -> HomeNameUtil.matches(h.getName(), name)).findFirst();
    }

    public boolean hasHome(UUID uuid, String name) {
        return getHome(uuid, name).isPresent();
    }

    public int getHomeCount(UUID uuid) {
        return getHomes(uuid).size();
    }

    public int getPlayerLimit(Player player) {
        return resolveLimit(player);
    }

    public int getPlayerLimit(UUID uuid) {
        Player online = Bukkit.getPlayer(uuid);
        if (online != null) {
            return resolveLimit(online);
        }
        return plugin.getHomesConfig().getInt("settings.max-limit", 5);
    }

    private int resolveLimit(Player player) {
        FileConfiguration config = plugin.getHomesConfig();
        int defaultLimit = config.getInt("settings.default-limit", 3);
        int maxLimit = config.getInt("settings.max-limit", 5);
        for (int i = maxLimit; i >= defaultLimit; i--) {
            if (player.hasPermission("rarutils.homes.limit." + i)) {
                return i;
            }
        }
        return defaultLimit;
    }

    public void populateCache(UUID uuid, List<Home> homes) {
        cache.put(uuid, new ArrayList<>(homes));
    }

    public boolean isBlockedWorld(String worldName) {
        return plugin.getHomesConfig().getStringList("settings.blocked-worlds").contains(worldName);
    }

    public CompletableFuture<Void> setHome(Player player, String name) {
        Home home = Home.fromLocation(player.getUniqueId(), name, player.getLocation());
        cache.computeIfAbsent(player.getUniqueId(), ignored -> new ArrayList<>());
        List<Home> homes = cache.get(player.getUniqueId());
        homes.removeIf(h -> HomeNameUtil.matches(h.getName(), name));
        homes.add(home);
        return repository.saveHome(home);
    }

    public CompletableFuture<Void> deleteHome(UUID uuid, String name) {
        List<Home> homes = cache.get(uuid);
        if (homes != null) {
            homes.removeIf(h -> HomeNameUtil.matches(h.getName(), name));
        }
        return repository.deleteHome(uuid, name);
    }

    public CompletableFuture<Void> renameHome(UUID uuid, String oldName, String newName) {
        List<Home> homes = cache.get(uuid);
        if (homes != null) {
            for (int i = 0; i < homes.size(); i++) {
                Home home = homes.get(i);
                if (HomeNameUtil.matches(home.getName(), oldName)) {
                    Home renamed = new Home(uuid, newName, home.getWorldName(),
                            home.getX(), home.getY(), home.getZ(), home.getYaw(), home.getPitch());
                    homes.set(i, renamed);
                    break;
                }
            }
        }
        return repository.renameHome(uuid, oldName, newName);
    }

    public void beginRenaming(UUID uuid, String homeName) {
        renamingPlayers.put(uuid, homeName);
    }

    public Optional<String> takeRenaming(UUID uuid) {
        return Optional.ofNullable(renamingPlayers.remove(uuid));
    }

    public boolean isRenaming(UUID uuid) {
        return renamingPlayers.containsKey(uuid);
    }

    public CompletableFuture<List<Home>> fetchHomes(UUID uuid) {
        List<Home> cached = cache.get(uuid);
        if (cached != null) {
            return CompletableFuture.completedFuture(new ArrayList<>(cached));
        }
        return repository.loadForPlayer(uuid);
    }

    public void evict(UUID uuid) {
        cache.remove(uuid);
        renamingPlayers.remove(uuid);
    }

    public void shutdown() {
        cache.clear();
        renamingPlayers.clear();
        repository.close();
    }
}
