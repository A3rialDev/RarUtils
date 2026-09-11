package net.rarsmp.rarutils.rewards;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.GuiUtil;
import net.rarsmp.rarutils.util.SoundUtil;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;

public final class RewardsGuiListener implements Listener {

    private final RarUtils plugin;

    public RewardsGuiListener(RarUtils plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof RewardsHolder holder)) {
            return;
        }
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (event.getClickedInventory() == null || event.getClickedInventory() != event.getView().getTopInventory()) {
            return;
        }
        event.setCancelled(true);

        RewardsGuiService gui = plugin.getRewardsGuiService();
        RewardService service = plugin.getRewardService();
        if (gui == null || service == null) {
            return;
        }
        if (!GuiUtil.hasTopInventoryItem(event)) {
            return;
        }

        FileConfiguration config = plugin.getRewardsConfig();
        SoundUtil.play(player, config, "ui-click");
        int slot = event.getSlot();

        if (holder.view() == RewardsHolder.View.MAIN) {
            RewardCategoryDefinition category = service.registry().categories().values().stream()
                    .filter(entry -> entry.slot() == slot)
                    .findFirst()
                    .orElse(null);
            if (category != null) {
                gui.markNavigating(player);
                gui.openCategory(player, category.id(), 0);
            }
            return;
        }

        if (gui.isCloseSlot(slot)) {
            gui.markNavigating(player);
            gui.openMain(player);
            return;
        }
        if (gui.isPrevSlot(slot) && holder.page() > 0) {
            gui.markNavigating(player);
            gui.openCategory(player, holder.categoryId(), holder.page() - 1);
            return;
        }
        if (gui.isNextSlot(slot) && holder.page() + 1 < gui.pages(holder.categoryId())) {
            gui.markNavigating(player);
            gui.openCategory(player, holder.categoryId(), holder.page() + 1);
            return;
        }

        RewardDefinition reward = gui.rewardAtSlot(player, holder, slot);
        if (reward == null) {
            return;
        }

        if (service.isClaimed(player.getUniqueId(), reward.id())) {
            return;
        }

        if (service.canClaim(player, reward)) {
            if (service.claim(player, reward)) {
                SoundUtil.play(player, config, "reward-claim");
                gui.markNavigating(player);
                gui.openCategory(player, holder.categoryId(), holder.page());
            }
            return;
        }

        service.sendNotEnough(player, reward, reward.target() - service.currentProgress(player.getUniqueId(), reward));
    }

    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        if (!(event.getInventory().getHolder() instanceof RewardsHolder holder)) {
            return;
        }
        if (!(event.getPlayer() instanceof Player player)) {
            return;
        }
        RewardsGuiService gui = plugin.getRewardsGuiService();
        if (gui == null || gui.consumeNavigating(player)) {
            return;
        }
        if (holder.view() == RewardsHolder.View.CATEGORY) {
            plugin.getServer().getScheduler().runTask(plugin, () -> gui.openMain(player));
        }
    }
}
