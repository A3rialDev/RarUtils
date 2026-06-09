package net.rarsmp.rarutils.coinflip;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.economy.EconomyService;
import net.rarsmp.rarutils.util.GuiUtil;
import net.rarsmp.rarutils.util.SoundUtil;
import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class CoinflipGuiService {

    private static final int PER_PAGE = 28;

    private final RarUtils plugin;
    private final Map<UUID, CoinflipSort> sortPreference = new ConcurrentHashMap<>();
    private final Map<UUID, Boolean> navigating = new ConcurrentHashMap<>();

    public CoinflipGuiService(RarUtils plugin) {
        this.plugin = plugin;
    }

    public void markNavigating(Player player) {
        navigating.put(player.getUniqueId(), true);
    }

    public boolean consumeNavigating(Player player) {
        return navigating.remove(player.getUniqueId()) != null;
    }

    public CoinflipSort sortFor(Player player) {
        return sortPreference.getOrDefault(player.getUniqueId(), CoinflipSort.NEWEST);
    }

    public void cycleSort(Player player) {
        sortPreference.put(player.getUniqueId(), sortFor(player).next());
    }

    public void setSort(Player player, CoinflipSort sort) {
        sortPreference.put(player.getUniqueId(), sort);
    }

    public void openList(Player player, int page) {
        CoinflipSort sort = sortFor(player);
        List<CoinflipEntry> entries = plugin.getCoinflipService().sorted(sort);
        int pages = Math.max(1, (entries.size() + PER_PAGE - 1) / PER_PAGE);
        int safePage = Math.max(0, Math.min(page, pages - 1));

        FileConfiguration config = plugin.getCoinflipConfig();
        String title = config.getString("gui.list.title", "&8Coinflips")
                .replace("{page}", String.valueOf(safePage + 1))
                .replace("{pages}", String.valueOf(pages));

        CoinflipHolder holder = new CoinflipHolder(CoinflipHolder.View.LIST, safePage, sort);
        Inventory inventory = Bukkit.createInventory(holder, 54, TextUtil.parse(title));
        holder.bind(inventory);

        GuiUtil.applyOutlineFillers(inventory, filler());

        List<Integer> slots = config.getIntegerList("settings.list-slots");
        int from = safePage * PER_PAGE;
        int to = Math.min(from + PER_PAGE, entries.size());
        int slotIndex = 0;
        for (int i = from; i < to && slotIndex < slots.size(); i++) {
            inventory.setItem(slots.get(slotIndex++), entryHead(entries.get(i)));
        }

        inventory.setItem(config.getInt("settings.refresh-slot", 4), namedItem(Material.BELL,
                "&#FFD700&lRefresh", List.of(
                        "&8Coinflip",
                        "&7",
                        "&#FFD700Information:",
                        "&fRefresh the coinflip list",
                        "&7",
                        "&#FFFF00▶ &#FFFF00&l&nCLICK&r &#FFFF00to refresh")));

        applySortColumn(inventory, sort, config);

        inventory.setItem(config.getInt("settings.prev-slot", 48), arrow("&#FFD700&lPrevious Page", true));
        inventory.setItem(config.getInt("settings.next-slot", 50), arrow("&#FFD700&lNext Page", false));

        player.openInventory(inventory);
    }

    private void applySortColumn(Inventory inventory, CoinflipSort active, FileConfiguration config) {
        List<Integer> slots = config.getIntegerList("settings.sort-slots");
        if (slots.isEmpty()) {
            slots = List.of(9, 18, 27, 36);
        }
        CoinflipSort[] order = CoinflipSort.verticalOrder();
        String accent = config.getString("sort-accent", "&#55AAFF");
        for (int i = 0; i < order.length && i < slots.size(); i++) {
            CoinflipSort sort = order[i];
            int slot = slots.get(i);
            if (slot < 0 || slot >= inventory.getSize()) {
                continue;
            }
            boolean selected = sort == active;
            String name = (selected ? accent + "&l" : "&#AAAAAA") + sort.triangle() + " " + sort.verticalLabel();
            List<String> lore = List.of(
                    "&8Sorting",
                    "&7",
                    accent + "Information:",
                    selected ? "&fCurrently sorting by this" : "&fClick to sort by this",
                    "&7",
                    "&#FFFF00▶ &#FFFF00&l&nCLICK&r &#FFFF00to select");
            inventory.setItem(slot, namedItem(Material.HOPPER, name, lore));
        }
    }

    public CoinflipSort sortForSlot(int slot) {
        List<Integer> slots = plugin.getCoinflipConfig().getIntegerList("settings.sort-slots");
        if (slots.isEmpty()) {
            slots = List.of(9, 18, 27, 36);
        }
        CoinflipSort[] order = CoinflipSort.verticalOrder();
        int index = slots.indexOf(slot);
        if (index < 0 || index >= order.length) {
            return null;
        }
        return order[index];
    }

    public void openConfirm(Player player, CoinflipEntry entry) {
        FileConfiguration config = plugin.getCoinflipConfig();
        CoinflipHolder holder = new CoinflipHolder(CoinflipHolder.View.CONFIRM, entry.creatorId(), entry.amount());
        Inventory inventory = Bukkit.createInventory(holder, 27, TextUtil.parse(config.getString("gui.confirm.title", "&8Confirm")));
        holder.bind(inventory);

        GuiUtil.applyOutlineFillers(inventory, filler());

        inventory.setItem(config.getInt("gui.confirm.head-slot", 13), entryHead(entry));
        inventory.setItem(config.getInt("gui.confirm.cancel-slot", 11), stainedPane(
                Material.RED_STAINED_GLASS_PANE, "&#FF5555&lCancel", List.of("&7Go back")));
        inventory.setItem(config.getInt("gui.confirm.confirm-slot", 15), stainedPane(
                Material.LIME_STAINED_GLASS_PANE, "&#55FF55&lAccept", List.of(
                        "&8Coinflip",
                        "&7",
                        "&#55FF55Information:",
                        "&fJoin this coinflip")));

        player.openInventory(inventory);
    }

    public void runAnimation(Player creator, Player challenger, double amount) {
        FileConfiguration config = plugin.getCoinflipConfig();
        int center = config.getInt("gui.animation.center-slot", 22);
        int rounds = config.getInt("settings.animation-rounds", 24);
        int interval = config.getInt("settings.animation-ticks", 3);

        Inventory creatorInv = buildAnimationInventory(creator, challenger, amount);
        Inventory challengerInv = buildAnimationInventory(creator, challenger, amount);
        creator.openInventory(creatorInv);
        challenger.openInventory(challengerInv);

        final boolean[] showCreator = {true};
        final int[] tick = {0};
        Bukkit.getScheduler().runTaskTimer(plugin, task -> {
            if (!creator.isOnline() || !challenger.isOnline()) {
                task.cancel();
                refundAnimationAbort(creator, challenger, amount);
                return;
            }
            if (tick[0] >= rounds) {
                task.cancel();
                boolean creatorWins = Math.random() < 0.5;
                Player winner = creatorWins ? creator : challenger;
                Player loser = creatorWins ? challenger : creator;
                ItemStack head = playerHead(winner);
                creatorInv.setItem(center, head);
                challengerInv.setItem(center, head);
                plugin.getCoinflipService().finishMatch(winner, loser, amount);
                SoundUtil.play(winner, config, "win");
                Bukkit.getScheduler().runTaskLater(plugin, () -> {
                    if (creator.isOnline()) {
                        creator.closeInventory();
                    }
                    if (challenger.isOnline()) {
                        challenger.closeInventory();
                    }
                }, 20L);
                return;
            }

            showCreator[0] = !showCreator[0];
            Player shown = showCreator[0] ? creator : challenger;
            ItemStack head = playerHead(shown);
            creatorInv.setItem(center, head);
            challengerInv.setItem(center, head);
            SoundUtil.play(creator, config, "tick");
            SoundUtil.play(challenger, config, "tick");
            tick[0]++;
        }, interval, interval);
    }

    private Inventory buildAnimationInventory(Player creator, Player challenger, double amount) {
        CoinflipHolder holder = new CoinflipHolder(CoinflipHolder.View.ANIMATION,
                creator.getUniqueId(), challenger.getUniqueId(), amount);
        Inventory inventory = Bukkit.createInventory(holder, 45,
                TextUtil.parse(plugin.getCoinflipConfig().getString("gui.animation.title", "&8Flipping")));
        holder.bind(inventory);
        GuiUtil.applyOutlineFillers(inventory, filler());
        return inventory;
    }

    private void refundAnimationAbort(Player creator, Player challenger, double amount) {
        EconomyService economy = plugin.getEconomyService();
        if (economy == null) {
            return;
        }
        if (creator.isOnline()) {
            economy.addBalance(creator, amount);
        }
        if (challenger.isOnline()) {
            economy.addBalance(challenger, amount);
        }
        plugin.getCoinflipService().clearAnimating(creator.getUniqueId(), challenger.getUniqueId());
    }

    public UUID creatorForListSlot(Player viewer, int page, int slot) {
        List<Integer> slots = plugin.getCoinflipConfig().getIntegerList("settings.list-slots");
        int index = slots.indexOf(slot);
        if (index < 0) {
            return null;
        }
        int absolute = page * PER_PAGE + index;
        List<CoinflipEntry> entries = plugin.getCoinflipService().sorted(sortFor(viewer));
        if (absolute < 0 || absolute >= entries.size()) {
            return null;
        }
        return entries.get(absolute).creatorId();
    }

    private ItemStack entryHead(CoinflipEntry entry) {
        EconomyService economy = plugin.getEconomyService();
        String amount = economy != null ? economy.format(entry.amount()) : String.valueOf(entry.amount());
        List<String> lore = List.of(
                "&8Coinflip",
                "&7",
                "&#FFD700Information:",
                "&#FFFFFFCreator: &#FFD700" + entry.creatorName(),
                "&#FFFFFFWager: &#55FF55" + amount,
                "&7",
                "&#AAAAAAFifty-fifty chance to win",
                "&#AAAAAAHouse fee applies on win",
                "&7",
                "&#FFFF00▶ &#FFFF00&l&nCLICK&r &#FFFF00to join");
        return playerHead(entry.creatorName(), entry.creatorId(), lore);
    }

    private ItemStack playerHead(Player player) {
        return playerHead(player.getName(), player.getUniqueId(), List.of(
                "&8Coinflip",
                "&7",
                "&#FFD700Information:",
                "&#FFFFFF" + player.getName()));
    }

    private ItemStack playerHead(String name, UUID uuid, List<String> lore) {
        ItemStack head = new ItemStack(Material.PLAYER_HEAD);
        SkullMeta meta = (SkullMeta) head.getItemMeta();
        if (meta != null) {
            meta.setOwningPlayer(Bukkit.getOfflinePlayer(uuid));
            meta.displayName(TextUtil.parseGuiItemName("&#FFD700&l" + name));
            meta.lore(TextUtil.parseGuiLoreList(lore));
            head.setItemMeta(meta);
        }
        return head;
    }

    private ItemStack arrow(String name, boolean back) {
        return namedItem(Material.ARROW, name, List.of(
                "&8Navigation",
                "&7",
                "&#FFD700Information:",
                back ? "&fPrevious page" : "&fNext page"));
    }

    private ItemStack stainedPane(Material material, String name, List<String> lore) {
        return namedItem(material, name, lore);
    }

    private ItemStack namedItem(Material material, String name, List<String> lore) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(TextUtil.parseGuiItemName(name));
            if (!lore.isEmpty()) {
                meta.lore(TextUtil.parseGuiLoreList(lore));
            }
            item.setItemMeta(meta);
        }
        return item;
    }

    private ItemStack filler() {
        return namedItem(Material.BLACK_STAINED_GLASS_PANE, " ", List.of());
    }
}
