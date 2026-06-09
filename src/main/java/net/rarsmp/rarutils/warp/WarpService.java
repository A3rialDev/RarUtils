package net.rarsmp.rarutils.warp;

import net.rarsmp.rarutils.RarUtils;

import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

public final class WarpService {

    private final RarUtils plugin;
    private final WarpRepository repository;
    private final ConcurrentHashMap<String, Warp> warps = new ConcurrentHashMap<>();

    public WarpService(RarUtils plugin, WarpRepository repository) {
        this.plugin = plugin;
        this.repository = repository;
    }

    public void connect() throws Exception {
        repository.connect();
    }

    public CompletableFuture<Void> loadWarps() {
        return repository.loadAll().thenAccept(loaded -> {
            warps.clear();
            for (Warp warp : loaded) {
                warps.put(warp.getName(), warp);
            }
        });
    }

    public CompletableFuture<Void> createWarp(Warp warp) {
        warps.put(warp.getName(), warp);
        return repository.saveWarp(warp);
    }

    public CompletableFuture<Void> deleteWarp(String name) {
        warps.remove(name.toLowerCase());
        return repository.deleteWarp(name);
    }

    public Optional<Warp> getWarp(String name) {
        return Optional.ofNullable(warps.get(name.toLowerCase()));
    }

    public Collection<Warp> getWarps() {
        return Collections.unmodifiableCollection(warps.values());
    }

    public List<String> getWarpNamesSorted() {
        return warps.keySet().stream().sorted().toList();
    }

    public void shutdown() {
        repository.close();
    }

    public String serverName() {
        return plugin.getDatabaseService().getServerName();
    }
}
