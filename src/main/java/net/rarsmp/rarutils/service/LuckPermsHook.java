package net.rarsmp.rarutils.service;

import net.rarsmp.rarutils.nametag.hook.PapiHook;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.lang.reflect.Method;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.logging.Level;

/**
 * LuckPerms integration via reflection so Paper/Folia isolated classloaders never need LP API on our classpath.
 */
public final class LuckPermsHook {

    private static volatile Boolean available;

    private LuckPermsHook() {
    }

    public static boolean isAvailable() {
        if (available == null) {
            available = Bukkit.getPluginManager().isPluginEnabled("LuckPerms")
                    && resolveProvider() != null;
        }
        return available;
    }

    public static String getPrefix(Player player) {
        String value = getMetaString(player, "getPrefix", null);
        if (isBlank(value)) {
            value = placeholderFallback(player, "luckperms_prefix");
        }
        return value != null ? value : "";
    }

    public static String getSuffix(Player player) {
        String value = getMetaString(player, "getSuffix", null);
        if (isBlank(value)) {
            value = placeholderFallback(player, "luckperms_suffix");
        }
        return value != null ? value : "";
    }

    public static String getNameColor(Player player) {
        return getMetaString(player, null, "name-color");
    }

    public static String getPrimaryGroup(UUID uuid) {
        if (!isAvailable()) {
            return null;
        }
        try {
            Object user = resolveUser(uuid);
            if (user == null) {
                return null;
            }
            return (String) user.getClass().getMethod("getPrimaryGroup").invoke(user);
        } catch (Throwable ignored) {
            return null;
        }
    }

    public static Set<String> getGroups(Player player) {
        Set<String> groups = new LinkedHashSet<>();
        groups.add("default");

        if (!isAvailable()) {
            return groups;
        }

        try {
            Object api = resolveProvider();
            Object user = resolveUser(player.getUniqueId());
            if (user == null || api == null) {
                return groups;
            }

            groups.add((String) user.getClass().getMethod("getPrimaryGroup").invoke(user));

            Object contextManager = api.getClass().getMethod("getContextManager").invoke(api);
            Object queryOptions = contextManager.getClass()
                    .getMethod("getQueryOptions", Player.class)
                    .invoke(contextManager, player);

            Method inheritedGroupsMethod = null;
            for (Method method : user.getClass().getMethods()) {
                if ("getInheritedGroups".equals(method.getName()) && method.getParameterCount() == 1) {
                    inheritedGroupsMethod = method;
                    break;
                }
            }
            if (inheritedGroupsMethod == null) {
                return groups;
            }

            Iterable<?> inheritedGroups = (Iterable<?>) inheritedGroupsMethod.invoke(user, queryOptions);
            for (Object group : inheritedGroups) {
                groups.add((String) group.getClass().getMethod("getName").invoke(group));
            }
        } catch (Throwable ignored) {
        }

        return groups;
    }

    public static void grantPermissions(UUID uuid, Collection<String> permissions) {
        if (!isAvailable() || permissions.isEmpty()) {
            return;
        }
        mutateUser(uuid, (data, add, remove, nodeClass) -> {
            for (String permission : permissions) {
                if (permission == null || permission.isBlank()) {
                    continue;
                }
                invokeNodeMap(add, data, buildPermissionNode(permission));
            }
        });
    }

    public static void revokePermissions(UUID uuid, Collection<String> permissions) {
        if (!isAvailable() || permissions.isEmpty()) {
            return;
        }
        mutateUser(uuid, (data, add, remove, nodeClass) -> {
            for (String permission : permissions) {
                if (permission == null || permission.isBlank()) {
                    continue;
                }
                invokeNodeMap(remove, data, buildPermissionNode(permission));
            }
        });
    }

    private static String getMetaString(Player player, String metaMethod, String metaKey) {
        if (!isAvailable()) {
            return "";
        }
        try {
            Object user = resolveUser(player.getUniqueId());
            if (user == null) {
                return "";
            }
            Method cachedDataMethod = user.getClass().getMethod("getCachedData");
            cachedDataMethod.setAccessible(true);
            Object cachedData = cachedDataMethod.invoke(user);
            Object metaData = resolveContextualMetaData(player, cachedData);
            String value;
            if (metaKey != null) {
                Method metaValue = metaData.getClass().getMethod("getMetaValue", String.class);
                metaValue.setAccessible(true);
                value = (String) metaValue.invoke(metaData, metaKey);
            } else {
                Method metaMethodRef = metaData.getClass().getMethod(metaMethod);
                metaMethodRef.setAccessible(true);
                value = (String) metaMethodRef.invoke(metaData);
            }
            return value != null ? value : "";
        } catch (Throwable ignored) {
            return "";
        }
    }

    /** Prefix/suffix need the joining player's context — plain cached meta is often empty on join. */
    private static Object resolveContextualMetaData(Player player, Object cachedData)
            throws ReflectiveOperationException {
        if (player != null) {
            Object api = resolveProvider();
            if (api != null) {
                Method contextManagerMethod = api.getClass().getMethod("getContextManager");
                contextManagerMethod.setAccessible(true);
                Object contextManager = contextManagerMethod.invoke(api);
                Method queryOptionsMethod = contextManager.getClass().getMethod("getQueryOptions", Player.class);
                queryOptionsMethod.setAccessible(true);
                Object queryOptions = queryOptionsMethod.invoke(contextManager, player);
                if (queryOptions != null) {
                    for (Method method : cachedData.getClass().getMethods()) {
                        if ("getMetaData".equals(method.getName()) && method.getParameterCount() == 1) {
                            method.setAccessible(true);
                            return method.invoke(cachedData, queryOptions);
                        }
                    }
                }
            }
        }
        Method plainMeta = cachedData.getClass().getMethod("getMetaData");
        plainMeta.setAccessible(true);
        return plainMeta.invoke(cachedData);
    }

    private static String placeholderFallback(Player player, String placeholder) {
        if (player == null || !PapiHook.isPapi()) {
            return "";
        }
        try {
            String token = "%" + placeholder + "%";
            String resolved = me.clip.placeholderapi.PlaceholderAPI.setPlaceholders(player, token);
            if (resolved == null || resolved.equals(token)) {
                return "";
            }
            return resolved;
        } catch (Throwable ignored) {
            return "";
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private static ClassLoader luckPermsClassLoader() {
        Plugin plugin = Bukkit.getPluginManager().getPlugin("LuckPerms");
        return plugin != null && plugin.isEnabled() ? plugin.getClass().getClassLoader() : null;
    }

    private static Class<?> loadLuckPermsClass(String className) throws ClassNotFoundException {
        ClassLoader loader = luckPermsClassLoader();
        if (loader == null) {
            throw new ClassNotFoundException(className);
        }
        return Class.forName(className, true, loader);
    }

    private static Object resolveProvider() {
        try {
            Class<?> providerClass = loadLuckPermsClass("net.luckperms.api.LuckPermsProvider");
            Method get = providerClass.getMethod("get");
            get.setAccessible(true);
            return get.invoke(null);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static Object resolveUser(UUID uuid) throws ReflectiveOperationException {
        Object api = resolveProvider();
        if (api == null) {
            return null;
        }
        Class<?> userManagerClass = loadLuckPermsClass("net.luckperms.api.model.user.UserManager");
        Object userManager = api.getClass().getMethod("getUserManager").invoke(api);
        Object user = userManagerClass.getMethod("getUser", UUID.class).invoke(userManager, uuid);
        if (user != null) {
            return user;
        }
        Object loadFuture = userManagerClass.getMethod("loadUser", UUID.class).invoke(userManager, uuid);
        return loadFuture.getClass().getMethod("join").invoke(loadFuture);
    }

    private static Object buildPermissionNode(String permission) throws ReflectiveOperationException {
        try {
            Class<?> permissionNodeClass = loadLuckPermsClass("net.luckperms.api.node.types.PermissionNode");
            Object builder = permissionNodeClass.getMethod("builder", String.class).invoke(null, permission);
            return builder.getClass().getMethod("build").invoke(builder);
        } catch (ClassNotFoundException | NoSuchMethodException ignored) {
            Class<?> nodeClass = loadLuckPermsClass("net.luckperms.api.node.Node");
            Object builder = nodeClass.getMethod("builder", String.class).invoke(null, permission);
            return builder.getClass().getMethod("build").invoke(builder);
        }
    }

    private static void mutateUser(UUID uuid, UserMutation mutation) {
        try {
            Object api = resolveProvider();
            if (api == null) {
                return;
            }

            Class<?> userManagerClass = loadLuckPermsClass("net.luckperms.api.model.user.UserManager");
            Class<?> permissionHolderClass = loadLuckPermsClass("net.luckperms.api.model.PermissionHolder");
            Class<?> nodeMapClass = loadLuckPermsClass("net.luckperms.api.model.data.NodeMap");
            Class<?> nodeClass = loadLuckPermsClass("net.luckperms.api.node.Node");

            Object userManager = api.getClass().getMethod("getUserManager").invoke(api);
            Method dataMethod = permissionHolderClass.getMethod("data");
            Method addMethod = nodeMapClass.getMethod("add", nodeClass);
            Method removeMethod = nodeMapClass.getMethod("remove", nodeClass);

            if (tryModifyUser(userManagerClass, userManager, uuid, dataMethod, mutation, addMethod, removeMethod, nodeClass)) {
                return;
            }

            Object user = resolveUser(uuid);
            if (user == null) {
                return;
            }
            Object data = dataMethod.invoke(user);
            mutation.apply(data, addMethod, removeMethod, nodeClass);
            Object saveFuture = userManagerClass.getMethod("saveUser", loadLuckPermsClass("net.luckperms.api.model.user.User"))
                    .invoke(userManager, user);
            if (saveFuture != null) {
                saveFuture.getClass().getMethod("join").invoke(saveFuture);
            }
        } catch (Exception exception) {
            Bukkit.getLogger().log(Level.WARNING, "Could not update LuckPerms permissions for " + uuid, exception);
        }
    }

    private static void invokeNodeMap(Method method, Object data, Object node) throws ReflectiveOperationException {
        try {
            method.invoke(data, node);
        } catch (IllegalAccessException exception) {
            Method accessible = method;
            accessible.setAccessible(true);
            accessible.invoke(data, node);
        }
    }

    private static boolean tryModifyUser(
            Class<?> userManagerClass,
            Object userManager,
            UUID uuid,
            Method dataMethod,
            UserMutation mutation,
            Method addMethod,
            Method removeMethod,
            Class<?> nodeClass
    ) throws ReflectiveOperationException {
        Method modifyUserMethod = findModifyUserMethod(userManagerClass);
        if (modifyUserMethod == null) {
            return false;
        }

        Consumer<Object> consumer = user -> {
            try {
                Object data = dataMethod.invoke(user);
                mutation.apply(data, addMethod, removeMethod, nodeClass);
            } catch (ReflectiveOperationException exception) {
                throw new RuntimeException(exception);
            }
        };

        Object future = modifyUserMethod.invoke(userManager, uuid, consumer);
        if (future != null) {
            future.getClass().getMethod("join").invoke(future);
        }
        return true;
    }

    private static Method findModifyUserMethod(Class<?> userManagerClass) {
        for (Method method : userManagerClass.getMethods()) {
            if (!"modifyUser".equals(method.getName()) || method.getParameterCount() != 2) {
                continue;
            }
            Class<?>[] params = method.getParameterTypes();
            if (params[0] == UUID.class && Consumer.class.isAssignableFrom(params[1])) {
                return method;
            }
        }
        return null;
    }

    /**
     * Subscribes to LuckPerms user change events so tab/nametag can refresh instantly
     * when ranks or meta change. Uses reflection so LP API stays off our classpath.
     */
    public static void subscribeUserUpdates(org.bukkit.plugin.Plugin plugin, Consumer<UUID> handler) {
        if (!isAvailable()) {
            return;
        }
        try {
            Object api = resolveProvider();
            if (api == null) {
                return;
            }
            Object eventBus = api.getClass().getMethod("getEventBus").invoke(api);
            Method subscribe = eventBus.getClass().getMethod("subscribe", Object.class, Class.class, Consumer.class);

            String[] eventClassNames = {
                    "net.luckperms.api.event.user.UserLoadEvent",
                    "net.luckperms.api.event.user.UserDataRecalculateEvent",
                    "net.luckperms.api.event.user.track.UserPromoteEvent",
                    "net.luckperms.api.event.user.track.UserDemoteEvent"
            };

            for (String eventClassName : eventClassNames) {
                Class<?> eventClass = loadLuckPermsClass(eventClassName);
                Consumer<Object> listener = event -> {
                    try {
                        Object user = event.getClass().getMethod("getUser").invoke(event);
                        UUID uuid = (UUID) user.getClass().getMethod("getUniqueId").invoke(user);
                        handler.accept(uuid);
                    } catch (Throwable ignored) {
                    }
                };
                subscribe.invoke(eventBus, plugin, eventClass, listener);
            }
        } catch (Throwable exception) {
            Bukkit.getLogger().log(Level.WARNING, "Could not subscribe to LuckPerms user update events", exception);
        }
    }

    @FunctionalInterface
    private interface UserMutation {
        void apply(Object data, Method add, Method remove, Class<?> nodeClass) throws ReflectiveOperationException;
    }
}
