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

public final class GamemodeAccessService {

    private final RarUtils plugin;
    private final Set<UUID> creativeAllowed = ConcurrentHashMap.newKeySet();
    private final Set<UUID> spectatorAllowed = ConcurrentHashMap.newKeySet();
    private FileConfiguration storage;

    public GamemodeAccessService(RarUtils plugin) {
        this.plugin = plugin;
        load();
    }

    public void load() {
        storage = plugin.getYamlBlobStore().loadYaml("gamemode-access", "data/gamemode-access.yml");
        creativeAllowed.clear();
        spectatorAllowed.clear();
        for (String raw : storage.getStringList("creative")) {
            parseUuid(raw).ifPresent(creativeAllowed::add);
        }
        for (String raw : storage.getStringList("spectator")) {
            parseUuid(raw).ifPresent(spectatorAllowed::add);
        }
    }

    public void save() {
        storage.set("creative", creativeAllowed.stream().map(UUID::toString).sorted().toList());
        storage.set("spectator", spectatorAllowed.stream().map(UUID::toString).sorted().toList());
        plugin.getYamlBlobStore().saveYamlAsync("gamemode-access", storage, "gamemode-access");
    }

    public boolean canUseCreative(Player player) {
        return player.isOp() || creativeAllowed.contains(player.getUniqueId());
    }

    public boolean canUseSpectator(Player player) {
        return player.isOp() || spectatorAllowed.contains(player.getUniqueId());
    }

    public boolean canUse(Player player, GameMode mode) {
        return switch (mode) {
            case CREATIVE -> canUseCreative(player);
            case SPECTATOR -> canUseSpectator(player);
            default -> true;
        };
    }

    public void deny(Player player, GameMode mode) {
        player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 1.0f, 0.85f);
        ConfigurationSection section = gamemodeSection();
        String prefix = section.getString("prefix", "&#55f629&lGAMEMODE &#888888▶");
        String key = mode == GameMode.CREATIVE ? "creative-denied" : "spectator-denied";
        String body = section.getString("messages." + key,
                mode == GameMode.CREATIVE
                        ? "{prefix} &#FF5555You cannot go to creative."
                        : "{prefix} &#FF5555You cannot go to spectator.");
        MessageUtil.sendPrefixed(player, prefix, body);
    }

    public boolean handleAdmin(CommandSender sender, GameMode mode, String[] args) {
        if (!canManage(sender)) {
            sender.sendMessage(TextUtil.parse("&#FF5555You do not have permission to manage gamemode access."));
            return true;
        }
        if (args.length < 2) {
            sender.sendMessage(TextUtil.parse("&#FF5555Usage: /" + commandLabel(mode) + " add <player> &#888888| &#FF5555/"
                    + commandLabel(mode) + " remove <player>"));
            return true;
        }
        String action = args[0].toLowerCase(Locale.ROOT);
        if (!action.equals("add") && !action.equals("remove")) {
            sender.sendMessage(TextUtil.parse("&#FF5555Usage: /" + commandLabel(mode) + " add <player> &#888888| &#FF5555/"
                    + commandLabel(mode) + " remove <player>"));
            return true;
        }

        Player online = PlayerMatchUtil.resolvePlayer(args[1]);
        OfflinePlayer target = online != null ? online : Bukkit.getOfflinePlayer(args[1]);
        if (online == null && !target.hasPlayedBefore()) {
            MessageUtil.sendPlayerNotFound(sender, "&#FF5555Player not found");
            return true;
        }
        Set<UUID> bucket = mode == GameMode.CREATIVE ? creativeAllowed : spectatorAllowed;
        String name = target.getName() != null ? target.getName() : args[1];

        if (action.equals("add")) {
            bucket.add(target.getUniqueId());
            save();
            ConfigurationSection section = gamemodeSection();
            String prefix = section.getString("prefix", "&#55f629&lGAMEMODE &#888888▶");
            String body = section.getString("messages.access-added",
                            "{prefix} &#55FF55Added &#FFFFFF{player} &#55FF55to {mode} access.")
                    .replace("{player}", name)
                    .replace("{mode}", mode.name().toLowerCase(Locale.ROOT));
            MessageUtil.sendPrefixed(sender, prefix, body);
            return true;
        }

        bucket.remove(target.getUniqueId());
        save();
        ConfigurationSection section = gamemodeSection();
        String prefix = section.getString("prefix", "&#55f629&lGAMEMODE &#888888▶");
        String body = section.getString("messages.access-removed",
                        "{prefix} &#FF5555Removed &#FFFFFF{player} &#FF5555from {mode} access.")
                .replace("{player}", name)
                .replace("{mode}", mode.name().toLowerCase(Locale.ROOT));
        MessageUtil.sendPrefixed(sender, prefix, body);

        if (online != null && online.getGameMode() == mode) {
            plugin.getGamemodeGrantService().apply(online, GameMode.SURVIVAL);
            MessageUtil.sendPrefixed(online, prefix, section.getString("messages.access-kicked",
                    "{prefix} &#FF5555Your {mode} access was removed.")
                    .replace("{mode}", mode.name().toLowerCase(Locale.ROOT)));
        }
        return true;
    }

    private boolean canManage(CommandSender sender) {
        return sender.isOp() || sender.hasPermission("rarutils.gamemode.admin");
    }

    private String commandLabel(GameMode mode) {
        return mode == GameMode.CREATIVE ? "creative" : "spectator";
    }

    private ConfigurationSection gamemodeSection() {
        FileConfiguration config = plugin.getCommandsConfig();
        ConfigurationSection section = config.getConfigurationSection("gamemode");
        return section != null ? section : config;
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
