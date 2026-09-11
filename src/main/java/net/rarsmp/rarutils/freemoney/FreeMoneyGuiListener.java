package net.rarsmp.rarutils.freemoney;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.shardshop.ShardBalanceService;
import net.rarsmp.rarutils.util.GuiUtil;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.SoundUtil;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;

public final class FreeMoneyGuiListener implements Listener {

    private final RarUtils plugin;

    public FreeMoneyGuiListener(RarUtils plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof FreeMoneyHolder)) {
            return;
        }
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (event.getClickedInventory() == null || event.getClickedInventory() != event.getView().getTopInventory()) {
            return;
        }
        event.setCancelled(true);

        FreeMoneyGuiService gui = plugin.getFreeMoneyGuiService();
        FreeMoneyService service = plugin.getFreeMoneyService();
        if (gui == null || service == null) {
            return;
        }
        if (!GuiUtil.hasTopInventoryItem(event)) {
            return;
        }

        FileConfiguration config = plugin.getFreeMoneyConfig();
        int slot = event.getSlot();
        SoundUtil.play(player, config, "ui-click");

        if (slot == gui.closeSlot()) {
            player.closeInventory();
            return;
        }
        if (slot != gui.claimSlot()) {
            return;
        }
        if (service.hasClaimed(player.getUniqueId())) {
            SoundUtil.play(player, config, "fail");
            MessageUtil.sendFeature(player, config, "already-claimed");
            return;
        }

        ShardBalanceService shards = plugin.getShardBalanceService();
        if (shards == null) {
            MessageUtil.sendFeature(player, config, "shards-disabled");
            return;
        }

        long amount = service.rewardShards();
        shards.addShards(player.getUniqueId(), amount);
        service.markClaimed(player.getUniqueId());
        SoundUtil.play(player, config, "claim");
        String formatted = shards.format(amount);
        MessageUtil.sendFeature(player, config, "claimed", "{amount}", formatted);
        gui.open(player);
    }
}
