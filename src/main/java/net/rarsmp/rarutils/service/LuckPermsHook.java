package net.rarsmp.rarutils.service;

import net.luckperms.api.LuckPerms;
import net.luckperms.api.LuckPermsProvider;
import net.luckperms.api.model.user.User;
import net.luckperms.api.node.Node;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.Collection;
import java.util.UUID;
import java.util.logging.Level;

public final class LuckPermsHook {

    private LuckPermsHook() {
    }

    public static boolean isAvailable() {
        return Bukkit.getPluginManager().isPluginEnabled("LuckPerms");
    }

    public static String getPrefix(Player player) {
        return getMeta(player, true);
    }

    public static String getSuffix(Player player) {
        return getMeta(player, false);
    }

    private static String getMeta(Player player, boolean prefix) {
        if (!isAvailable()) {
            return "";
        }
        try {
            LuckPerms api = LuckPermsProvider.get();
            User user = api.getUserManager().getUser(player.getUniqueId());
            if (user == null) {
                return "";
            }
            String value = prefix
                    ? user.getCachedData().getMetaData().getPrefix()
                    : user.getCachedData().getMetaData().getSuffix();
            return value != null ? value : "";
        } catch (IllegalStateException | UnsupportedOperationException ignored) {
            return "";
        }
    }

    public static java.util.Set<String> getGroups(Player player) {
        java.util.Set<String> groups = new java.util.LinkedHashSet<>();
        groups.add("default");

        if (!isAvailable()) {
            return groups;
        }

        try {
            LuckPerms api = LuckPermsProvider.get();
            User user = api.getUserManager().getUser(player.getUniqueId());
            if (user == null) {
                return groups;
            }

            groups.add(user.getPrimaryGroup());
            var options = api.getContextManager().getQueryOptions(player);
            for (var group : user.getInheritedGroups(options)) {
                groups.add(group.getName());
            }
        } catch (IllegalStateException | UnsupportedOperationException ignored) {
        }

        return groups;
    }

    public static void grantPermissions(UUID uuid, Collection<String> permissions) {
        if (!isAvailable() || permissions.isEmpty()) {
            return;
        }
        mutateUser(uuid, user -> {
            for (String permission : permissions) {
                if (permission == null || permission.isBlank()) {
                    continue;
                }
                user.data().add(Node.builder(permission).build());
            }
        });
    }

    public static void revokePermissions(UUID uuid, Collection<String> permissions) {
        if (!isAvailable() || permissions.isEmpty()) {
            return;
        }
        mutateUser(uuid, user -> {
            for (String permission : permissions) {
                if (permission == null || permission.isBlank()) {
                    continue;
                }
                user.data().remove(Node.builder(permission).build());
            }
        });
    }

    private static void mutateUser(UUID uuid, java.util.function.Consumer<User> mutation) {
        try {
            LuckPerms api = LuckPermsProvider.get();
            User user = api.getUserManager().getUser(uuid);
            if (user == null) {
                user = api.getUserManager().loadUser(uuid).join();
            }
            if (user == null) {
                return;
            }
            mutation.accept(user);
            api.getUserManager().saveUser(user);
        } catch (Exception exception) {
            Bukkit.getLogger().log(Level.WARNING, "Could not update LuckPerms permissions for " + uuid, exception);
        }
    }
}
