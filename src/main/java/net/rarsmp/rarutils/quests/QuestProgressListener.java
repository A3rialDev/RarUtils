package net.rarsmp.rarutils.quests;

import net.rarsmp.rarutils.RarUtils;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerMoveEvent;

public final class QuestProgressListener implements Listener {

    private final RarUtils plugin;

    public QuestProgressListener(RarUtils plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onKill(EntityDeathEvent event) {
        Player killer = event.getEntity().getKiller();
        if (killer == null) {
            return;
        }
        QuestService service = plugin.getQuestService();
        if (service == null) {
            return;
        }
        QuestDefinition quest = service.activeQuest(killer.getUniqueId());
        if (quest == null || quest.type() != QuestType.KILL) {
            return;
        }
        if (quest.entityType() != null && event.getEntityType() != quest.entityType()) {
            return;
        }
        service.addProgress(killer, 1);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        Player player = event.getPlayer();
        QuestService service = plugin.getQuestService();
        if (service == null) {
            return;
        }
        QuestDefinition quest = service.activeQuest(player.getUniqueId());
        if (quest == null || quest.type() != QuestType.MINING) {
            return;
        }
        Material type = event.getBlock().getType();
        if (!quest.blockTypes().isEmpty() && !quest.blockTypes().contains(type)) {
            return;
        }
        service.addProgress(player, 1);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        if (event.getTo() == null) {
            return;
        }
        Location from = event.getFrom();
        Location to = event.getTo();
        if (from.getBlockX() == to.getBlockX()
                && from.getBlockY() == to.getBlockY()
                && from.getBlockZ() == to.getBlockZ()) {
            return;
        }
        Player player = event.getPlayer();
        QuestService service = plugin.getQuestService();
        if (service == null) {
            return;
        }
        QuestDefinition quest = service.activeQuest(player.getUniqueId());
        if (quest == null) {
            return;
        }
        if (quest.type() == QuestType.WALK) {
            service.addProgress(player, (int) Math.max(1, Math.round(from.distance(to))));
            return;
        }
        if (quest.type() == QuestType.VISIT_WORLD
                && to.getWorld() != null
                && to.getWorld().getName().equalsIgnoreCase(quest.worldName())) {
            service.setProgress(player, quest.target());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onWorldChange(PlayerChangedWorldEvent event) {
        Player player = event.getPlayer();
        QuestService service = plugin.getQuestService();
        if (service == null) {
            return;
        }
        QuestDefinition quest = service.activeQuest(player.getUniqueId());
        if (quest == null || quest.type() != QuestType.VISIT_WORLD) {
            return;
        }
        if (player.getWorld().getName().equalsIgnoreCase(quest.worldName())) {
            service.setProgress(player, quest.target());
        }
    }
}
