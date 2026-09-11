package net.rarsmp.rarutils.util;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.Bukkit;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

public final class AsyncExecutor {

    /** Keys debounced for side effects (not data saves) — dropped on plugin disable. */
    private static final Set<String> NON_SAVE_DEBOUNCE_KEYS = Set.of("leaderboard-ranks");

    private final RarUtils plugin;
    private ExecutorService executor;
    private ScheduledExecutorService debounceScheduler;
    private final ConcurrentHashMap<String, ScheduledFuture<?>> debounced = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Runnable> pendingSaveTasks = new ConcurrentHashMap<>();

    private volatile long saveDebounceMs = 2000L;
    private volatile boolean shuttingDown;

    public AsyncExecutor(RarUtils plugin) {
        this.plugin = plugin;
    }

    public void reloadSettings() {
        saveDebounceMs = Math.max(250L, plugin.getConfig().getLong("async.save-debounce-ms", 2000L));
    }

    public void start() {
        if (shuttingDown) {
            return;
        }
        reloadSettings();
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

    /** Call at the start of {@code onDisable} before flushing saves. */
    public void beginShutdown() {
        shuttingDown = true;
        for (ScheduledFuture<?> future : debounced.values()) {
            future.cancel(false);
        }
        debounced.clear();
        for (String key : NON_SAVE_DEBOUNCE_KEYS) {
            pendingSaveTasks.remove(key);
        }
    }

    public void shutdown() {
        beginShutdown();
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
        if (shuttingDown) {
            return;
        }
        start();
        CompletableFuture.runAsync(task, executor);
    }

    public <T> CompletableFuture<T> supplyAsync(Supplier<T> supplier) {
        if (shuttingDown) {
            return CompletableFuture.completedFuture(null);
        }
        start();
        return CompletableFuture.supplyAsync(supplier, executor);
    }

    public void sync(Runnable task) {
        if (shuttingDown || !plugin.isEnabled()) {
            return;
        }
        if (Bukkit.isPrimaryThread()) {
            task.run();
            return;
        }
        try {
            Bukkit.getScheduler().runTask(plugin, task);
        } catch (IllegalStateException | org.bukkit.plugin.IllegalPluginAccessException ignored) {
            // Plugin is disabling — skip work that must run on the main thread.
        }
    }

    public void debouncedSave(String key, Runnable saveTask) {
        if (shuttingDown) {
            return;
        }
        if (NON_SAVE_DEBOUNCE_KEYS.contains(key)) {
            debouncedRun(key, saveTask);
            return;
        }
        long delayMs = saveDebounceMs;
        pendingSaveTasks.put(key, saveTask);
        ScheduledFuture<?> existing = debounced.remove(key);
        if (existing != null) {
            existing.cancel(false);
        }
        start();
        ScheduledFuture<?> future = debounceScheduler.schedule(() -> {
            debounced.remove(key);
            if (shuttingDown) {
                pendingSaveTasks.remove(key);
                return;
            }
            Runnable task = pendingSaveTasks.remove(key);
            if (task != null) {
                runAsync(task);
            }
        }, delayMs, TimeUnit.MILLISECONDS);
        debounced.put(key, future);
    }

    /** Debounced side-effect work (not persisted on disable). */
    private void debouncedRun(String key, Runnable task) {
        if (shuttingDown) {
            return;
        }
        long delayMs = saveDebounceMs;
        pendingSaveTasks.put(key, task);
        ScheduledFuture<?> existing = debounced.remove(key);
        if (existing != null) {
            existing.cancel(false);
        }
        start();
        ScheduledFuture<?> future = debounceScheduler.schedule(() -> {
            if (shuttingDown) {
                debounced.remove(key);
                pendingSaveTasks.remove(key);
                return;
            }
            debounced.remove(key);
            Runnable pending = pendingSaveTasks.remove(key);
            if (pending != null) {
                runAsync(pending);
            }
        }, delayMs, TimeUnit.MILLISECONDS);
        debounced.put(key, future);
    }

    public void flushDebouncedSaves() {
        for (ScheduledFuture<?> future : debounced.values()) {
            future.cancel(false);
        }
        debounced.clear();
        for (String key : NON_SAVE_DEBOUNCE_KEYS) {
            pendingSaveTasks.remove(key);
        }
        List<Runnable> tasks = new ArrayList<>(pendingSaveTasks.values());
        pendingSaveTasks.clear();
        if (tasks.isEmpty()) {
            return;
        }
        if (executor != null && !executor.isShutdown()) {
            CompletableFuture<?>[] futures = tasks.stream()
                    .map(task -> CompletableFuture.runAsync(task, executor))
                    .toArray(CompletableFuture[]::new);
            CompletableFuture.allOf(futures).join();
            return;
        }
        for (Runnable task : tasks) {
            try {
                task.run();
            } catch (RuntimeException exception) {
                plugin.getLogger().warning("Failed to flush async save: " + exception.getMessage());
            }
        }
    }
}
