package net.rarsmp.rarutils.quests;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.GuiCloseItems;
import net.rarsmp.rarutils.util.GuiUtil;
import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class QuestsGuiService {

    private final RarUtils plugin;
    private final Map<UUID, Boolean> navigating = new ConcurrentHashMap<>();

    public QuestsGuiService(RarUtils plugin) {
        this.plugin = plugin;
    }

    public void markNavigating(Player player) {
        navigating.put(player.getUniqueId(), true);
    }

    public boolean consumeNavigating(Player player) {
        return navigating.remove(player.getUniqueId()) != null;
    }

    public void open(Player player) {
        open(player, 0);
    }

    public void open(Player player, int page) {
        QuestService service = plugin.getQuestService();
        service.ensureAssignments(player);

        QuestRegistry registry = service.registry();
        FileConfiguration config = plugin.getQuestsConfig();
        List<Integer> slots = registry.listSlots();
        int perPage = slots.size();
        int totalSlots = registry.assignedSlotCount();
        int pages = Math.max(1, (totalSlots + perPage - 1) / perPage);
        int safePage = Math.max(0, Math.min(page, pages - 1));

        String title = config.getString("gui.title", "Daily Quests ( Page {page} )")
                .replace("{page}", String.valueOf(safePage + 1))
                .replace("{pages}", String.valueOf(pages));

        QuestsHolder holder = new QuestsHolder(safePage);
        int size = config.getInt("gui.size", 54);
        Inventory inventory = Bukkit.createInventory(holder, size, TextUtil.parseGuiTitle(title));
        holder.bind(inventory);

        ItemStack filler = filler(config);
        GuiUtil.applyOutlineFillers(inventory, filler);

        int activeSlot = config.getInt("gui.active-slot", 4);
        int closeSlot = config.getInt("gui.close-slot", 49);
        int prevSlot = config.getInt("gui.prev-slot", 48);
        int nextSlot = config.getInt("gui.next-slot", 50);

        inventory.setItem(activeSlot, activeQuestItem(player));
        inventory.setItem(closeSlot, GuiCloseItems.build(plugin));
        if (safePage > 0) {
            inventory.setItem(prevSlot, navItem(config, "prev"));
        }
        if (safePage + 1 < pages) {
            inventory.setItem(nextSlot, navItem(config, "next"));
        }

        int from = safePage * perPage;
        UUID uuid = player.getUniqueId();
        for (int i = 0; i < slots.size(); i++) {
            int slotIndex = from + i;
            if (slotIndex >= totalSlots) {
                continue;
            }
            QuestDefinition quest = service.questForSlot(uuid, slotIndex);
            if (quest == null) {
                continue;
            }
            inventory.setItem(slots.get(i), questItem(player, slotIndex, quest));
        }

        player.openInventory(inventory);
    }

    public int slotIndexAtGuiSlot(Player player, QuestsHolder holder, int guiSlot) {
        QuestRegistry registry = plugin.getQuestService().registry();
        List<Integer> slots = registry.listSlots();
        int index = slots.indexOf(guiSlot);
        if (index < 0) {
            return -1;
        }
        return holder.page() * slots.size() + index;
    }

    public QuestDefinition questAtSlot(Player player, QuestsHolder holder, int guiSlot) {
        int slotIndex = slotIndexAtGuiSlot(player, holder, guiSlot);
        if (slotIndex < 0) {
            return null;
        }
        return plugin.getQuestService().questForSlot(player.getUniqueId(), slotIndex);
    }

    public int pages() {
        QuestRegistry registry = plugin.getQuestService().registry();
        int totalSlots = registry.assignedSlotCount();
        return Math.max(1, (totalSlots + registry.slotsPerPage() - 1) / registry.slotsPerPage());
    }

    public boolean isActiveQuestSlot(int slot) {
        return slot == plugin.getQuestsConfig().getInt("gui.active-slot", 4);
    }

    public boolean isCloseSlot(int slot) {
        return slot == plugin.getQuestsConfig().getInt("gui.close-slot", 49);
    }

    public boolean isPrevSlot(int slot) {
        return slot == plugin.getQuestsConfig().getInt("gui.prev-slot", 48);
    }

    public boolean isNextSlot(int slot) {
        return slot == plugin.getQuestsConfig().getInt("gui.next-slot", 50);
    }

    private ItemStack activeQuestItem(Player player) {
        QuestService service = plugin.getQuestService();
        QuestDefinition active = service.activeQuest(player.getUniqueId());
        if (active == null) {
            return namedItem(Material.BARRIER, "&#AAAAAA&lNo Quest Active", List.of(
                    "&8Quests",
                    "&7",
                    "&#55AAFFInformation:",
                    "&#FFFFFFNo quest active",
                    "&7",
                    "&#AAAAAAStart one from the list below"), false);
        }
        return questItem(player, service.activeSlotIndex(player.getUniqueId()), active, true);
    }

    private ItemStack navItem(FileConfiguration config, String key) {
        Material material = Material.matchMaterial(config.getString("gui.nav." + key + ".material", "ARROW"));
        if (material == null) {
            material = Material.ARROW;
        }
        String name = config.getString("gui.nav." + key + ".name", key);
        return namedItem(material, name, List.of(), false);
    }

    private ItemStack questItem(Player player, int slotIndex, QuestDefinition quest) {
        return questItem(player, slotIndex, quest, false);
    }

    private ItemStack questItem(Player player, int slotIndex, QuestDefinition quest, boolean activeDisplay) {
        QuestService service = plugin.getQuestService();
        UUID uuid = player.getUniqueId();
        boolean completed = service.isSlotCompleted(uuid, slotIndex);
        boolean active = quest.id().equals(service.repository().get(uuid).activeQuestId());
        int progress = active || activeDisplay ? service.progress(uuid) : 0;
        long refreshRemaining = service.slotRefreshRemaining(uuid, slotIndex);

        Material material = quest.material();
        if (active || activeDisplay) {
            material = Material.CLOCK;
        }

        List<String> lore = new ArrayList<>();
        lore.add("&8Quests");
        lore.add("&7");
        lore.add("&#55AAFFDifficulty:");
        lore.add("&#FFFF00▶ " + quest.tier().displayName());
        lore.add("&7");
        lore.add("&#55AAFFInformation:");
        if (!quest.description().isEmpty()) {
            lore.addAll(quest.description());
        } else {
            lore.add("&#FFFFFF" + QuestObjectives.formatPlain(quest));
        }
        lore.add("&7");
        lore.add("&#55AAFFProgress:");
        if (completed) {
            lore.add("&#FFFF00▶ &#55FF55Completed");
            if (refreshRemaining > 0L) {
                lore.add("&#AAAAAARefreshes in &#FFFFFF" + service.formatCooldown(refreshRemaining));
            }
        } else if (active || activeDisplay) {
            lore.add("&#FFFF00▶ &#FFFFFF" + progress + "&#AAAAAA/&#FFFFFF" + quest.target());
        } else {
            lore.add("&#FFFF00▶ &#FFFFFFNot started");
        }
        lore.add("&7");
        lore.add("&#55AAFFRewards:");
        appendRewards(quest, lore);
        if (!completed) {
            lore.add("&7");
            if (active && !activeDisplay) {
                lore.add(TextUtil.guiClickLine("to stop quest"));
            } else if (activeDisplay) {
                lore.add("&#55FF55Currently active");
            } else if (!service.hasActiveQuest(uuid)) {
                lore.add(TextUtil.guiClickLine("to start"));
            }
        }

        return namedItem(material, quest.name(), lore, completed);
    }

    private void appendRewards(QuestDefinition quest, List<String> lore) {
        if (quest.shardsReward() > 0) {
            lore.add("&#FFFF00▶ &#FFFFFF" + quest.shardsReward() + " &#b347ffGems");
        }
        boolean hasMoney = quest.moneyReward() > 0 && plugin.getEconomyService() != null;
        if (hasMoney) {
            lore.add("&#FFFF00▶ &#FFFFFF$" + String.format("%.0f", quest.moneyReward()));
        }
        if (quest.shardsReward() <= 0 && !hasMoney && quest.commands().isEmpty()) {
            lore.add("&#FFFF00▶ &#FFFFFFNone configured");
        }
    }

    private ItemStack filler(FileConfiguration config) {
        Material material = Material.matchMaterial(config.getString("gui.filler", "GRAY_STAINED_GLASS_PANE"));
        if (material == null) {
            material = Material.GRAY_STAINED_GLASS_PANE;
        }
        return namedItem(material, " ", List.of(), false);
    }

    private ItemStack namedItem(Material material, String name, List<String> lore, boolean glint) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(TextUtil.parseGuiItemName(name));
            if (!lore.isEmpty()) {
                meta.lore(TextUtil.parseGuiLoreList(lore));
            }
            if (glint) {
                meta.addEnchant(Enchantment.UNBREAKING, 1, true);
                meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
            }
            item.setItemMeta(meta);
        }
        return item;
    }
}
