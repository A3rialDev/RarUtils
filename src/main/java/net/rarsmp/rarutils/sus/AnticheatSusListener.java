package net.rarsmp.rarutils.sus;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.server.PluginEnableEvent;
import org.bukkit.plugin.EventExecutor;
import org.bukkit.plugin.Plugin;

import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Hooks anticheat flag events at runtime (no compile-time dependency on Vulcan/Grim/Matrix).
 */
public final class AnticheatSusListener implements Listener {

    private static final String[] GRIM_EVENTS = {
            "ac.grim.grimac.api.event.FlagEvent",
            "ac.grim.grimac.api.event.GrimFlagEvent",
    };

    private static final String[] MATRIX_EVENTS = {
            "me.rerere.matrix.api.events.PlayerViolationEvent",
    };

    private final RarUtils plugin;
    private final Map<String, Long> vulcanCooldownMs = new ConcurrentHashMap<>();
    private final ExploitFixerSusHook exploitFixerHook;
    private int vulcanHooksRegistered;
    private int grimHooksRegistered;
    private int matrixHooksRegistered;

    public AnticheatSusListener(RarUtils plugin) {
        this.plugin = plugin;
        this.exploitFixerHook = new ExploitFixerSusHook(plugin);
    }

    public void registerHooks() {
        registerVulcanHooks();
        registerGrimHooks();
        registerMatrixHooks();
        exploitFixerHook.registerHooks();
        logIntegrationStatus();
    }

    @EventHandler
    public void onPluginEnable(PluginEnableEvent event) {
        String name = event.getPlugin().getName();
        if ("Vulcan".equalsIgnoreCase(name)) {
            registerVulcanHooks();
            logIntegrationStatus();
            return;
        }
        if ("ExploitFixer".equalsIgnoreCase(name)) {
            exploitFixerHook.registerHooks();
            logIntegrationStatus();
            return;
        }
        if ("GrimAC".equalsIgnoreCase(name)) {
            registerGrimHooks();
            return;
        }
        if ("Matrix".equalsIgnoreCase(name)) {
            registerMatrixHooks();
        }
    }

    private void registerVulcanHooks() {
        if (!plugin.getSusConfig().getBoolean("anticheat.vulcan", true)) {
            return;
        }
        Plugin vulcan = AnticheatBridge.vulcanPlugin();
        if (vulcan == null) {
            return;
        }
        ClassLoader loader = AnticheatBridge.loader(vulcan);
        for (String eventClassName : AnticheatBridge.vulcanEventClassNames()) {
            if (hook(loader, eventClassName, this::handleVulcanEvent)) {
                vulcanHooksRegistered++;
            }
        }
    }

    private void registerGrimHooks() {
        if (!plugin.getSusConfig().getBoolean("anticheat.grim", true)) {
            return;
        }
        Plugin grim = Bukkit.getPluginManager().getPlugin("GrimAC");
        if (grim == null || !grim.isEnabled()) {
            return;
        }
        ClassLoader loader = AnticheatBridge.loader(grim);
        for (String eventClassName : GRIM_EVENTS) {
            if (hook(loader, eventClassName, event -> handleGenericEvent(event, "Grim"))) {
                grimHooksRegistered++;
            }
        }
    }

    private void registerMatrixHooks() {
        if (!plugin.getSusConfig().getBoolean("anticheat.matrix", true)) {
            return;
        }
        Plugin matrix = Bukkit.getPluginManager().getPlugin("Matrix");
        if (matrix == null || !matrix.isEnabled()) {
            return;
        }
        ClassLoader loader = AnticheatBridge.loader(matrix);
        for (String eventClassName : MATRIX_EVENTS) {
            if (hook(loader, eventClassName, event -> handleGenericEvent(event, "Matrix"))) {
                matrixHooksRegistered++;
            }
        }
    }

    private boolean hook(ClassLoader loader, String eventClassName, EventConsumer consumer) {
        try {
            @SuppressWarnings("unchecked")
            Class<? extends Event> eventClass = (Class<? extends Event>) Class.forName(eventClassName, false, loader);
            EventExecutor executor = (listener, event) -> consumer.accept(event);
            Bukkit.getPluginManager().registerEvent(
                    eventClass, this, EventPriority.MONITOR, executor, plugin, false);
            return true;
        } catch (ReflectiveOperationException ignored) {
            return false;
        }
    }

    private void handleVulcanEvent(Event event) {
        SuspicionService service = plugin.getSuspicionService();
        if (service == null || !plugin.getSusConfig().getBoolean("anticheat.vulcan", true)) {
            return;
        }
        Player player = AnticheatBridge.resolvePlayer(event);
        if (player == null) {
            return;
        }
        String check = AnticheatBridge.resolveVulcanCheckName(event);
        if (!shouldFlagVulcan(player.getUniqueId(), check)) {
            return;
        }
        int vl = AnticheatBridge.resolveVulcanVl(event);
        if (plugin.getSusConfig().getBoolean("anticheat.vulcan-silent", true)) {
            service.flagAnticheat(player, "Vulcan", check, vl);
        } else {
            service.flag(player, vl >= 0 ? "Vulcan: " + check + " (" + vl + " VL)" : "Vulcan: " + check);
        }
    }

    private void handleGenericEvent(Event event, String source) {
        SuspicionService service = plugin.getSuspicionService();
        if (service == null) {
            return;
        }
        Player player = AnticheatBridge.resolvePlayer(event);
        if (player == null) {
            return;
        }
        String check = AnticheatBridge.resolveVulcanCheckName(event);
        service.flag(player, source + ": " + check);
    }

    private boolean shouldFlagVulcan(java.util.UUID playerId, String check) {
        String key = playerId + "|" + check.toLowerCase(Locale.ROOT);
        long now = System.currentTimeMillis();
        long cooldown = Math.max(1000L, plugin.getSusConfig().getLong("anticheat.vulcan-flag-cooldown-ms", 5000L));
        Long last = vulcanCooldownMs.get(key);
        if (last != null && now - last < cooldown) {
            return false;
        }
        vulcanCooldownMs.put(key, now);
        return true;
    }

    private void logIntegrationStatus() {
        if (plugin.getSuspicionService() == null) {
            return;
        }
        Plugin vulcan = AnticheatBridge.vulcanPlugin();
        if (vulcan != null) {
            plugin.getLogger().info("Sus Vulcan integration: "
                    + (vulcanHooksRegistered > 0 ? vulcanHooksRegistered + " event hook(s)" : "poll-only (enable-api in Vulcan config)"));
        }
        Plugin exploitFixer = AnticheatBridge.exploitFixerPlugin();
        if (exploitFixer != null && exploitFixerHook.isRegistered()) {
            plugin.getLogger().info("Sus ExploitFixer integration enabled.");
        }
    }

    @FunctionalInterface
    private interface EventConsumer {
        void accept(Event event);
    }
}
