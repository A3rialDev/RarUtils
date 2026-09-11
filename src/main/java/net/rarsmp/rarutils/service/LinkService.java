package net.rarsmp.rarutils.service;



import net.kyori.adventure.text.Component;

import net.rarsmp.rarutils.RarUtils;

import net.rarsmp.rarutils.util.SoundUtil;

import net.rarsmp.rarutils.util.TextUtil;

import org.bukkit.configuration.file.FileConfiguration;

import org.bukkit.entity.Player;



import java.util.List;



public final class LinkService {



    private final RarUtils plugin;



    public LinkService(RarUtils plugin) {

        this.plugin = plugin;

    }



    public void sendDiscord(Player player) {
        sendLink(player, "discord", false);
    }

    public void sendStore(Player player) {
        sendLink(player, "store", false);
    }

    public void sendRanks(Player player) {
        sendLink(player, "ranks", false);
    }

    public void sendWebsite(Player player) {
        sendLink(player, "website", false);
    }

    public void broadcastLink(String type) {
        for (Player player : plugin.getServer().getOnlinePlayers()) {
            sendLink(player, type, true);
        }
    }

    public void sendLink(Player player, String type) {
        sendLink(player, type, false);
    }

    private void sendLink(Player player, String type, boolean announcement) {
        if (announcement && plugin.getPlayerSettingsService() != null
                && !plugin.getPlayerSettingsService().getBooleanOrDefault(player, "announcement-notifications", true)) {
            return;
        }
        FileConfiguration guis = plugin.getLinksConfig();
        SoundUtil.play(player, guis, "link");

        if (!announcement) {
            String actionBarKey = "chat-messages.actionbar." + type + "-link-sent";
            String fallback = guis.getString("chat-messages.actionbar.link-sent", "&7Link sent in chat");
            String actionBarRaw = guis.getString(actionBarKey, fallback);
            Component actionBar = TextUtil.parse(actionBarRaw);
            player.sendActionBar(actionBar);
        }

        String link = guis.getString("links." + type, "");

        if (link.isBlank()) {

            link = guis.getString("links.discord", "");

        }

        String urlOverride = guis.getString("links." + type + "-url", "");

        String openUrl = urlOverride.isBlank() ? TextUtil.normalizeUrl(link) : TextUtil.normalizeUrl(urlOverride);

        String clickAction = guis.getString("links.click-action", "open");

        String hoverRaw = guis.getString("chat-messages." + type + ".hover", "&7Click to open link");

        Component hover = TextUtil.parse(hoverRaw);



        List<String> chatLines = guis.getStringList("chat-messages." + type + ".lines");

        for (String line : chatLines) {

            Component message = TextUtil.parseLinkLine(line, link, link, openUrl, hover, clickAction);

            player.sendMessage(message);

        }

    }

}

