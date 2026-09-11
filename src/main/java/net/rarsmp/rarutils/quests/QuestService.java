package net.rarsmp.rarutils.quests;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.economy.EconomyService;
import net.kyori.adventure.title.Title;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class QuestService {

    private final RarUtils plugin;
    private final QuestRegistry registry;
    private final QuestRepository repository;

    public QuestService(RarUtils plugin, QuestRegistry registry, QuestRepository repository) {
        this.plugin = plugin;
        this.registry = registry;
        this.repository = repository;
    }

    public void start() {
    }

    public void stop() {
    }

    public QuestRegistry registry() {
        return registry;
    }

    public QuestRepository repository() {
        return repository;
    }

    public void ensureAssignments(Player player) {
        UUID uuid = player.getUniqueId();
        QuestRepository.PlayerQuestData data = repository.get(uuid);
        Map<Integer, QuestRepository.SlotAssignment> slots = new HashMap<>(data.slots());
        int count = registry.assignedSlotCount();
        long refreshMillis = registry.refreshMillis();
        long now = System.currentTimeMillis();
        boolean changed = false;

        List<String> activeIds = new ArrayList<>();
        for (QuestRepository.SlotAssignment assignment : slots.values()) {
            if (assignment != null && !assignment.questId().isBlank()) {
                activeIds.add(assignment.questId());
            }
        }

        for (int i = 0; i < count; i++) {
            QuestRepository.SlotAssignment assignment = slots.get(i);
            if (assignment == null || assignment.questId().isBlank()) {
                QuestDefinition rolled = registry.randomQuest(activeIds);
                if (rolled != null) {
                    slots.put(i, QuestRepository.SlotAssignment.fresh(rolled.id()));
                    activeIds.add(rolled.id());
                    changed = true;
                }
                continue;
            }
            if (assignment.completedAt() > 0L && now - assignment.completedAt() >= refreshMillis) {
                QuestDefinition rolled = registry.randomQuest(activeIds);
                if (rolled != null) {
                    slots.put(i, QuestRepository.SlotAssignment.fresh(rolled.id()));
                    activeIds.remove(assignment.questId());
                    activeIds.add(rolled.id());
                    changed = true;
                }
            }
        }

        if (changed) {
            repository.save(uuid, new QuestRepository.PlayerQuestData(
                    data.activeQuestId(), data.activeSlotIndex(), data.progress(), data.activeSince(), slots));
        }
    }

    public QuestRepository.SlotAssignment assignment(UUID uuid, int slotIndex) {
        return repository.get(uuid).slots().get(slotIndex);
    }

    public boolean isSlotCompleted(UUID uuid, int slotIndex) {
        QuestRepository.SlotAssignment assignment = assignment(uuid, slotIndex);
        return assignment != null && assignment.completedAt() > 0L;
    }

    public QuestDefinition questForSlot(UUID uuid, int slotIndex) {
        QuestRepository.SlotAssignment assignment = assignment(uuid, slotIndex);
        if (assignment == null || assignment.questId().isBlank()) {
            return null;
        }
        return registry.quest(assignment.questId());
    }

    public long slotRefreshRemaining(UUID uuid, int slotIndex) {
        QuestRepository.SlotAssignment assignment = assignment(uuid, slotIndex);
        if (assignment == null || assignment.completedAt() <= 0L) {
            return 0L;
        }
        return Math.max(0L, assignment.completedAt() + registry.refreshMillis() - System.currentTimeMillis());
    }

    public boolean hasActiveQuest(UUID uuid) {
        QuestRepository.PlayerQuestData data = repository.get(uuid);
        return data.activeQuestId() != null && !data.activeQuestId().isBlank();
    }

    public QuestDefinition activeQuest(UUID uuid) {
        QuestRepository.PlayerQuestData data = repository.get(uuid);
        if (data.activeQuestId() == null || data.activeQuestId().isBlank()) {
            return null;
        }
        return registry.quest(data.activeQuestId());
    }

    public int activeSlotIndex(UUID uuid) {
        return repository.get(uuid).activeSlotIndex();
    }

    public int progress(UUID uuid) {
        return repository.get(uuid).progress();
    }

    public String formatCooldown(long millis) {
        if (millis <= 0L) {
            return "0s";
        }
        long totalSeconds = millis / 1000L;
        long hours = totalSeconds / 3600L;
        long minutes = (totalSeconds % 3600L) / 60L;
        long seconds = totalSeconds % 60L;
        if (hours > 0) {
            return hours + "h " + minutes + "m " + seconds + "s";
        }
        if (minutes > 0) {
            return minutes + "m " + seconds + "s";
        }
        return seconds + "s";
    }

    public boolean startQuest(Player player, int slotIndex, QuestDefinition quest) {
        UUID uuid = player.getUniqueId();
        if (isSlotCompleted(uuid, slotIndex)) {
            return false;
        }
        if (hasActiveQuest(uuid)) {
            return false;
        }

        QuestRepository.PlayerQuestData current = repository.get(uuid);
        repository.save(uuid, new QuestRepository.PlayerQuestData(
                quest.id(), slotIndex, 0, System.currentTimeMillis(), current.slots()));

        player.showTitle(Title.title(
                TextUtil.parse(plugin.getQuestsConfig().getString("messages.started-title", "&#55FF55&lQUEST STARTED")),
                TextUtil.parse(QuestObjectives.formatSubtitle(quest)),
                Title.Times.times(Duration.ofMillis(250), Duration.ofSeconds(2), Duration.ofMillis(500))
        ));
        MessageUtil.sendFeature(player, plugin.getQuestsConfig(), "quest-started",
                "{quest}", QuestObjectives.formatPlain(quest));
        return true;
    }

    public void addProgress(Player player, int amount) {
        UUID uuid = player.getUniqueId();
        QuestDefinition quest = activeQuest(uuid);
        if (quest == null || amount <= 0) {
            return;
        }
        QuestRepository.PlayerQuestData data = repository.get(uuid);
        int next = data.progress() + amount;
        if (next >= quest.target()) {
            completeQuest(player, quest, data);
            return;
        }
        repository.save(uuid, new QuestRepository.PlayerQuestData(
                data.activeQuestId(), data.activeSlotIndex(), next, data.activeSince(), data.slots()));
    }

    public void setProgress(Player player, int value) {
        UUID uuid = player.getUniqueId();
        QuestDefinition quest = activeQuest(uuid);
        if (quest == null) {
            return;
        }
        QuestRepository.PlayerQuestData data = repository.get(uuid);
        if (value >= quest.target()) {
            completeQuest(player, quest, data);
            return;
        }
        repository.save(uuid, new QuestRepository.PlayerQuestData(
                data.activeQuestId(), data.activeSlotIndex(), value, data.activeSince(), data.slots()));
    }

    private void completeQuest(Player player, QuestDefinition quest, QuestRepository.PlayerQuestData data) {
        UUID uuid = player.getUniqueId();
        Map<Integer, QuestRepository.SlotAssignment> slots = new HashMap<>(data.slots());
        int slotIndex = data.activeSlotIndex();
        QuestRepository.SlotAssignment assignment = slots.get(slotIndex);
        if (assignment != null) {
            slots.put(slotIndex, new QuestRepository.SlotAssignment(assignment.questId(), System.currentTimeMillis()));
        }

        repository.save(uuid, new QuestRepository.PlayerQuestData("", -1, 0, 0L, slots));
        grantRewards(player, quest);
        MessageUtil.sendFeature(player, plugin.getQuestsConfig(), "quest-complete", "{quest}", quest.name());
        player.showTitle(Title.title(
                TextUtil.parse(plugin.getQuestsConfig().getString("messages.complete-title", "&#55FF55&lQUEST COMPLETE")),
                TextUtil.parse(quest.name()),
                Title.Times.times(Duration.ofMillis(250), Duration.ofSeconds(2), Duration.ofMillis(500))
        ));
    }

    private void grantRewards(Player player, QuestDefinition quest) {
        if (quest.shardsReward() > 0 && plugin.getShardBalanceService() != null) {
            plugin.getShardBalanceService().addShards(player.getUniqueId(), quest.shardsReward());
        }
        if (quest.moneyReward() > 0) {
            EconomyService economy = plugin.getEconomyService();
            if (economy != null) {
                economy.addBalance(player, quest.moneyReward());
            }
        }
        for (String command : quest.commands()) {
            String parsed = command
                    .replace("{player}", player.getName())
                    .replace("{uuid}", player.getUniqueId().toString());
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), parsed);
        }
    }

    public void cancelActive(Player player) {
        UUID uuid = player.getUniqueId();
        QuestDefinition quest = activeQuest(uuid);
        if (quest == null) {
            return;
        }
        cancelActive(uuid);
        MessageUtil.sendFeature(player, plugin.getQuestsConfig(), "quest-cancelled",
                "{quest}", QuestObjectives.formatPlain(quest));
    }

    public void cancelActive(UUID uuid) {
        QuestRepository.PlayerQuestData data = repository.get(uuid);
        if (data.activeQuestId() == null || data.activeQuestId().isBlank()) {
            return;
        }
        repository.save(uuid, new QuestRepository.PlayerQuestData("", -1, 0, 0L, data.slots()));
    }
}
