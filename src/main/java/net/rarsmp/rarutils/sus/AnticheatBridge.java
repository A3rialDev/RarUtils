package net.rarsmp.rarutils.sus;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Runtime reflection bridge to Vulcan and ExploitFixer (no compile-time dependency).
 */
public final class AnticheatBridge {

    private static final String[] VULCAN_API_CLASSES = {
            "me.frep.vulcan.api.VulcanAPI",
            "me.frep.vulcan.spigot.api.VulcanAPI",
    };

    private static final String[] VULCAN_EVENT_CLASSES = {
            "me.frep.vulcan.api.event.VulcanFlagEvent",
            "me.frep.vulcan.api.event.VulcanViolationEvent",
            "me.frep.vulcan.api.event.VulcanPunishEvent",
            "me.frep.vulcan.api.event.VulcanPunishmentEvent",
            "me.frep.vulcan.spigot.api.event.VulcanFlagEvent",
            "me.frep.vulcan.spigot.api.event.VulcanViolationEvent",
            "me.frep.vulcan.spigot.api.event.VulcanPunishEvent",
            "me.frep.vulcan.spigot.api.event.VulcanPunishmentEvent",
    };

    private AnticheatBridge() {
    }

    public static Plugin vulcanPlugin() {
        Plugin plugin = Bukkit.getPluginManager().getPlugin("Vulcan");
        if (plugin != null && plugin.isEnabled()) {
            return plugin;
        }
        return null;
    }

    public static Plugin exploitFixerPlugin() {
        Plugin plugin = Bukkit.getPluginManager().getPlugin("ExploitFixer");
        if (plugin != null && plugin.isEnabled()) {
            return plugin;
        }
        return null;
    }

    public static String[] vulcanEventClassNames() {
        return VULCAN_EVENT_CLASSES;
    }

    public static ClassLoader loader(Plugin plugin) {
        return plugin != null ? plugin.getClass().getClassLoader() : AnticheatBridge.class.getClassLoader();
    }

    public static List<String> pollVulcanFlags(Player player, int minVl) {
        Plugin vulcan = vulcanPlugin();
        if (vulcan == null || player == null) {
            return List.of();
        }
        Object api = resolveVulcanApi(vulcan);
        if (api == null) {
            return List.of();
        }
        List<String> flags = new ArrayList<>();
        collectVulcanChecks(api, player, minVl, flags);
        if (flags.isEmpty()) {
            int total = readVulcanTotal(api, player);
            if (total >= minVl) {
                flags.add("Vulcan: Total (" + total + " VL)");
            }
        }
        return flags;
    }

    public static List<String> pollExploitFixerFlags(Player player) {
        Plugin exploitFixer = exploitFixerPlugin();
        if (exploitFixer == null || player == null) {
            return List.of();
        }
        try {
            ClassLoader loader = loader(exploitFixer);
            Class<?> apiClass = Class.forName("dev._2lstudios.exploitfixer.api.ExploitFixerAPI", true, loader);
            Object api = apiClass.getMethod("getInstance").invoke(null);
            if (api == null) {
                return List.of();
            }
            Object violationManager = invokeFirst(api, "getViolationManager", "getViolationsManager", "getPlayerManager");
            if (violationManager == null) {
                return List.of();
            }
            Object playerData = lookupPlayerData(violationManager, player);
            if (playerData == null) {
                return List.of();
            }
            List<String> flags = new ArrayList<>();
            collectExploitFixerChecks(playerData, flags);
            if (flags.isEmpty()) {
                int total = readInt(playerData, "getTotalVls", "getTotalViolations", "getViolations", "getVls");
                if (total > 0) {
                    flags.add("ExploitFixer: Total (" + total + " VL)");
                }
            }
            return flags;
        } catch (ReflectiveOperationException ignored) {
            return List.of();
        }
    }

    public static String resolveVulcanCheckName(Object event) {
        for (String methodName : new String[]{
                "getCheck", "getCheckName", "getModule", "getVerbose", "getViolation", "getType", "getName"
        }) {
            String value = invokeString(event, methodName);
            if (value != null) {
                return prettifyCheckName(value);
            }
        }
        return "Unknown";
    }

    /** {@code me.frep.vulcan...flight.FlightF@36b718e7} → {@code Flight F}. */
    static String prettifyCheckName(String raw) {
        if (raw == null || raw.isBlank()) {
            return "Unknown";
        }
        String value = raw.trim();
        int at = value.indexOf('@');
        if (at > 0) {
            value = value.substring(0, at);
        }
        int dot = value.lastIndexOf('.');
        if (dot >= 0 && dot < value.length() - 1) {
            value = value.substring(dot + 1);
        }
        int length = value.length();
        if (length > 2 && Character.isUpperCase(value.charAt(length - 1))
                && Character.isLowerCase(value.charAt(length - 2))) {
            value = value.substring(0, length - 1) + " " + value.charAt(length - 1);
        }
        return value;
    }

    public static int resolveVulcanVl(Object event) {
        for (String methodName : new String[]{"getVl", "getVL", "getViolations", "getViolationLevel", "getLevel"}) {
            Integer value = invokeInteger(event, methodName);
            if (value != null && value >= 0) {
                return value;
            }
        }
        return -1;
    }

    public static Player resolvePlayer(Object event) {
        for (String methodName : new String[]{"getPlayer", "getBukkitPlayer", "getOfflinePlayer"}) {
            try {
                Method method = event.getClass().getMethod(methodName);
                Object value = method.invoke(event);
                if (value instanceof Player player) {
                    return player;
                }
            } catch (ReflectiveOperationException ignored) {
            }
        }
        return null;
    }

    public static boolean isVulcanPunishmentEvent(Object event) {
        if (event == null) {
            return false;
        }
        return event.getClass().getSimpleName().toLowerCase(Locale.ROOT).contains("punish");
    }

    public static boolean cancelEvent(Object event) {
        if (event == null) {
            return false;
        }
        for (String methodName : new String[]{"setCancelled", "setCanceled"}) {
            try {
                Method method = event.getClass().getMethod(methodName, boolean.class);
                method.invoke(event, true);
                return true;
            } catch (ReflectiveOperationException ignored) {
            }
        }
        return false;
    }

    private static Object resolveVulcanApi(Plugin vulcan) {
        ClassLoader loader = loader(vulcan);
        for (String className : VULCAN_API_CLASSES) {
            try {
                Class<?> apiClass = Class.forName(className, true, loader);
                Object api = invokeStatic(apiClass, "getInstance");
                if (api != null) {
                    return api;
                }
                try {
                    Class<?> factoryClass = Class.forName(className + "$Factory", true, loader);
                    api = invokeStatic(factoryClass, "getApi");
                    if (api != null) {
                        return api;
                    }
                } catch (ClassNotFoundException ignored) {
                }
            } catch (ReflectiveOperationException ignored) {
            }
        }
        return null;
    }

    private static void collectVulcanChecks(Object api, Player player, int minVl, List<String> flags) {
        Object violationManager = invokeFirst(api, "getViolationManager", "getViolationsManager", "getManager");
        if (violationManager != null) {
            Object playerData = lookupPlayerData(violationManager, player);
            if (playerData != null && collectCheckMap(playerData, "Vulcan", minVl, flags)) {
                return;
            }
        }
        Object violations = invoke(api, "getViolations", player);
        if (violations == null) {
            violations = invoke(api, "getPlayerViolations", player);
        }
        if (violations == null) {
            return;
        }
        if (violations instanceof Map<?, ?> map) {
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                String check = String.valueOf(entry.getKey());
                int vl = toInt(entry.getValue());
                if (vl >= minVl) {
                    flags.add(formatCheck("Vulcan", check, vl));
                }
            }
            return;
        }
        if (violations instanceof Collection<?> collection) {
            for (Object checkData : collection) {
                String check = firstNonBlank(
                        invokeString(checkData, "getName"),
                        invokeString(checkData, "getCheck"),
                        invokeString(checkData, "getCheckName"),
                        invokeString(checkData, "getModule"),
                        "Unknown"
                );
                int vl = firstInt(
                        invokeInteger(checkData, "getVl"),
                        invokeInteger(checkData, "getVL"),
                        invokeInteger(checkData, "getViolations"),
                        invokeInteger(checkData, "getViolationLevel"),
                        0
                );
                if (vl >= minVl) {
                    flags.add(formatCheck("Vulcan", check, vl));
                }
            }
        }
    }

    private static int readVulcanTotal(Object api, Player player) {
        Object violations = invoke(api, "getViolations", player);
        if (violations == null) {
            return 0;
        }
        Integer total = invokeInteger(violations, "getViolationLevel");
        if (total != null) {
            return total;
        }
        total = invokeInteger(violations, "getTotalViolations");
        if (total != null) {
            return total;
        }
        total = invokeInteger(violations, "getTotalVl");
        return total != null ? total : 0;
    }

    private static boolean collectCheckMap(Object playerData, String source, int minVl, List<String> flags) {
        Object checks = invokeFirst(playerData, "getViolations", "getChecks", "getCheckViolations", "getModules");
        if (checks instanceof Map<?, ?> map) {
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                String check = String.valueOf(entry.getKey());
                int vl = toInt(entry.getValue());
                if (vl >= minVl) {
                    flags.add(formatCheck(source, check, vl));
                }
            }
            return !flags.isEmpty();
        }
        if (checks instanceof Collection<?> collection) {
            for (Object checkData : collection) {
                String check = firstNonBlank(
                        invokeString(checkData, "getName"),
                        invokeString(checkData, "getCheck"),
                        invokeString(checkData, "getCheckName"),
                        invokeString(checkData, "getModule"),
                        "Unknown"
                );
                int vl = firstInt(
                        invokeInteger(checkData, "getVl"),
                        invokeInteger(checkData, "getVL"),
                        invokeInteger(checkData, "getViolations"),
                        invokeInteger(checkData, "getViolationLevel"),
                        0
                );
                if (vl >= minVl) {
                    flags.add(formatCheck(source, check, vl));
                }
            }
            return !flags.isEmpty();
        }
        return false;
    }

    private static void collectExploitFixerChecks(Object playerData, List<String> flags) {
        if (collectCheckMap(playerData, "ExploitFixer", 1, flags)) {
            return;
        }
        Object modules = invokeFirst(playerData, "getModules", "getModuleViolations");
        if (modules instanceof Map<?, ?> map) {
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                int vl = toInt(entry.getValue());
                if (vl > 0) {
                    flags.add(formatCheck("ExploitFixer", String.valueOf(entry.getKey()), vl));
                }
            }
        }
    }

    private static Object lookupPlayerData(Object manager, Player player) {
        for (Method lookup : manager.getClass().getMethods()) {
            if (!lookup.getName().equals("getPlayer") || lookup.getParameterCount() != 1) {
                continue;
            }
            Class<?> param = lookup.getParameterTypes()[0];
            Object key = param == Player.class ? player
                    : param == java.util.UUID.class ? player.getUniqueId()
                    : param == String.class ? player.getName() : null;
            if (key == null) {
                continue;
            }
            try {
                Object data = lookup.invoke(manager, key);
                if (data != null) {
                    return data;
                }
            } catch (ReflectiveOperationException ignored) {
            }
        }
        return null;
    }

    private static String formatCheck(String source, String check, int vl) {
        return source + ": " + check + " (" + vl + " VL)";
    }

    private static Object invokeFirst(Object target, String... methodNames) {
        for (String methodName : methodNames) {
            Object value = invoke(target, methodName);
            if (value != null) {
                return value;
            }
        }
        return null;
    }

    private static Object invoke(Object target, String methodName, Object... args) {
        if (target == null) {
            return null;
        }
        for (Method method : target.getClass().getMethods()) {
            if (!method.getName().equals(methodName) || method.getParameterCount() != args.length) {
                continue;
            }
            try {
                return method.invoke(target, args);
            } catch (ReflectiveOperationException ignored) {
            }
        }
        return null;
    }

    private static Object invokeStatic(Class<?> type, String methodName) {
        try {
            return type.getMethod(methodName).invoke(null);
        } catch (ReflectiveOperationException ignored) {
            return null;
        }
    }

    private static String invokeString(Object target, String methodName) {
        Object value = invoke(target, methodName);
        if (value == null) {
            return null;
        }
        String text = value.toString().trim();
        return text.isEmpty() ? null : text;
    }

    private static Integer invokeInteger(Object target, String methodName) {
        Object value = invoke(target, methodName);
        if (value instanceof Number number) {
            return number.intValue();
        }
        return null;
    }

    private static int readInt(Object target, String... methodNames) {
        for (String methodName : methodNames) {
            Integer value = invokeInteger(target, methodName);
            if (value != null) {
                return value;
            }
        }
        return 0;
    }

    private static int toInt(Object value) {
        if (value instanceof Number number) {
            return number.intValue();
        }
        Integer parsed = invokeInteger(value, "getVl");
        if (parsed != null) {
            return parsed;
        }
        parsed = invokeInteger(value, "getViolations");
        if (parsed != null) {
            return parsed;
        }
        parsed = invokeInteger(value, "getViolationLevel");
        return parsed != null ? parsed : 0;
    }

    private static int firstInt(Integer... values) {
        for (Integer value : values) {
            if (value != null) {
                return value;
            }
        }
        return 0;
    }

    private static String firstNonBlank(String... values) {
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value;
            }
        }
        return "Unknown";
    }

    public static boolean matchesSource(String reason, String source) {
        if (reason == null || source == null) {
            return false;
        }
        String lower = reason.toLowerCase(Locale.ROOT);
        String src = source.toLowerCase(Locale.ROOT);
        return lower.startsWith(src + ":") || lower.startsWith(src + " (");
    }
}
