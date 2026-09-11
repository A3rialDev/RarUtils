package net.rarsmp.rarutils.quests;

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

public final class QuestsGuiListener implements Listener {

    private final RarUtils plugin;

    public QuestsGuiListener(RarUtils plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof QuestsHolder holder)) {
            return;
        }
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (event.getClickedInventory() == null || event.getClickedInventory() != event.getView().getTopInventory()) {
            return;
        }
        event.setCancelled(true);

        QuestsGuiService gui = plugin.getQuestsGuiService();
        QuestService service = plugin.getQuestService();
        if (gui == null || service == null) {
            return;
        }
        if (!GuiUtil.hasTopInventoryItem(event)) {
            return;
        }

        FileConfiguration config = plugin.getQuestsConfig();
        SoundUtil.play(player, config, "ui-click");
        int slot = event.getSlot();

        if (gui.isCloseSlot(slot)) {
            player.closeInventory();
            return;
        }
        if (gui.isPrevSlot(slot) && holder.page() > 0) {
            gui.markNavigating(player);
            gui.open(player, holder.page() - 1);
            return;
        }
        if (gui.isNextSlot(slot) && holder.page() + 1 < gui.pages()) {
            gui.markNavigating(player);
            gui.open(player, holder.page() + 1);
            return;
        }
        if (gui.isActiveQuestSlot(slot)) {
            return;
        }

        int slotIndex = gui.slotIndexAtGuiSlot(player, holder, slot);
        QuestDefinition quest = gui.questAtSlot(player, holder, slot);
        if (quest == null || slotIndex < 0) {
            return;
        }

        if (service.isSlotCompleted(player.getUniqueId(), slotIndex)) {
            return;
        }

        String activeId = service.repository().get(player.getUniqueId()).activeQuestId();
        if (quest.id().equals(activeId)) {
            service.cancelActive(player);
            SoundUtil.play(player, config, "quest-cancel");
            gui.markNavigating(player);
            gui.open(player, holder.page());
            return;
        }

        if (service.hasActiveQuest(player.getUniqueId())) {
            MessageUtil.sendFeature(player, config, "already-active");
            return;
        }

        if (service.startQuest(player, slotIndex, quest)) {
            SoundUtil.play(player, config, "quest-start");
            gui.markNavigating(player);
            gui.open(player, holder.page());
        }
    }

    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        if (!(event.getInventory().getHolder() instanceof QuestsHolder)) {
            return;
        }
        if (!(event.getPlayer() instanceof Player player)) {
            return;
        }
        QuestsGuiService gui = plugin.getQuestsGuiService();
        if (gui != null) {
            gui.consumeNavigating(player);
        }
    }
}
