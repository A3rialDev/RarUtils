package net.rarsmp.rarutils.freemoney;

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

public final class FreeMoneyGuiService {

    private final RarUtils plugin;

    public FreeMoneyGuiService(RarUtils plugin) {
        this.plugin = plugin;
    }

    public void open(Player player) {
        FreeMoneyService service = plugin.getFreeMoneyService();
        if (service == null) {
            return;
        }
        FileConfiguration config = plugin.getFreeMoneyConfig();
        int size = config.getInt("gui.size", 27);
        String title = config.getString("gui.title", "Free Money");
        FreeMoneyHolder holder = new FreeMoneyHolder();
        Inventory inventory = Bukkit.createInventory(holder, size, TextUtil.parseGuiTitle(title));
        holder.bind(inventory);

        int claimSlot = config.getInt("gui.claim-slot", 13);
        int closeSlot = config.getInt("gui.close-slot", 18);
        ItemStack filler = filler(config);
        for (int slot = 0; slot < size; slot++) {
            inventory.setItem(slot, filler);
        }
        inventory.setItem(claimSlot, claimItem(player, service));
        inventory.setItem(closeSlot, GuiCloseItems.build(plugin));

        player.openInventory(inventory);
    }

    public int claimSlot() {
        return plugin.getFreeMoneyConfig().getInt("gui.claim-slot", 13);
    }

    public int closeSlot() {
        return plugin.getFreeMoneyConfig().getInt("gui.close-slot", 18);
    }

    private ItemStack claimItem(Player player, FreeMoneyService service) {
        FileConfiguration config = plugin.getFreeMoneyConfig();
        boolean claimed = service.hasClaimed(player.getUniqueId());
        Material material = Material.matchMaterial(config.getString("gui.claim-item.material", "AMETHYST_SHARD"));
        if (material == null) {
            material = Material.AMETHYST_SHARD;
        }
        String amount = formatShards(service.rewardShards());
        String name = config.getString("gui.claim-item.name", "&#B347FF&lFree Gems")
                .replace("{amount}", amount);
        List<String> lore = new ArrayList<>();
        lore.add("&8Free Rewards");
        lore.add("&7");
        lore.add("&#55AAFFInformation:");
        List<String> configured = config.getStringList("gui.claim-item.lore");
        if (configured.isEmpty()) {
            lore.add("&#FFFFFFClaim &#55FF55" + amount + " &#FFFFFFfor free");
            lore.add("&#FFFFFFOne time per player");
        } else {
            for (String line : configured) {
                if (line.startsWith("&8") || line.equals("&7")
                        || line.contains("Information:") || line.contains("Status:")) {
                    continue;
                }
                lore.add(line.replace("{amount}", amount));
            }
        }
        lore.add("&7");
        lore.add("&#55AAFFStatus:");
        lore.add(claimed
                ? "&#FFFF00▶ &#55FF55Claimed"
                : "&#FFFF00▶ &#E74C3CUnclaimed");
        if (!claimed) {
            lore.add("&7");
            lore.add(TextUtil.guiClickLine("to claim"));
        }

        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(TextUtil.parseGuiItemName(name));
            meta.lore(TextUtil.parseGuiLoreList(lore));
            if (!claimed) {
                meta.addEnchant(Enchantment.UNBREAKING, 1, true);
                meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
            }
            item.setItemMeta(meta);
        }
        return item;
    }

    private String formatShards(long amount) {
        if (plugin.getShardBalanceService() != null) {
            return plugin.getShardBalanceService().format(amount);
        }
        return String.valueOf(amount);
    }

    private ItemStack filler(FileConfiguration config) {
        Material material = Material.matchMaterial(config.getString("gui.filler", "GRAY_STAINED_GLASS_PANE"));
        if (material == null) {
            material = Material.GRAY_STAINED_GLASS_PANE;
        }
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(TextUtil.parseGuiItemName(" "));
            item.setItemMeta(meta);
        }
        return item;
    }
}
