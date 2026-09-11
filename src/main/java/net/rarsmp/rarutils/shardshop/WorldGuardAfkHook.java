package net.rarsmp.rarutils.shardshop;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public final class WorldGuardAfkHook {

    private final RarUtils plugin;
    private boolean pluginPresent;
    private boolean flagRegistered;
    private String registeredFlagName;
    private Object afkFlag;

    public WorldGuardAfkHook(RarUtils plugin) {
        this.plugin = plugin;
        this.pluginPresent = Bukkit.getPluginManager().getPlugin("WorldGuard") != null;
    }

    private volatile Set<String> cachedRegionNames = Set.of("afk");
    private volatile boolean cachedMatchRegionName = true;
    private volatile boolean cachedMatchFlag = true;

    public void reloadCache() {
        pluginPresent = Bukkit.getPluginManager().getPlugin("WorldGuard") != null;
        if (plugin.getShardshopConfig() == null) {
            return;
        }
        List<String> raw = plugin.getShardshopConfig().getStringList("worldguard.region-names");
        Set<String> names = new HashSet<>();
        for (String entry : raw) {
            if (entry != null && !entry.isBlank()) {
                names.add(entry.toLowerCase(Locale.ROOT));
            }
        }
        if (names.isEmpty()) {
            names.add("afk");
        }
        cachedRegionNames = Set.copyOf(names);
        cachedMatchRegionName = plugin.getShardshopConfig().getBoolean("worldguard.match-region-name", true);
        cachedMatchFlag = plugin.getShardshopConfig().getBoolean("worldguard.match-flag", true);
    }

    public void tryRegisterFlag(String flagName) {
        pluginPresent = Bukkit.getPluginManager().getPlugin("WorldGuard") != null;
        registeredFlagName = flagName;
        if (!pluginPresent) {
            return;
        }
        try {
            Class<?> worldGuardClass = Class.forName("com.sk89q.worldguard.WorldGuard");
            Method getInstance = worldGuardClass.getMethod("getInstance");
            Object worldGuard = getInstance.invoke(null);
            Method getFlagRegistry = worldGuard.getClass().getMethod("getFlagRegistry");
            Object registry = getFlagRegistry.invoke(worldGuard);

            Class<?> stateFlagClass = Class.forName("com.sk89q.worldguard.protection.flags.StateFlag");
            Object created = stateFlagClass.getConstructor(String.class, boolean.class).newInstance(flagName, false);

            try {
                Method register = registry.getClass().getMethod("register", Class.forName("com.sk89q.worldguard.protection.flags.Flag"));
                register.invoke(registry, created);
                afkFlag = created;
            } catch (ReflectiveOperationException conflict) {
                Method get = registry.getClass().getMethod("get", String.class);
                Object existing = get.invoke(registry, flagName);
                if (existing != null && stateFlagClass.isInstance(existing)) {
                    afkFlag = existing;
                }
            }

            if (afkFlag != null) {
                flagRegistered = true;
                plugin.getLogger().info("Registered WorldGuard AFK flag: " + flagName);
            }
        } catch (ClassNotFoundException ignored) {
            pluginPresent = false;
        } catch (ReflectiveOperationException | IllegalStateException exception) {
            plugin.getLogger().warning("Could not register WorldGuard AFK flag: " + exception.getMessage());
        }
    }

    public boolean isPluginPresent() {
        return pluginPresent;
    }

    public boolean isEnabledInConfig() {
        return plugin.getShardshopConfig() != null
                && plugin.getShardshopConfig().getBoolean("worldguard.enabled", true);
    }

    public boolean isActive() {
        return pluginPresent && isEnabledInConfig();
    }

    public String flagName() {
        return registeredFlagName;
    }

    public boolean isInAfkRegion(Player player) {
        if (!isActive()) {
            return false;
        }
        try {
            Object regions = queryRegions(player.getLocation());
            if (regions == null) {
                return false;
            }
            if (matchesRegionName(regions)) {
                return true;
            }
            return matchesFlag(regions, player);
        } catch (ReflectiveOperationException exception) {
            return false;
        }
    }

    public List<String> getRegionIdsAt(Location location) {
        if (!isActive()) {
            return List.of();
        }
        try {
            Object regions = queryRegions(location);
            if (regions == null) {
                return List.of();
            }
            List<String> ids = new ArrayList<>();
            for (Object region : (Iterable<?>) regions) {
                String id = (String) region.getClass().getMethod("getId").invoke(region);
                if (id != null && !id.isBlank()) {
                    ids.add(id);
                }
            }
            return ids;
        } catch (ReflectiveOperationException exception) {
            return List.of();
        }
    }

    private Object queryRegions(Location location) throws ReflectiveOperationException {
        Class<?> worldGuardClass = Class.forName("com.sk89q.worldguard.WorldGuard");
        Object worldGuard = worldGuardClass.getMethod("getInstance").invoke(null);
        Object platform = worldGuard.getClass().getMethod("getPlatform").invoke(worldGuard);
        Object container = platform.getClass().getMethod("getRegionContainer").invoke(platform);
        Object query = container.getClass().getMethod("createQuery").invoke(container);

        Class<?> bukkitAdapter = Class.forName("com.sk89q.worldedit.bukkit.BukkitAdapter");
        Object adapted = bukkitAdapter.getMethod("adapt", Location.class).invoke(null, location);
        for (Method method : query.getClass().getMethods()) {
            if (!method.getName().equals("getApplicableRegions") || method.getParameterCount() != 1) {
                continue;
            }
            return method.invoke(query, adapted);
        }
        return null;
    }

    private boolean matchesRegionName(Object regions) throws ReflectiveOperationException {
        if (!cachedMatchRegionName) {
            return false;
        }
        Set<String> names = cachedRegionNames;
        for (Object region : (Iterable<?>) regions) {
            String id = (String) region.getClass().getMethod("getId").invoke(region);
            if (names.contains(id.toLowerCase(Locale.ROOT))) {
                return true;
            }
        }
        return false;
    }

    private boolean matchesFlag(Object regions, Player player) throws ReflectiveOperationException {
        if (!cachedMatchFlag || afkFlag == null) {
            return false;
        }
        Class<?> worldGuardPluginClass = Class.forName("com.sk89q.worldguard.bukkit.WorldGuardPlugin");
        Object worldGuardPlugin = worldGuardPluginClass.getMethod("inst").invoke(null);
        Object localPlayer = worldGuardPluginClass.getMethod("wrapPlayer", Player.class).invoke(worldGuardPlugin, player);

        Class<?> localPlayerClass = Class.forName("com.sk89q.worldguard.LocalPlayer");
        Class<?> flagClass = Class.forName("com.sk89q.worldguard.protection.flags.Flag");
        Object state = regions.getClass().getMethod("queryState", localPlayerClass, flagClass)
                .invoke(regions, localPlayer, afkFlag);
        if (state == null) {
            return false;
        }
        return "ALLOW".equals(String.valueOf(state));
    }
}
