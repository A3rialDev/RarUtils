package net.rarsmp.rarutils.util;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.Bukkit;

import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

public final class AsyncExecutor {

    private final RarUtils plugin;
    private ExecutorService executor;
    private ScheduledExecutorService debounceScheduler;
    private final ConcurrentHashMap<String, ScheduledFuture<?>> debounced = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Runnable> pendingSaveTasks = new ConcurrentHashMap<>();

    public AsyncExecutor(RarUtils plugin) {
        this.plugin = plugin;
    }

    public void start() {
        int configured = plugin.getConfig().getInt("async.thread-pool-size", 0);
        int poolSize = configured > 0 ? configured : Math.max(4, Runtime.getRuntime().availableProcessors());

        if (executor == null || executor.isShutdown()) {
            executor = Executors.newFixedThreadPool(poolSize, runnable -> {
                Thread thread = new Thread(runnable, "RarUtils-Async");
                thread.setDaemon(true);
                return thread;
            });
        }
        if (debounceScheduler == null || debounceScheduler.isShutdown()) {
            debounceScheduler = Executors.newSingleThreadScheduledExecutor(runnable -> {
                Thread thread = new Thread(runnable, "RarUtils-Async-Debounce");
                thread.setDaemon(true);
                return thread;
            });
        }
    }

    public void shutdown() {
        flushDebouncedSaves();
        if (debounceScheduler != null) {
            debounceScheduler.shutdownNow();
            debounceScheduler = null;
        }
        if (executor != null) {
            executor.shutdown();
            try {
                if (!executor.awaitTermination(5, TimeUnit.SECONDS)) {
                    executor.shutdownNow();
                }
            } catch (InterruptedException exception) {
                executor.shutdownNow();
                Thread.currentThread().interrupt();
            }
            executor = null;
        }
        debounced.clear();
        pendingSaveTasks.clear();
    }

    public void runAsync(Runnable task) {
        start();
        CompletableFuture.runAsync(task, executor);
    }

    public <T> CompletableFuture<T> supplyAsync(Supplier<T> supplier) {
        start();
        return CompletableFuture.supplyAsync(supplier, executor);
    }

    public void sync(Runnable task) {
        if (Bukkit.isPrimaryThread()) {
            task.run();
            return;
        }
        Bukkit.getScheduler().runTask(plugin, task);
    }

    public void debouncedSave(String key, Runnable saveTask) {
        long delayMs = Math.max(250L, plugin.getConfig().getLong("async.save-debounce-ms", 2000L));
        pendingSaveTasks.put(key, saveTask);
        ScheduledFuture<?> existing = debounced.remove(key);
        if (existing != null) {
            existing.cancel(false);
        }
        start();
        ScheduledFuture<?> future = debounceScheduler.schedule(() -> {
            debounced.remove(key);
            Runnable task = pendingSaveTasks.remove(key);
            if (task != null) {
                runAsync(task);
            }
        }, delayMs, TimeUnit.MILLISECONDS);
        debounced.put(key, future);
    }

    public void flushDebouncedSaves() {
        for (ScheduledFuture<?> future : debounced.values()) {
            future.cancel(false);
        }
        debounced.clear();
        for (Map.Entry<String, Runnable> entry : pendingSaveTasks.entrySet()) {
            try {
                entry.getValue().run();
            } catch (RuntimeException exception) {
                plugin.getLogger().warning("Failed to flush async save for " + entry.getKey() + ": " + exception.getMessage());
            }
        }
        pendingSaveTasks.clear();
    }
}
