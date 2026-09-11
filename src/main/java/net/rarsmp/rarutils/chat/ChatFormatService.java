package net.rarsmp.rarutils.chat;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.TextColor;
import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.chatcolors.ChatColorDefinition;
import net.rarsmp.rarutils.chatcolors.ChatColorRenderer;
import net.rarsmp.rarutils.chatcolors.ChatColorType;
import net.rarsmp.rarutils.chatcolors.PlayerChatColorService;
import net.rarsmp.rarutils.economy.EconomyService;
import net.rarsmp.rarutils.nametag.hook.PapiHook;
import net.rarsmp.rarutils.service.LuckPermsHook;
import net.rarsmp.rarutils.shardshop.ShardBalanceService;
import net.rarsmp.rarutils.spoof.SpoofPlayerService.SpoofPlayer;
import net.rarsmp.rarutils.stats.PlayerStats;
import net.rarsmp.rarutils.stats.PlayerStatsService;
import net.rarsmp.rarutils.language.LanguageService;
import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

public final class ChatFormatService {

    private final RarUtils plugin;

    public ChatFormatService(RarUtils plugin) {
        this.plugin = plugin;
    }

    public Component render(Player source, Component message, Player viewer) {
        FileConfiguration config = plugin.getChatConfig();
        Component head = buildHeadComponent(source, config);
        String prefix = resolvePrefix(source);
        String suffix = resolveSuffix(source);
        String playerName = source.getName();
        String nameColor = resolveNameColor(source, prefix, config);
        String messageColor = resolveMessageColor(source, prefix, config);
        String templateMessageColor = hasEquippedChatColor(source) ? "" : messageColor;

        String format = config.getString("format", "{prefix}{name}{tag} &8» {message_color}{suffix}{message}");
        Component output = Component.empty().append(head);
        String tagFragment = resolveTag(source);

        int nameIndex = format.indexOf("{name}");
        int messageIndex = format.indexOf("{message}");
        if (nameIndex < 0 || messageIndex < 0 || messageIndex <= nameIndex) {
            output = output.append(TextUtil.parse(replaceMeta(format, prefix, suffix, playerName, templateMessageColor, tagFragment)));
            output = output.append(colorizeMessage(source, translateMessage(source, message, viewer), prefix));
            return output;
        }

        String beforeName = format.substring(0, nameIndex);
        String betweenNameAndMessage = format.substring(nameIndex + "{name}".length(), messageIndex);
        String afterMessage = format.substring(messageIndex + "{message}".length());

        output = output.append(TextUtil.parse(replaceMeta(beforeName, prefix, suffix, playerName, templateMessageColor, tagFragment)));
        output = output.append(buildNameComponent(source, playerName, nameColor, config));
        String between = replaceMeta(betweenNameAndMessage, prefix, suffix, playerName, templateMessageColor, tagFragment);
        if (hasEquippedChatColor(source)) {
            between = "&r" + between;
        }
        output = output.append(TextUtil.parse(between));
        output = output.append(colorizeMessage(source, translateMessage(source, message, viewer), prefix));
        if (!afterMessage.isEmpty()) {
            output = output.append(TextUtil.parse(replaceMeta(afterMessage, prefix, suffix, playerName, templateMessageColor, tagFragment)));
        }
        return output;
    }

    /** Renders a spoof bot chat line with player head, hover, and click-to-msg like real players. */
    public Component renderSpoof(SpoofPlayer bot, String plainMessage) {
        FileConfiguration config = plugin.getChatConfig();
        Component head = buildHeadComponent(bot.uuid(), bot.name(), config);
        String prefix = bot.prefix() != null ? bot.prefix() : "";
        String playerName = bot.name();
        String nameColor = TextUtil.extractLastLegacyColor(prefix);
        if (nameColor == null || nameColor.isBlank()) {
            nameColor = config.getString("default-message-color", "&f");
        }
        String messageColor = TextUtil.extractLastLegacyColor(prefix);
        if (messageColor == null || messageColor.isBlank()) {
            messageColor = config.getString("default-message-color", "&f");
        }

        String format = config.getString("format", "{prefix}{name}{tag} &8» {message_color}{suffix}{message}");
        Component output = Component.empty().append(head);

        int nameIndex = format.indexOf("{name}");
        int messageIndex = format.indexOf("{message}");
        String messageText = plainMessage == null ? "" : plainMessage;

        if (nameIndex < 0 || messageIndex < 0 || messageIndex <= nameIndex) {
            output = output.append(TextUtil.parse(replaceMeta(format, prefix, "", playerName, messageColor, "")
                    .replace("{message}", messageText)));
            return output;
        }

        String beforeName = format.substring(0, nameIndex);
        String betweenNameAndMessage = format.substring(nameIndex + "{name}".length(), messageIndex);
        String afterMessage = format.substring(messageIndex + "{message}".length());

        output = output.append(TextUtil.parse(replaceMeta(beforeName, prefix, "", playerName, messageColor, "")));
        output = output.append(buildSpoofNameComponent(bot, playerName, nameColor, config));
        output = output.append(TextUtil.parse(replaceMeta(betweenNameAndMessage, prefix, "", playerName, messageColor, "")));
        output = output.append(TextUtil.parse(messageColor + messageText));
        if (!afterMessage.isEmpty()) {
            output = output.append(TextUtil.parse(replaceMeta(afterMessage, prefix, "", playerName, messageColor, "")
                    .replace("{message}", "")));
        }
        return output;
    }

    /**
     * The sender's skin face rendered inline before the rank prefix, using the
     * 1.21.9+ player-head text component (same face the tablist shows). The
     * profile's texture property is attached so SkinsRestorer skins render and
     * the client needs no profile lookup. Empty when disabled or unsupported.
     */
    private Component buildHeadComponent(Player source, FileConfiguration config) {
        return buildHeadComponent(source.getUniqueId(), source.getName(), config, source);
    }

    private Component buildHeadComponent(UUID uuid, String name, FileConfiguration config) {
        return buildHeadComponent(uuid, name, config, null);
    }

    private Component buildHeadComponent(UUID uuid, String name, FileConfiguration config, Player source) {
        if (!config.getBoolean("player-head.enabled", true)) {
            return Component.empty();
        }
        try {
            net.kyori.adventure.text.object.PlayerHeadObjectContents.Builder headBuilder =
                    net.kyori.adventure.text.object.ObjectContents.playerHead()
                            .id(uuid)
                            .name(name);
            if (source != null) {
                for (com.destroystokyo.paper.profile.ProfileProperty property : source.getPlayerProfile().getProperties()) {
                    if ("textures".equals(property.getName())) {
                        headBuilder.profileProperty(net.kyori.adventure.text.object.PlayerHeadObjectContents.property(
                                property.getName(), property.getValue(), property.getSignature()));
                    }
                }
            }
            return Component.object(headBuilder.build()).append(Component.text(" "));
        } catch (Throwable ignored) {
            // client/server too old for object components — chat still works without the head
            return Component.empty();
        }
    }

    private boolean hasEquippedChatColor(Player source) {
        PlayerChatColorService chatColors = plugin.getPlayerChatColorService();
        return chatColors != null && chatColors.getSelected(source.getUniqueId()).isPresent();
    }

    private String resolveNameColor(Player source, String prefix, FileConfiguration config) {
        String nameColor = config.getString("name-color", "{prefix_color}");
        if ("{message_color}".equals(nameColor) || "{prefix_color}".equals(nameColor)) {
            nameColor = TextUtil.extractLastLegacyColor(prefix);
            if (nameColor == null || nameColor.isBlank()) {
                nameColor = config.getString("default-message-color", "&f");
            }
        }
        return nameColor;
    }

    private String resolvePrefix(Player source) {
        String prefix = LuckPermsHook.getPrefix(source);
        if (prefix == null || prefix.isBlank()) {
            prefix = PapiHook.setPlaceholders(source, "%luckperms_prefix%");
            if ("%luckperms_prefix%".equals(prefix)) {
                prefix = "";
            }
        }
        return prefix;
    }

    private String resolveSuffix(Player source) {
        String suffix = LuckPermsHook.getSuffix(source);
        if (suffix == null || suffix.isBlank()) {
            suffix = PapiHook.setPlaceholders(source, "%luckperms_suffix%");
            if ("%luckperms_suffix%".equals(suffix)) {
                suffix = "";
            }
        }
        return suffix;
    }

    private String resolveTag(Player source) {
        if (plugin.getPlayerTagService() == null) {
            return "";
        }
        return plugin.getPlayerTagService().getSelectedChatFragment(source.getUniqueId());
    }

    private String replaceMeta(String template, String prefix, String suffix, String name, String messageColor, String tag) {
        return template
                .replace("{prefix}", prefix == null ? "" : prefix)
                .replace("{suffix}", suffix == null ? "" : suffix)
                .replace("{name}", name)
                .replace("{tag}", tag == null ? "" : tag)
                .replace("{message_color}", messageColor == null ? "" : messageColor);
    }

    private String resolveMessageColor(Player source, String prefix, FileConfiguration config) {
        PlayerChatColorService chatColors = plugin.getPlayerChatColorService();
        if (chatColors != null) {
            ChatColorDefinition selected = chatColors.getSelected(source.getUniqueId()).orElse(null);
            if (selected != null) {
                if (selected.type() == ChatColorType.GRADIENT || selected.type() == ChatColorType.RAINBOW) {
                    return "";
                }
                String color = selected.color();
                if (selected.type() == ChatColorType.BOLD) {
                    color = color + "&l";
                }
                if (color != null && !color.isBlank()) {
                    return color;
                }
            }
        }
        String messageColor = TextUtil.extractLastLegacyColor(prefix);
        if (messageColor == null || messageColor.isBlank()) {
            messageColor = config.getString("default-message-color", "&f");
        }
        return messageColor;
    }

    private Component translateMessage(Player source, Component message, Player viewer) {
        if (viewer == null || message == null) {
            return message;
        }
        LanguageService languageService = plugin.getLanguageService();
        if (languageService == null) {
            return message;
        }
        return languageService.translateChatComponent(source, message, viewer);
    }

    private Component colorizeMessage(Player source, Component message, String prefix) {
        PlayerChatColorService chatColors = plugin.getPlayerChatColorService();
        if (chatColors != null) {
            ChatColorDefinition selected = chatColors.getSelected(source.getUniqueId()).orElse(null);
            if (selected != null) {
                return ChatColorRenderer.colorizeMessage(message, selected);
            }
        }
        FileConfiguration config = plugin.getChatConfig();
        String messageColor = TextUtil.extractLastLegacyColor(prefix);
        if (messageColor == null || messageColor.isBlank()) {
            messageColor = config.getString("default-message-color", "&f");
        }
        TextColor color = TextUtil.parse(messageColor).style().color();
        if (color == null) {
            return message;
        }
        return message.style(message.style().color(color));
    }

    private Component buildNameComponent(Player source, String playerName, String nameColor, FileConfiguration config) {
        Component hover = buildHover(source, config);
        String clickTemplate = config.getString("click-command", "/msg {player} ");
        String clickCommand = clickTemplate.replace("{player}", playerName);

        return TextUtil.parse(nameColor + playerName)
                .hoverEvent(HoverEvent.showText(hover))
                .clickEvent(ClickEvent.suggestCommand(clickCommand));
    }

    private Component buildSpoofNameComponent(SpoofPlayer bot, String playerName, String nameColor, FileConfiguration config) {
        Component hover = buildSpoofHover(bot, config);
        String clickTemplate = config.getString("click-command", "/msg {player} ");
        String clickCommand = clickTemplate.replace("{player}", playerName);

        return TextUtil.parse(nameColor + playerName)
                .hoverEvent(HoverEvent.showText(hover))
                .clickEvent(ClickEvent.suggestCommand(clickCommand));
    }

    private Component buildSpoofHover(SpoofPlayer bot, FileConfiguration config) {
        int seed = Math.abs(bot.uuid().hashCode());
        String shardBalance = plugin.getShardBalanceService() != null
                ? plugin.getShardBalanceService().format((seed % 900) + 100L)
                : String.valueOf((seed % 900) + 100);
        int kills = seed % 120;
        int deaths = Math.max(1, seed % 80);
        double kd = deaths > 0 ? (double) kills / deaths : kills;
        long playtimeHours = (seed % 400) + 1L;
        String playtime = playtimeHours + "h";

        return buildHoverLines(config, bot.name(), shardBalance,
                String.valueOf(kills), String.valueOf(deaths),
                String.format(Locale.ROOT, "%.2f", kd), playtime, "None");
    }

    private Component buildHover(Player source, FileConfiguration config) {
        boolean economyEnabled = plugin.getFeatureManager().isEnabled("economy")
                && plugin.getEconomyService() != null;
        EconomyService economy = economyEnabled ? plugin.getEconomyService() : null;
        ShardBalanceService shards = plugin.getShardBalanceService();
        PlayerStatsService statsService = plugin.getPlayerStatsService();

        String shardBalance = shards != null ? shards.format(shards.getBalance(source)) : "0";

        PlayerStats stats = statsService != null
                ? statsService.getOrCreate(source.getUniqueId(), source.getName())
                : null;
        String kills = stats != null ? String.valueOf(stats.playerKills()) : "0";
        String deaths = stats != null ? String.valueOf(stats.deaths()) : "0";
        String kd = stats != null ? String.format(Locale.ROOT, "%.2f", stats.killDeathRatio()) : "0.00";
        String playtime = statsService != null && stats != null
                ? statsService.formatPlaytime(stats.playtimeSeconds())
                : "0h";

        String bounty = "None";
        if (economyEnabled && plugin.getBountyService() != null && economy != null) {
            double amount = plugin.getBountyService().amountOn(source.getUniqueId());
            bounty = amount > 0.0 ? economy.format(amount) : "None";
        }

        return buildHoverLines(config, source.getName(), shardBalance, kills, deaths, kd, playtime, bounty);
    }

    private Component buildHoverLines(FileConfiguration config, String playerName, String shardBalance,
                                      String kills, String deaths, String kd, String playtime, String bounty) {
        List<String> lines = new ArrayList<>(config.getStringList("hover.lines"));
        if (lines.isEmpty()) {
            lines = List.of(
                    "&7",
                    "&#FFFFFFUser: &#FFFFFF{player}",
                    "&7",
                    "&#FFFFFFShards: &#b347ff{shards}",
                    "&#FFFFFFKills: &#FF5555{kills}",
                    "&#FFFFFFDeaths: &#AAAAAA{deaths}",
                    "&#FFFFFFK/D: &#FFD700{kd}",
                    "&#FFFFFFPlaytime: &#55AAFF{playtime}",
                    "&7",
                    "&#FFFF00▶ &#FFFF00&l&nCLICK&r &#FFFF00to message"
            );
        }

        boolean economyEnabled = plugin.getFeatureManager().isEnabled("economy")
                && plugin.getEconomyService() != null;
        EconomyService economy = economyEnabled ? plugin.getEconomyService() : null;
        String money = economy != null ? economy.format(0) : "";

        List<String> resolved = new ArrayList<>(lines.size());
        for (String line : lines) {
            if (!economyEnabled && isEconomyHoverLine(line)) {
                continue;
            }
            resolved.add(line
                    .replace("{player}", playerName)
                    .replace("{money}", money)
                    .replace("{shards}", shardBalance)
                    .replace("{kills}", kills)
                    .replace("{deaths}", deaths)
                    .replace("{kd}", kd)
                    .replace("{playtime}", playtime)
                    .replace("{bounty}", bounty));
        }
        return TextUtil.parse(String.join("\n", resolved));
    }

    private static boolean isEconomyHoverLine(String line) {
        String lower = line.toLowerCase(Locale.ROOT);
        return line.contains("{money}") || line.contains("{bounty}")
                || lower.contains("money:") || lower.contains("bounty:");
    }
}
