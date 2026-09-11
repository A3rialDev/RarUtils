package net.rarsmp.rarutils.tpa;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.TextDecoration;
import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class TpaGuiService {

    private final RarUtils plugin;

    public TpaGuiService(RarUtils plugin) {
        this.plugin = plugin;
    }

    public void openSendGui(Player sender, UUID targetUuid, String targetName, String worldName, TpaType type) {
        FileConfiguration config = plugin.getTpaConfig();
        ConfigurationSection gui = config.getConfigurationSection("gui.confirm-send");
        String title = gui != null ? gui.getString("title", "&8Confirm Request") : "&8Confirm Request";
        int rows = gui != null ? gui.getInt("rows", 3) : 3;

        TpaGuiHolder holder = new TpaGuiHolder(TpaGuiHolder.GuiType.SEND, null, targetUuid, targetName, type);
        Inventory inventory = Bukkit.createInventory(holder, rows * 9, TextUtil.parseGuiTitle(title));

        String worldLabel = resolveWorldLabel(worldName);
        String region = plugin.getDatabaseService().getServerName();
        if (region == null || region.isBlank()) {
            region = worldLabel;
        }

        inventory.setItem(slot(gui, "cancel-button", 10), buildButton(gui, "cancel-button",
                Material.RED_STAINED_GLASS_PANE, "&#FF0000Cancel", List.of(
                        "&8TPA Request", "&7", "&#FF5555Information:", "&fDecline this request", "&7",
                        TextUtil.guiClickLine("to cancel")),
                targetName, worldLabel, region));
        inventory.setItem(slot(gui, "location-item", 12), buildWorldItem(gui, worldName, targetName, region));
        inventory.setItem(slot(gui, "player-head-item", 13), buildHeadItem(gui, targetUuid, targetName));
        inventory.setItem(slot(gui, "region-item", 14), buildButton(gui, "region-item",
                Material.FEATHER, "&#3bf77aRegion", List.of("&7" + region),
                targetName, worldLabel, region));
        inventory.setItem(slot(gui, "confirm-button", 16), buildButton(gui, "confirm-button",
                Material.LIME_STAINED_GLASS_PANE, TextUtil.GUI_CONFIRM_COLOR + "&lConfirm",
                List.of("&8TPA Request", "&7", TextUtil.guiConfirmInformationHeader(), "&fSend this request", "&7",
                        TextUtil.guiConfirmClickLine("to confirm")),
                targetName, worldLabel, region));

        sender.openInventory(inventory);
    }

    public void openAcceptGui(Player acceptor, TpaRequest request) {
        FileConfiguration config = plugin.getTpaConfig();
        ConfigurationSection gui = config.getConfigurationSection("gui.confirm-accept");
        String title = gui != null ? gui.getString("title", "&8Accept Request") : "&8Accept Request";
        int rows = gui != null ? gui.getInt("rows", 3) : 3;

        TpaGuiHolder holder = new TpaGuiHolder(TpaGuiHolder.GuiType.ACCEPT, request.getId(), null, request.getSenderName(), null);
        Inventory inventory = Bukkit.createInventory(holder, rows * 9, TextUtil.parseGuiTitle(title));

        Player sender = Bukkit.getPlayer(request.getSenderUuid());
        String senderWorld = sender != null ? sender.getWorld().getName() : null;
        String worldLabel = resolveWorldLabel(senderWorld);
        String region = plugin.getDatabaseService().getServerName();
        if (region == null || region.isBlank()) {
            region = worldLabel;
        }

        inventory.setItem(slot(gui, "cancel-button", 10), buildButton(gui, "cancel-button",
                Material.RED_STAINED_GLASS_PANE, "&#FF0000Deny", List.of(
                        "&8TPA Request", "&7", "&#FF5555Information:", "&fDeny this request", "&7",
                        TextUtil.guiClickLine("to cancel")),
                request.getSenderName(), worldLabel, region));
        inventory.setItem(slot(gui, "location-item", 12), buildWorldItem(gui, senderWorld, request.getSenderName(), region));
        inventory.setItem(slot(gui, "player-head-item", 13), buildHeadItem(gui, request.getSenderUuid(), request.getSenderName()));
        inventory.setItem(slot(gui, "region-item", 14), buildButton(gui, "region-item",
                Material.FEATHER, "&#3bf77aRegion", List.of("&7" + region),
                request.getSenderName(), worldLabel, region));
        inventory.setItem(slot(gui, "confirm-button", 16), buildButton(gui, "confirm-button",
                Material.LIME_STAINED_GLASS_PANE, TextUtil.GUI_CONFIRM_COLOR + "&lAccept", List.of(
                        "&8TPA Request", "&7", TextUtil.guiConfirmInformationHeader(), "&fAccept this request", "&7",
                        TextUtil.guiConfirmClickLine("to confirm")),
                request.getSenderName(), worldLabel, region));

        acceptor.openInventory(inventory);
    }

    public void sendClickableRequest(Player receiver, String senderName, String commandToRun, String messageKey) {
        FileConfiguration config = plugin.getTpaConfig();
        MessageUtil.sendFeature(receiver, config, messageKey, "{player}", senderName);

        String hint = config.getConfigurationSection("messages.request-click-hint") != null
                ? config.getString("messages.request-click-hint.message", "")
                : "&#389bfe[CLICK] &7to accept or type &#389bfe/tpaccept";
        String hover = config.getConfigurationSection("messages.request-hover") != null
                ? config.getString("messages.request-hover.message", "")
                : "&#389bfeClick to accept the request";

        Component clickLine = TextUtil.parse(hint.replace("{player}", senderName))
                .clickEvent(ClickEvent.runCommand(commandToRun))
                .hoverEvent(HoverEvent.showText(TextUtil.parse(hover.replace("{player}", senderName))))
                .decoration(TextDecoration.ITALIC, false);
        receiver.sendMessage(clickLine);
    }

    private ItemStack buildWorldItem(ConfigurationSection guiRoot, String worldName, String playerName, String region) {
        Material material = resolveWorldMaterial(worldName);
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        ConfigurationSection cfg = guiRoot != null ? guiRoot.getConfigurationSection("location-item") : null;
        String rawName = cfg != null ? cfg.getString("display-name", "&#3bf77aLocation") : "&#3bf77aLocation";
        meta.displayName(TextUtil.parseGuiItemName(rawName).decoration(TextDecoration.ITALIC, false));
        List<Component> lore = new ArrayList<>();
        String worldLabel = resolveWorldLabel(worldName);
        if (cfg != null && cfg.isList("lore")) {
            for (String line : cfg.getStringList("lore")) {
                lore.add(TextUtil.parseGuiLore(replace(line, playerName, worldLabel, region)).decoration(TextDecoration.ITALIC, false));
            }
        } else {
            lore.add(TextUtil.parseGuiLore("&7" + worldLabel).decoration(TextDecoration.ITALIC, false));
        }
        meta.lore(lore);
        item.setItemMeta(meta);
        return item;
    }

    private ItemStack buildHeadItem(ConfigurationSection guiRoot, UUID uuid, String name) {
        ConfigurationSection cfg = guiRoot != null ? guiRoot.getConfigurationSection("player-head-item") : null;
        String rawName = cfg != null ? cfg.getString("display-name", "&#3bf77aPlayer") : "&#3bf77aPlayer";
        List<Component> lore = new ArrayList<>();
        if (cfg != null && cfg.isList("lore")) {
            for (String line : cfg.getStringList("lore")) {
                lore.add(TextUtil.parseGuiLore(line.replace("{player}", name)).decoration(TextDecoration.ITALIC, false));
            }
        } else {
            lore.add(TextUtil.parseGuiLore("&7" + name).decoration(TextDecoration.ITALIC, false));
        }
        ItemStack head = new ItemStack(Material.PLAYER_HEAD);
        SkullMeta meta = (SkullMeta) head.getItemMeta();
        meta.setOwningPlayer(Bukkit.getOfflinePlayer(uuid));
        meta.displayName(TextUtil.parseGuiItemName(rawName).decoration(TextDecoration.ITALIC, false));
        meta.lore(lore);
        head.setItemMeta(meta);
        return head;
    }

    private ItemStack buildButton(ConfigurationSection guiRoot, String path, Material fallback, String fallbackName,
                                  List<String> fallbackLore, String playerName, String worldLabel, String region) {
        ConfigurationSection cfg = guiRoot != null ? guiRoot.getConfigurationSection(path) : null;
        Material material = fallback;
        if (cfg != null && cfg.isString("material")) {
            Material parsed = Material.matchMaterial(cfg.getString("material"));
            if (parsed != null) {
                material = parsed;
            }
        }
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        String rawName = cfg != null ? cfg.getString("display-name", fallbackName) : fallbackName;
        meta.displayName(TextUtil.parseGuiItemName(replace(rawName, playerName, worldLabel, region)).decoration(TextDecoration.ITALIC, false));
        List<String> loreLines = cfg != null && cfg.isList("lore") ? cfg.getStringList("lore") : fallbackLore;
        List<Component> lore = new ArrayList<>();
        for (String line : loreLines) {
            lore.add(TextUtil.parseGuiLore(replace(line, playerName, worldLabel, region)).decoration(TextDecoration.ITALIC, false));
        }
        meta.lore(lore);
        item.setItemMeta(meta);
        return item;
    }

    private static int slot(ConfigurationSection gui, String path, int fallback) {
        if (gui == null) {
            return fallback;
        }
        ConfigurationSection section = gui.getConfigurationSection(path);
        return section != null ? section.getInt("slot", fallback) : fallback;
    }

    private static String replace(String text, String playerName, String worldLabel, String region) {
        return text.replace("{player}", playerName != null ? playerName : "")
                .replace("{world}", worldLabel)
                .replace("{region}", region);
    }

    private static Material resolveWorldMaterial(String worldName) {
        if (worldName == null) {
            return Material.IRON_BLOCK;
        }
        World world = Bukkit.getWorld(worldName);
        if (world == null) {
            return Material.IRON_BLOCK;
        }
        return switch (world.getEnvironment()) {
            case NORMAL -> Material.GRASS_BLOCK;
            case NETHER -> Material.NETHERRACK;
            case THE_END -> Material.END_STONE;
            default -> Material.IRON_BLOCK;
        };
    }

    private static String resolveWorldLabel(String worldName) {
        if (worldName == null) {
            return "Unknown";
        }
        World world = Bukkit.getWorld(worldName);
        if (world == null) {
            return worldName;
        }
        return switch (world.getEnvironment()) {
            case NORMAL -> "Overworld";
            case NETHER -> "Nether";
            case THE_END -> "The End";
            default -> worldName;
        };
    }
}
