package net.rarsmp.rarutils.rewards;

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

public final class RewardsGuiService {

    private final RarUtils plugin;
    private final Map<UUID, Boolean> navigating = new ConcurrentHashMap<>();

    public RewardsGuiService(RarUtils plugin) {
        this.plugin = plugin;
    }

    public void markNavigating(Player player) {
        navigating.put(player.getUniqueId(), true);
    }

    public boolean consumeNavigating(Player player) {
        return navigating.remove(player.getUniqueId()) != null;
    }

    public void openMain(Player player) {
        RewardRegistry registry = plugin.getRewardService().registry();
        FileConfiguration config = plugin.getRewardsConfig();
        String title = config.getString("gui.main.title", "Rewards");
        RewardsHolder holder = new RewardsHolder(RewardsHolder.View.MAIN, "", 0);
        int size = config.getInt("gui.main.size", 27);
        Inventory inventory = Bukkit.createInventory(holder, size, TextUtil.parseGuiTitle(title));
        holder.bind(inventory);

        for (RewardCategoryDefinition category : registry.categories().values()) {
            inventory.setItem(category.slot(), categoryItem(category));
        }

        player.openInventory(inventory);
    }

    public void openCategory(Player player, String categoryId, int page) {
        RewardService service = plugin.getRewardService();
        RewardRegistry registry = service.registry();
        RewardCategoryDefinition category = registry.category(categoryId);
        if (category == null) {
            openMain(player);
            return;
        }

        FileConfiguration config = plugin.getRewardsConfig();
        List<RewardDefinition> rewards = registry.rewardsForCategory(categoryId);
        List<Integer> slots = registry.listSlots();
        int perPage = slots.size();
        int pages = Math.max(1, (rewards.size() + perPage - 1) / perPage);
        int safePage = Math.max(0, Math.min(page, pages - 1));

        String title = config.getString("gui.category.title", "{label} ( Page {page} )")
                .replace("{label}", category.guiTitle())
                .replace("{page}", String.valueOf(safePage + 1))
                .replace("{pages}", String.valueOf(pages))
                .replace("{category}", category.guiTitle());

        RewardsHolder holder = new RewardsHolder(RewardsHolder.View.CATEGORY, categoryId, safePage);
        int size = config.getInt("gui.category.size", 54);
        Inventory inventory = Bukkit.createInventory(holder, size, TextUtil.parseGuiTitle(title));
        holder.bind(inventory);

        ItemStack filler = filler(config);
        GuiUtil.applyOutlineFillers(inventory, filler);

        int closeSlot = config.getInt("gui.category.close-slot", 49);
        int prevSlot = config.getInt("gui.category.prev-slot", 48);
        int nextSlot = config.getInt("gui.category.next-slot", 50);

        inventory.setItem(closeSlot, GuiCloseItems.build(plugin));
        inventory.setItem(prevSlot, navItem(config, "prev", safePage > 0));
        inventory.setItem(nextSlot, navItem(config, "next", safePage + 1 < pages));

        int from = safePage * perPage;
        for (int i = 0; i < slots.size(); i++) {
            int absolute = from + i;
            if (absolute >= rewards.size()) {
                continue;
            }
            inventory.setItem(slots.get(i), rewardItem(player, rewards.get(absolute)));
        }

        player.openInventory(inventory);
    }

    public RewardDefinition rewardAtSlot(Player player, RewardsHolder holder, int slot) {
        if (holder.view() != RewardsHolder.View.CATEGORY) {
            return null;
        }
        RewardRegistry registry = plugin.getRewardService().registry();
        List<Integer> slots = registry.listSlots();
        int index = slots.indexOf(slot);
        if (index < 0) {
            return null;
        }
        List<RewardDefinition> rewards = registry.rewardsForCategory(holder.categoryId());
        int absolute = holder.page() * slots.size() + index;
        if (absolute < 0 || absolute >= rewards.size()) {
            return null;
        }
        return rewards.get(absolute);
    }

    public int pages(String categoryId) {
        RewardRegistry registry = plugin.getRewardService().registry();
        int count = registry.rewardsForCategory(categoryId).size();
        return Math.max(1, (count + registry.slotsPerPage() - 1) / registry.slotsPerPage());
    }

    public boolean isCloseSlot(int slot) {
        return slot == plugin.getRewardsConfig().getInt("gui.category.close-slot", 49);
    }

    public boolean isPrevSlot(int slot) {
        return slot == plugin.getRewardsConfig().getInt("gui.category.prev-slot", 48);
    }

    public boolean isNextSlot(int slot) {
        return slot == plugin.getRewardsConfig().getInt("gui.category.next-slot", 50);
    }

    private ItemStack categoryItem(RewardCategoryDefinition category) {
        List<String> lore = new ArrayList<>();
        lore.add("&8Rewards");
        lore.add("&7");
        lore.add("&#55AAFFInformation:");
        if (category.lore().isEmpty()) {
            lore.add("&#FFFFFFOpen this category");
        } else {
            lore.addAll(category.lore());
        }
        lore.add("&7");
        lore.add(TextUtil.guiClickLine("to open"));
        return namedItem(category.material(), category.name(), lore, false);
    }

    private ItemStack navItem(FileConfiguration config, String key, boolean active) {
        Material material = Material.matchMaterial(config.getString("gui.nav." + key + ".material", "ARROW"));
        if (material == null) {
            material = Material.ARROW;
        }
        String name = config.getString("gui.nav." + key + ".name", key);
        String loreKey = active ? "lore" : "disabled-lore";
        List<String> lore = config.getStringList("gui.nav." + key + "." + loreKey);
        if (lore.isEmpty() && !active) {
            lore = config.getStringList("gui.nav." + key + ".lore");
        }
        return namedItem(material, name, lore, false);
    }

    private ItemStack rewardItem(Player player, RewardDefinition reward) {
        RewardService service = plugin.getRewardService();
        UUID uuid = player.getUniqueId();
        boolean claimed = service.isClaimed(uuid, reward.id());
        long current = service.currentProgress(uuid, reward);
        boolean ready = !claimed && current >= reward.target();

        List<String> lore = new ArrayList<>();
        lore.add("&8Rewards");
        lore.add("&7");
        lore.add("&#55AAFFInformation:");
        if (!reward.description().isEmpty()) {
            lore.addAll(reward.description());
        } else {
            lore.add("&#FFFFFFReach &#FFFF00" + RewardService.formatTarget(reward));
        }
        lore.add("&7");
        lore.add("&#55AAFFProgress:");
        if (claimed) {
            lore.add("&#FFFF00▶ &#55FF55Claimed");
        } else if (reward.type() == RewardType.DAILY) {
            int next = service.nextDailyDay(player.getUniqueId());
            if (ready) {
                lore.add("&#FFFF00▶ &#55FF55Ready to claim");
            } else if (reward.target() < next) {
                lore.add("&#FFFF00▶ &#55FF55Completed");
            } else if (reward.target() > next) {
                lore.add("&#FFFF00▶ &#E74C3CLocked");
            } else if (service.claimedDailyToday(player.getUniqueId())) {
                lore.add("&#FFFF00▶ &#AAAAAACome back tomorrow");
            } else {
                lore.add("&#FFFF00▶ &#E74C3CLocked");
            }
        } else {
            lore.add("&#FFFF00▶ &#FFFFFF" + Math.min(current, reward.target()) + "&#AAAAAA/&#FFFFFF" + reward.target());
        }
        lore.add("&7");
        lore.add("&#55AAFFRewards:");
        appendRewards(reward, lore);
        if (!claimed) {
            lore.add("&7");
            if (ready) {
                lore.add(TextUtil.guiClickLine("to claim"));
            } else {
                lore.add("&#AAAAAAKeep playing to unlock");
            }
        }

        return namedItem(reward.material(), reward.name(), lore, claimed);
    }

    private void appendRewards(RewardDefinition reward, List<String> lore) {
        if (reward.shardsReward() > 0) {
            lore.add("&#FFFF00▶ &#FFFFFF" + reward.shardsReward() + " &#b347ffShards");
        }
        boolean hasMoney = reward.moneyReward() > 0 && plugin.getEconomyService() != null;
        if (hasMoney) {
            lore.add("&#FFFF00▶ &#FFFFFF$" + String.format("%.0f", reward.moneyReward()));
        }
        if (reward.shardsReward() <= 0 && !hasMoney && reward.commands().isEmpty()) {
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
