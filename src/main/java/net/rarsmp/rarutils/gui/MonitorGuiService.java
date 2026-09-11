package net.rarsmp.rarutils.gui;

import net.kyori.adventure.text.Component;
import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.chatfilter.ChatViolationFilter;
import net.rarsmp.rarutils.chatfilter.ChatViolationSort;
import net.rarsmp.rarutils.monitor.MonitorHolder;
import net.rarsmp.rarutils.punish.BanHistoryGUI;
import net.rarsmp.rarutils.punish.BanHistoryHolder;
import net.rarsmp.rarutils.punish.Punishment;
import net.rarsmp.rarutils.punish.PunishType;
import net.rarsmp.rarutils.service.AltService;
import net.rarsmp.rarutils.staffhistory.StaffHistoryFilter;
import net.rarsmp.rarutils.staffhistory.StaffHistorySort;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.PlayerMatchUtil;
import net.rarsmp.rarutils.util.SoundUtil;
import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

public final class MonitorGuiService {

    private final RarUtils plugin;

    public MonitorGuiService(RarUtils plugin) {
        this.plugin = plugin;
    }

    public void open(Player viewer, UUID targetUuid, String targetName) {
        FileConfiguration config = plugin.getMonitorConfig();
        int size = config.getInt("gui.size", 54);
        MonitorHolder holder = new MonitorHolder(targetUuid, targetName);
        String titleRaw = config.getString("gui.title", "&8Monitor: &f{player}")
                .replace("{player}", targetName);
        Inventory inventory = Bukkit.createInventory(holder, size, TextUtil.parseGuiTitle(titleRaw));
        holder.bind(inventory);

        inventory.setItem(config.getInt("gui.head-slot", 4), buildHeadItem(config, targetUuid, targetName));

        ConfigurationSection items = config.getConfigurationSection("gui.items");
        if (items != null) {
            for (String key : items.getKeys(false)) {
                ConfigurationSection section = items.getConfigurationSection(key);
                if (section == null) {
                    continue;
                }
                int slot = section.getInt("slot", -1);
                if (slot < 0 || slot >= size) {
                    continue;
                }
                inventory.setItem(slot, buildActionItem(config, section, targetName));
            }
        }

        viewer.openInventory(inventory);
    }

    public String resolveActionKey(int slot) {
        FileConfiguration config = plugin.getMonitorConfig();
        ConfigurationSection controls = config.getConfigurationSection("gui.controls");
        if (controls != null) {
            for (String key : controls.getKeys(false)) {
                if (controls.getInt(key + ".slot", -1) == slot) {
                    return key;
                }
            }
        }
        ConfigurationSection items = config.getConfigurationSection("gui.items");
        if (items == null) {
            return null;
        }
        for (String key : items.getKeys(false)) {
            if (items.getInt(key + ".slot", -1) == slot) {
                return key;
            }
        }
        return null;
    }

    public void handleClick(Player viewer, MonitorHolder holder, String actionKey) {
        FileConfiguration config = plugin.getMonitorConfig();
        ConfigurationSection section = config.getConfigurationSection("gui.items." + actionKey);
        if (section == null) {
            section = config.getConfigurationSection("gui.controls." + actionKey);
        }
        if (section == null) {
            return;
        }

        String permission = section.getString("permission", "");
        if (!permission.isBlank() && !viewer.hasPermission(permission)) {
            MessageUtil.sendPrefixed(viewer, config.getString("prefix", "&#cc2ffa&lMONITOR &#888888▶"),
                    config.getString("messages.no-permission", "&#FF0000You do not have permission for that tool."));
            return;
        }

        String action = section.getString("action", actionKey).toLowerCase(Locale.ROOT);
        UUID targetUuid = holder.targetUuid();
        String targetName = holder.targetName();
        playSound(viewer, "ui-click");

        switch (action) {
            case "staff_history" -> {
                plugin.getMonitorReturnService().markNavigating(viewer);
                plugin.getMonitorReturnService().markReturn(viewer, targetUuid, targetName);
                plugin.getStaffHistoryGuiService().open(
                    viewer, targetUuid, targetName, 0, StaffHistorySort.NEWEST, StaffHistoryFilter.ALL, "");
            }
            case "chat_history" -> {
                plugin.getMonitorReturnService().markNavigating(viewer);
                plugin.getMonitorReturnService().markReturn(viewer, targetUuid, targetName);
                plugin.getChatHistoryGuiService().open(
                    viewer, targetUuid, targetName, 0, ChatViolationSort.NEWEST, ChatViolationFilter.ALL, "");
            }
            case "ban_history" -> openPunishHistory(viewer, targetUuid, targetName, PunishType.BAN);
            case "mute_history" -> openPunishHistory(viewer, targetUuid, targetName, PunishType.MUTE);
            case "warn_history" -> openPunishHistory(viewer, targetUuid, targetName, PunishType.WARN);
            case "alts" -> showAlts(viewer, targetUuid);
            case "homes" -> openHomes(viewer, targetUuid, targetName);
            case "team_info" -> openTeamInfo(viewer, targetUuid, targetName);
            case "invsee" -> openInvsee(viewer, targetName);
            case "invrollback" -> {
                plugin.getMonitorReturnService().markNavigating(viewer);
                plugin.getMonitorReturnService().markReturn(viewer, targetUuid, targetName);
                plugin.getInvRollbackGuiService().open(viewer, targetUuid, targetName, 0);
            }
            case "money_history" -> {
                plugin.getMonitorReturnService().markNavigating(viewer);
                plugin.getMonitorReturnService().markReturn(viewer, targetUuid, targetName);
                plugin.getEconomyHistoryGuiService().open(viewer, targetUuid, targetName, 0);
            }
            case "wipe_data" -> {
                if (!viewer.hasPermission("rarutils.wipedata")) {
                    MessageUtil.sendPrefixed(viewer, config.getString("prefix", "&#cc2ffa&lMONITOR &#888888▶"),
                            config.getString("messages.no-permission", "&#FF0000You do not have permission for that tool."));
                    return;
                }
                viewer.closeInventory();
                viewer.sendMessage(TextUtil.parse("&#FF0000&lWIPE &#888888▶ &#FF5555This erases ALL of &#FFFFFF"
                        + targetName + "&#FF5555's data."));
                viewer.sendMessage(TextUtil.parse("&#FF0000&lWIPE &#888888▶ &#FFFFFFRun &#FF0000/wipedata "
                        + targetName + " confirm &#FFFFFFto proceed."));
            }
            case "check_ban" -> sendCheckResult(viewer, targetName, targetUuid, PunishType.BAN);
            case "check_mute" -> sendCheckResult(viewer, targetName, targetUuid, PunishType.MUTE);
            case "chat_monitor" -> {
                plugin.getMonitorReturnService().markNavigating(viewer);
                plugin.getMonitorReturnService().markReturn(viewer, targetUuid, targetName);
                plugin.getChatMonitorGuiService().open(
                    viewer, 0, ChatViolationSort.NEWEST, ChatViolationFilter.ALL, targetName);
            }
            default -> {
            }
        }
    }

    private void openPunishHistory(Player viewer, UUID targetUuid, String targetName, PunishType type) {
        plugin.getMonitorReturnService().markNavigating(viewer);
        plugin.getMonitorReturnService().markReturn(viewer, targetUuid, targetName);
        BanHistoryGUI.open(viewer, plugin, new BanHistoryHolder(targetUuid, targetName, type));
    }

    private void openHomes(Player viewer, UUID targetUuid, String targetName) {
        plugin.getMonitorReturnService().markNavigating(viewer);
        plugin.getMonitorReturnService().markReturn(viewer, targetUuid, targetName);
        plugin.getHomeService().fetchHomes(targetUuid).thenAccept(homes ->
                plugin.getServer().getScheduler().runTask(plugin, () -> {
                    if (!viewer.isOnline()) {
                        return;
                    }
                    plugin.getHomeService().populateCache(targetUuid, homes);
                    plugin.getHomeGuiService().openAdminMain(viewer, targetUuid, targetName);
                }));
    }

    private void openTeamInfo(Player viewer, UUID targetUuid, String targetName) {
        if (plugin.getTeamGuiService() != null && plugin.getTeamService() != null) {
            plugin.getMonitorReturnService().markNavigating(viewer);
            plugin.getMonitorReturnService().markReturn(viewer, targetUuid, targetName);
            plugin.getTeamGuiService().openAdmin(viewer, targetUuid, targetName);
            return;
        }
        FileConfiguration config = plugin.getMonitorConfig();
        String teamName = plugin.getTeamService() != null
                ? plugin.getTeamService().getTeamName(targetUuid)
                : null;
        String display = teamName != null ? teamName : config.getString("messages.no-team", "None");
        MessageUtil.sendPrefixed(viewer, config.getString("prefix", "&#cc2ffa&lMONITOR &#888888▶"),
                config.getString("messages.team-info", "{prefix} &fTeam for &a{player}&7: &#FF9500{team}")
                        .replace("{player}", targetName)
                        .replace("{team}", display));
    }

    private void openInvsee(Player viewer, String targetName) {
        Player target = PlayerMatchUtil.resolvePlayer(targetName);
        if (target == null) {
            FileConfiguration config = plugin.getMonitorConfig();
            MessageUtil.sendPrefixed(viewer, config.getString("prefix", "&#cc2ffa&lMONITOR &#888888▶"),
                    config.getString("messages.target-offline", "&#FF0000That player must be online for invsee."));
            return;
        }
        plugin.getMonitorReturnService().markNavigating(viewer);
        plugin.getMonitorReturnService().markReturn(viewer, target.getUniqueId(), targetName);
        plugin.getInvSeeGuiService().open(viewer, target);
    }

    private void sendCheckResult(Player viewer, String targetName, UUID targetUuid, PunishType type) {
        Punishment active = type == PunishType.BAN
                ? plugin.getPunishmentManager().getActiveBan(targetUuid)
                : plugin.getPunishmentManager().getActiveMute(targetUuid);
        if (plugin.getPunishMessageService() == null) {
            viewer.sendMessage(TextUtil.parse(type == PunishType.BAN ? "Ban check for " + targetName : "Mute check for " + targetName));
            return;
        }
        if (active == null) {
            viewer.sendMessage(plugin.getPunishMessageService().getComponent(
                    type == PunishType.BAN ? "check.ban-not" : "check.mute-not", "player", targetName));
            return;
        }
        String expires = active.isPermanent()
                ? plugin.getPunishMessageService().get("duration.permanent")
                : Punishment.formatDuration(active.getRemainingMs());
        viewer.sendMessage(plugin.getPunishMessageService().getComponent(
                type == PunishType.BAN ? "check.ban-active" : "check.mute-active",
                "player", targetName,
                "reason", active.getReason(),
                "staff", active.getStaffName(),
                "date", active.getFormattedIssuedAt(),
                "expires", expires,
                "id", active.getId()));
    }

    private void showAlts(Player viewer, UUID targetUuid) {
        FileConfiguration config = plugin.getMonitorConfig();
        String prefix = config.getString("prefix", "&#cc2ffa&lMONITOR &#888888▶");
        AltService.AltLookup lookup = plugin.getAltService().lookup(targetUuid);
        if (lookup.ips().isEmpty()) {
            MessageUtil.sendPrefixed(viewer, prefix, config.getString("messages.no-alts",
                            "{prefix} &fNo linked accounts found for &a{player}")
                    .replace("{player}", lookup.primaryName()));
            return;
        }
        MessageUtil.sendPrefixed(viewer, prefix, config.getString("messages.alts-header",
                        "{prefix} &fLinked accounts for &a{player}")
                .replace("{player}", lookup.primaryName()));
        Set<String> allAccounts = new LinkedHashSet<>();
        for (AltService.AltAccount account : lookup.linkedAccounts()) {
            allAccounts.add(account.latestName());
            allAccounts.addAll(account.knownNames());
        }
        for (String ip : lookup.ips()) {
            viewer.sendMessage(TextUtil.parse("&8IP Address"));
            viewer.sendMessage(TextUtil.parse("&7"));
            viewer.sendMessage(TextUtil.parse("&f" + ip));
            viewer.sendMessage(TextUtil.parse("&7"));
            viewer.sendMessage(TextUtil.parse("&8Linked Accounts"));
            viewer.sendMessage(TextUtil.parse("&7"));
            for (String account : allAccounts) {
                viewer.sendMessage(TextUtil.parse("&f• &a" + account));
            }
        }
    }

    private void putControl(Inventory inventory, FileConfiguration config, String key, String targetName) {
        ConfigurationSection section = config.getConfigurationSection("gui.controls." + key);
        if (section == null) {
            return;
        }
        int slot = section.getInt("slot", -1);
        if (slot < 0 || slot >= inventory.getSize()) {
            return;
        }
        inventory.setItem(slot, buildActionItem(config, section, targetName));
    }

    private ItemStack buildHeadItem(FileConfiguration config, UUID targetUuid, String targetName) {
        ConfigurationSection section = config.getConfigurationSection("gui.head");
        Material material = Material.matchMaterial(section != null ? section.getString("material", "PLAYER_HEAD") : "PLAYER_HEAD");
        if (material == null) {
            material = Material.PLAYER_HEAD;
        }
        ItemStack stack = new ItemStack(material);
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return stack;
        }
        String accent = config.getString("gui.colors.accent", "cc2ffa");
        String name = section != null ? section.getString("name", "&#{accent}&l{player}") : "&#{accent}&l{player}";
        meta.displayName(TextUtil.parseGuiItemName(applyPlaceholders(name, accent, targetName, targetUuid)));
        List<String> loreLines = section != null ? section.getStringList("lore") : List.of();
        if (!loreLines.isEmpty()) {
            List<Component> lore = new ArrayList<>(loreLines.size());
            for (String line : loreLines) {
                lore.add(TextUtil.parseGuiLore(applyPlaceholders(line, accent, targetName, targetUuid)));
            }
            meta.lore(lore);
        }
        if (meta instanceof SkullMeta skullMeta) {
            OfflinePlayer offline = Bukkit.getOfflinePlayer(targetUuid);
            skullMeta.setOwningPlayer(offline);
            stack.setItemMeta(skullMeta);
        } else {
            stack.setItemMeta(meta);
        }
        return stack;
    }

    private ItemStack buildActionItem(FileConfiguration config, ConfigurationSection section, String targetName) {
        Material material = Material.matchMaterial(section.getString("material", "PAPER"));
        if (material == null) {
            material = Material.PAPER;
        }
        ItemStack stack = new ItemStack(material);
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return stack;
        }
        String accent = config.getString("gui.colors.accent", "cc2ffa");
        meta.displayName(TextUtil.parseGuiItemName(applyPlaceholders(
                section.getString("name", "&fTool"), accent, targetName, null)));
        List<String> loreLines = section.getStringList("lore");
        List<Component> lore = new ArrayList<>(loreLines.size());
        for (String line : loreLines) {
            lore.add(TextUtil.parseGuiLore(applyPlaceholders(line, accent, targetName, null)));
        }
        meta.lore(lore);
        stack.setItemMeta(meta);
        return stack;
    }

    private String applyPlaceholders(String input, String accent, String targetName, UUID targetUuid) {
        String result = input.replace("{accent}", accent).replace("{player}", targetName);
        if (targetUuid != null) {
            int warns = plugin.getPunishmentManager().countActiveWarns(targetUuid);
            Punishment ban = plugin.getPunishmentManager().getActiveBan(targetUuid);
            Punishment mute = plugin.getPunishmentManager().getActiveMute(targetUuid);
            result = result
                    .replace("{warns}", String.valueOf(warns))
                    .replace("{ban_status}", ban != null && ban.isActive() && !ban.isExpired() ? "&#FF0000Active" : "&#55FF55None")
                    .replace("{mute_status}", mute != null && mute.isActive() && !mute.isExpired() ? "&#FF0000Active" : "&#55FF55None");
        }
        return result;
    }

    private void playSound(Player player, String soundKey) {
        SoundUtil.play(player, plugin.getMonitorConfig().getConfigurationSection("sounds"), soundKey);
    }
}
