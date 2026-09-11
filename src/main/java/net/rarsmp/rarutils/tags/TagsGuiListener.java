package net.rarsmp.rarutils.tags;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.GuiUtil;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.SoundUtil;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;

public final class TagsGuiListener implements Listener {

    private final RarUtils plugin;

    public TagsGuiListener(RarUtils plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof TagsHolder holder)) {
            return;
        }
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (event.getClickedInventory() == null || event.getClickedInventory() != event.getView().getTopInventory()) {
            return;
        }
        event.setCancelled(true);

        TagsGuiService gui = plugin.getTagsGuiService();
        PlayerTagService tags = plugin.getPlayerTagService();
        if (gui == null || tags == null) {
            return;
        }
        if (!GuiUtil.hasTopInventoryItem(event)) {
            return;
        }

        FileConfiguration config = plugin.getTagsConfig();
        int slot = event.getSlot();
        SoundUtil.play(player, config, "ui-click");

        int prevSlot = controlSlot(config, "prev-slot", 48);
        int nextSlot = controlSlot(config, "next-slot", 50);
        int clearSlot = controlSlot(config, "clear-slot", 3);
        int spySlot = controlSlot(config, "search-spy-slot", 4);
        int favSlot = controlSlot(config, "favorites-slot", 5);
        int closeSlot = controlSlot(config, "close-slot", 49);

        if (slot == closeSlot) {
            gui.markNavigating(player);
            player.closeInventory();
            return;
        }

        if (slot == prevSlot && holder.page() > 0) {
            SoundUtil.play(player, config, "page-turn");
            gui.markNavigating(player);
            gui.open(player, holder.view(), holder.page() - 1, holder.search());
            return;
        }
        if (slot == nextSlot && holder.page() + 1 < gui.pages(player, holder)) {
            SoundUtil.play(player, config, "page-turn");
            gui.markNavigating(player);
            gui.open(player, holder.view(), holder.page() + 1, holder.search());
            return;
        }
        if (slot == clearSlot) {
            tags.clearSelected(player.getUniqueId());
            SoundUtil.play(player, config, "clear");
            MessageUtil.sendFeature(player, config, "tag-cleared");
            refreshNametag(player);
            gui.markNavigating(player);
            gui.open(player, holder.view(), holder.page(), holder.search());
            return;
        }
        if (slot == spySlot) {
            plugin.getSignSearchService().openTagsSearch(player, holder);
            return;
        }
        if (slot == favSlot) {
            TagsHolder.View next = holder.view() == TagsHolder.View.FAVORITES
                    ? TagsHolder.View.BROWSE
                    : TagsHolder.View.FAVORITES;
            gui.markNavigating(player);
            gui.open(player, next, 0, holder.search());
            return;
        }

        TagDefinition tag = gui.tagAtSlot(player, holder, slot);
        if (tag == null) {
            return;
        }
        if (!tags.owns(player.getUniqueId(), tag.id())) {
            MessageUtil.sendFeature(player, config, "not-owned");
            return;
        }

        if (holder.view() == TagsHolder.View.FAVORITES) {
            boolean added = tags.toggleFavorite(player.getUniqueId(), tag.id());
            SoundUtil.play(player, config, "favorite");
            MessageUtil.sendFeature(player, config, added ? "favorite-added" : "favorite-removed",
                    "tag", tag.formattedDisplay());
            gui.markNavigating(player);
            gui.open(player, holder.view(), holder.page(), holder.search());
            return;
        }

        if (event.isShiftClick()) {
            boolean added = tags.toggleFavorite(player.getUniqueId(), tag.id());
            SoundUtil.play(player, config, "favorite");
            MessageUtil.sendFeature(player, config, added ? "favorite-added" : "favorite-removed",
                    "tag", tag.formattedDisplay());
            gui.markNavigating(player);
            gui.open(player, holder.view(), holder.page(), holder.search());
            return;
        }

        tags.setSelected(player.getUniqueId(), tag.id());
        SoundUtil.play(player, config, "select");
        MessageUtil.sendFeature(player, config, "tag-selected", "tag", tag.formattedDisplay());
        refreshNametag(player);
        gui.markNavigating(player);
        gui.open(player, holder.view(), holder.page(), holder.search());
    }

    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        if (!(event.getInventory().getHolder() instanceof TagsHolder)) {
            return;
        }
        if (!(event.getPlayer() instanceof Player player)) {
            return;
        }
        TagsGuiService gui = plugin.getTagsGuiService();
        if (gui != null && !gui.consumeNavigating(player)) {
            plugin.getSignSearchService().cleanup(player);
        }
    }

    private static int controlSlot(FileConfiguration config, String key, int fallback) {
        String controlsPath = "gui.controls." + key;
        if (config.contains(controlsPath)) {
            return config.getInt(controlsPath, fallback);
        }
        return config.getInt("gui." + key, fallback);
    }

    private void refreshNametag(Player player) {
        if (plugin.getNameTagService() instanceof net.rarsmp.rarutils.nametag.NameTagService nameTagService) {
            nameTagService.refreshAppearance(player);
        }
    }
}
