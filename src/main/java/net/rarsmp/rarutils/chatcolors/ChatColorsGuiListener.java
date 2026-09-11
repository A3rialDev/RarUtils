package net.rarsmp.rarutils.chatcolors;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.shardshop.ShardBalanceService;
import net.rarsmp.rarutils.util.GuiUtil;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.SoundUtil;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;

public final class ChatColorsGuiListener implements Listener {

    private final RarUtils plugin;

    public ChatColorsGuiListener(RarUtils plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof ChatColorsHolder holder)) {
            return;
        }
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (event.getClickedInventory() == null || event.getClickedInventory() != event.getView().getTopInventory()) {
            return;
        }
        event.setCancelled(true);

        ChatColorsGuiService gui = plugin.getChatColorsGuiService();
        PlayerChatColorService colors = plugin.getPlayerChatColorService();
        if (gui == null || colors == null) {
            return;
        }
        if (!GuiUtil.hasTopInventoryItem(event)) {
            return;
        }

        FileConfiguration config = plugin.getChatColorsConfig();
        int slot = event.getSlot();

        int prevSlot = config.getInt("gui.controls.prev-slot", 48);
        int nextSlot = config.getInt("gui.controls.next-slot", 50);
        int clearSlot = config.getInt("gui.controls.clear-slot", 3);
        int closeSlot = config.getInt("gui.controls.close-slot", 49);
        int infoSlot = config.getInt("gui.controls.info-slot", 4);
        int equippedSlot = config.getInt("gui.controls.equipped-slot", 5);

        if (slot == closeSlot) {
            if (gui.shouldReturnToShardshop(player) && plugin.getShardshopGuiService() != null) {
                gui.markNavigating(player);
                gui.clearReturnToShardshop(player);
                plugin.getShardshopGuiService().markNavigating(player);
                plugin.getShardshopGuiService().openCosmeticHub(player);
                return;
            }
            gui.markNavigating(player);
            gui.clearReturnToShardshop(player);
            player.closeInventory();
            return;
        }
        if (slot == prevSlot && holder.page() > 0) {
            SoundUtil.play(player, config, "page-turn");
            gui.markNavigating(player);
            gui.open(player, holder.page() - 1);
            return;
        }
        if (slot == nextSlot && holder.page() + 1 < gui.pages(colors)) {
            SoundUtil.play(player, config, "page-turn");
            gui.markNavigating(player);
            gui.open(player, holder.page() + 1);
            return;
        }
        if (slot == clearSlot) {
            colors.clearSelected(player.getUniqueId());
            SoundUtil.play(player, config, "clear");
            MessageUtil.sendFeature(player, config, "color-cleared");
            gui.markNavigating(player);
            gui.open(player, holder.page());
            return;
        }
        if (slot == infoSlot || slot == equippedSlot) {
            return;
        }

        ChatColorDefinition color = gui.colorAtSlot(player, holder, slot);
        if (color == null) {
            return;
        }

        if (color.id().equals(colors.getSelectedId(player.getUniqueId()))) {
            return;
        }

        boolean owned = colors.owns(player.getUniqueId(), color.id()) || color.defaultOwned();
        if (owned) {
            colors.grant(player.getUniqueId(), color.id());
            colors.setSelected(player.getUniqueId(), color.id());
            SoundUtil.play(player, config, "select");
            MessageUtil.sendFeature(player, config, "color-equipped", "color", gui.formatStatusName(color));
            gui.markNavigating(player);
            gui.open(player, holder.page());
            return;
        }

        ShardBalanceService shards = plugin.getShardBalanceService();
        if (shards == null) {
            return;
        }
        long balance = shards.getBalance(player);
        if (balance < color.price()) {
            SoundUtil.play(player, config, "fail");
            long needed = Math.max(1L, color.price() - balance);
            MessageUtil.sendFeature(player, config, "insufficient-shards",
                    "{amount}", "&#b347ff" + needed);
            return;
        }
        if (!shards.removeShards(player.getUniqueId(), color.price())) {
            SoundUtil.play(player, config, "fail");
            long needed = Math.max(1L, color.price() - shards.getBalance(player));
            MessageUtil.sendFeature(player, config, "insufficient-shards",
                    "{amount}", "&#b347ff" + needed);
            return;
        }

        // Purchase only — the player clicks again to equip (no auto-equip).
        colors.grant(player.getUniqueId(), color.id());
        SoundUtil.play(player, config, "purchase");
        MessageUtil.sendFeature(player, config, "color-purchased",
                "color", gui.formatStatusName(color),
                "price", String.valueOf(color.price()));
        gui.markNavigating(player);
        gui.open(player, holder.page());
    }

    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        if (!(event.getInventory().getHolder() instanceof ChatColorsHolder)) {
            return;
        }
        if (!(event.getPlayer() instanceof Player player)) {
            return;
        }
        ChatColorsGuiService gui = plugin.getChatColorsGuiService();
        if (gui == null) {
            return;
        }
        if (gui.consumeNavigating(player)) {
            return;
        }
        if (gui.shouldReturnToShardshop(player)) {
            gui.clearReturnToShardshop(player);
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (!player.isOnline() || plugin.getShardshopGuiService() == null) {
                    return;
                }
                plugin.getShardshopGuiService().markNavigating(player);
                plugin.getShardshopGuiService().openCosmeticHub(player);
            });
        }
    }
}
