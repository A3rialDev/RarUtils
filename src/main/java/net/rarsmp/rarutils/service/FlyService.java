package net.rarsmp.rarutils.service;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.PlayerMatchUtil;
import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.OfflinePlayer;
import org.bukkit.Sound;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;

import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class FlyService {

    private final RarUtils plugin;
    private final Set<UUID> granted = ConcurrentHashMap.newKeySet();
    private final Set<UUID> toggledOn = ConcurrentHashMap.newKeySet();
    private FileConfiguration storage;

    public FlyService(RarUtils plugin) {
        this.plugin = plugin;
        load();
    }

    public void load() {
        storage = plugin.getYamlBlobStore().loadYaml("fly-access", "data/fly-access.yml");
        granted.clear();
        toggledOn.clear();
        for (String raw : storage.getStringList("granted")) {
            parseUuid(raw).ifPresent(granted::add);
        }
        for (String raw : storage.getStringList("enabled")) {
            parseUuid(raw).ifPresent(toggledOn::add);
        }
    }

    public void save() {
        storage.set("granted", granted.stream().map(UUID::toString).sorted().toList());
        storage.set("enabled", toggledOn.stream().map(UUID::toString).sorted().toList());
        plugin.getYamlBlobStore().saveYamlAsync("fly-access", storage, "fly-access");
    }

    public boolean hasGrant(UUID uuid) {
        return granted.contains(uuid);
    }

    public boolean isToggledOn(UUID uuid) {
        return toggledOn.contains(uuid);
    }

    public boolean toggle(Player player) {
        UUID uuid = player.getUniqueId();
        if (!hasGrant(uuid)) {
            denyNoGrant(player);
            return false;
        }
        if (!isSurvivalLike(player.getGameMode())) {
            MessageUtil.sendPrefixed(player, prefix(), section().getString("messages.wrong-gamemode",
                    "{prefix} &#FF5555Fly only works in survival or adventure."));
            player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 1.0f, 0.85f);
            return false;
        }
        if (toggledOn.remove(uuid)) {
            disableFlight(player);
            save();
            MessageUtil.sendPrefixed(player, prefix(), section().getString("messages.disabled",
                    "{prefix} &#FF5555Fly &#FFFFFFdisabled."));
            player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.8f, 0.7f);
            return false;
        }
        toggledOn.add(uuid);
        save();
        player.setAllowFlight(true);
        MessageUtil.sendPrefixed(player, prefix(), section().getString("messages.enabled",
                "{prefix} &#55FF55Fly &#FFFFFFenabled. &#AAAAAADouble-tap jump to fly."));
        player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.8f, 1.2f);
        return true;
    }

    public boolean handleAdmin(CommandSender sender, String[] args) {
        if (!canManage(sender)) {
            sender.sendMessage(TextUtil.parse("&#FF5555You do not have permission to manage fly access."));
            return true;
        }
        if (args.length < 2) {
            sender.sendMessage(TextUtil.parse("&#FF5555Usage: /fly add <player> &#888888| &#FF5555/fly remove <player>"));
            return true;
        }
        String action = args[0].toLowerCase(Locale.ROOT);
        if (!action.equals("add") && !action.equals("remove")) {
            sender.sendMessage(TextUtil.parse("&#FF5555Usage: /fly add <player> &#888888| &#FF5555/fly remove <player>"));
            return true;
        }

        Player online = PlayerMatchUtil.resolvePlayer(args[1]);
        OfflinePlayer target = online != null ? online : Bukkit.getOfflinePlayer(args[1]);
        if (online == null && !target.hasPlayedBefore()) {
            MessageUtil.sendPlayerNotFound(sender, "&#FF5555Player not found");
            return true;
        }
        String name = target.getName() != null ? target.getName() : args[1];
        UUID uuid = target.getUniqueId();

        if (action.equals("add")) {
            granted.add(uuid);
            save();
            MessageUtil.sendPrefixed(sender, prefix(), section().getString("messages.access-added",
                            "{prefix} &#55FF55Added &#FFFFFF{player} &#55FF55to fly access.")
                    .replace("{player}", name));
            if (online != null) {
                MessageUtil.sendPrefixed(online, prefix(), section().getString("messages.access-received",
                                "{prefix} &#55FF55You can now use &#FFFFFF/fly&#55FF55.")
                        .replace("{player}", name));
            }
            return true;
        }

        granted.remove(uuid);
        toggledOn.remove(uuid);
        save();
        MessageUtil.sendPrefixed(sender, prefix(), section().getString("messages.access-removed",
                        "{prefix} &#FF5555Removed &#FFFFFF{player} &#FF5555from fly access.")
                .replace("{player}", name));
        if (online != null) {
            disableFlight(online);
            MessageUtil.sendPrefixed(online, prefix(), section().getString("messages.access-revoked",
                    "{prefix} &#FF5555Your fly access was removed."));
        }
        return true;
    }

    public void enforce(Player player) {
        if (player == null || !player.isOnline()) {
            return;
        }
        GameMode mode = player.getGameMode();
        if (mode == GameMode.CREATIVE || mode == GameMode.SPECTATOR) {
            return;
        }
        if (!isSurvivalLike(mode)) {
            return;
        }
        if (plugin.getGuardDoubleJumpListener() != null
                && plugin.getGuardDoubleJumpListener().shouldBypassFlyEnforcer(player)) {
            return;
        }
        UUID uuid = player.getUniqueId();
        if (hasGrant(uuid) && toggledOn.contains(uuid)) {
            if (!player.getAllowFlight()) {
                player.setAllowFlight(true);
            }
            return;
        }
        disableFlight(player);
    }

    public void onGamemodeChange(Player player) {
        if (player.getGameMode() == GameMode.CREATIVE || player.getGameMode() == GameMode.SPECTATOR) {
            return;
        }
        enforce(player);
    }

    public void disableFlight(Player player) {
        if (player.isFlying()) {
            player.setFlying(false);
        }
        if (player.getAllowFlight()) {
            player.setAllowFlight(false);
        }
    }

    private void denyNoGrant(Player player) {
        player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 1.0f, 0.85f);
        MessageUtil.sendPrefixed(player, prefix(), section().getString("messages.no-grant",
                "{prefix} &#FF5555You do not have fly access."));
    }

    private static boolean isSurvivalLike(GameMode mode) {
        return mode == GameMode.SURVIVAL || mode == GameMode.ADVENTURE;
    }

    private boolean canManage(CommandSender sender) {
        return sender.isOp() || sender.hasPermission("rarutils.fly.admin");
    }

    private ConfigurationSection section() {
        FileConfiguration config = plugin.getCommandsConfig();
        ConfigurationSection fly = config.getConfigurationSection("fly");
        return fly != null ? fly : config;
    }

    private String prefix() {
        return section().getString("prefix", "&#55AAFF&lFLY &#888888▶");
    }

    private java.util.Optional<UUID> parseUuid(String raw) {
        try {
            return java.util.Optional.of(UUID.fromString(raw));
        } catch (IllegalArgumentException ignored) {
            OfflinePlayer offline = Bukkit.getOfflinePlayer(raw);
            if (offline.hasPlayedBefore() || offline.isOnline()) {
                return java.util.Optional.of(offline.getUniqueId());
            }
            return java.util.Optional.empty();
        }
    }
}
