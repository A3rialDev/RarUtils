package net.rarsmp.rarutils.coinflip;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.economy.EconomyService;
import net.kyori.adventure.title.Title;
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

import java.time.Duration;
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
        Inventory inventory = Bukkit.createInventory(holder, 54, TextUtil.parseGuiTitle(title));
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

        inventory.setItem(config.getInt("settings.sort-slot", 49), sortItem(sort, config));

        inventory.setItem(config.getInt("settings.prev-slot", 48), arrow("&#FFD700&lPrevious Page", true));
        inventory.setItem(config.getInt("settings.next-slot", 50), arrow("&#FFD700&lNext Page", false));

        player.openInventory(inventory);
    }

    private ItemStack sortItem(CoinflipSort active, FileConfiguration config) {
        String accent = config.getString("sort-accent", "&#55AAFF");
        List<String> lore = new ArrayList<>();
        lore.add("&8Coinflip");
        lore.add("&7");
        lore.add(accent + "Settings:");
        for (CoinflipSort option : CoinflipSort.guiOptions()) {
            lore.add(TextUtil.guiSortOptionLine(accent, option == active, option.shortLabel()));
        }
        lore.add("&7");
        lore.add(TextUtil.guiClickLine("to cycle"));
        return namedItem(Material.HOPPER, accent + "&lSort Coinflips", lore);
    }

    public void openConfirm(Player player, CoinflipEntry entry) {
        FileConfiguration config = plugin.getCoinflipConfig();
        CoinflipHolder holder = new CoinflipHolder(CoinflipHolder.View.CONFIRM, entry.creatorId(), entry.amount());
        Inventory inventory = Bukkit.createInventory(holder, 27, TextUtil.parseGuiTitle(config.getString("gui.confirm.title", "Confirm")));
        holder.bind(inventory);

        GuiUtil.applyOutlineFillers(inventory, filler());

        inventory.setItem(config.getInt("gui.confirm.head-slot", 13), entryDisplayHead(entry));
        inventory.setItem(config.getInt("gui.confirm.cancel-slot", 11), stainedPane(
                Material.RED_STAINED_GLASS_PANE, "&#FF0000&lCancel", List.of(
                        "&8Coinflip",
                        "&7",
                        "&#FF0000Information:",
                        "&fCancel and return to the list",
                        "&7",
                        TextUtil.guiClickLine("to cancel"))));
        inventory.setItem(config.getInt("gui.confirm.confirm-slot", 15), stainedPane(
                Material.LIME_STAINED_GLASS_PANE, TextUtil.GUI_CONFIRM_COLOR + "&lAccept", List.of(
                        "&8Coinflip",
                        "&7",
                        TextUtil.guiConfirmInformationHeader(),
                        "&fJoin this coinflip",
                        "&7",
                        TextUtil.guiConfirmClickLine("to confirm"))));

        for (int slot = 0; slot < inventory.getSize(); slot++) {
            if (inventory.getItem(slot) == null) {
                inventory.setItem(slot, filler());
            }
        }

        player.openInventory(inventory);
    }

    public void runAnimation(Player creator, Player challenger, double amount) {
        FileConfiguration config = plugin.getCoinflipConfig();
        int center = config.getInt("gui.animation.center-slot", 22);
        int rounds = config.getInt("settings.animation-rounds", 36);
        int startInterval = config.getInt("settings.animation-ticks", 4);
        int minInterval = config.getInt("settings.animation-min-ticks", 1);

        Inventory creatorInv = buildAnimationInventory(creator, challenger, amount);
        Inventory challengerInv = buildAnimationInventory(creator, challenger, amount);
        creator.openInventory(creatorInv);
        challenger.openInventory(challengerInv);

        final boolean[] showCreator = {true};
        final int[] tick = {0};
        final int[] pulseSlot = {center - 1};
        final Material[] pulseMaterials = {
                Material.YELLOW_STAINED_GLASS_PANE,
                Material.ORANGE_STAINED_GLASS_PANE,
                Material.GOLD_BLOCK,
                Material.LIME_STAINED_GLASS_PANE
        };
        runAnimationTick(creator, challenger, amount, config, center, rounds, startInterval, minInterval,
                creatorInv, challengerInv, showCreator, tick, pulseSlot, pulseMaterials, null);
    }

    private void runAnimationTick(
            Player creator,
            Player challenger,
            double amount,
            FileConfiguration config,
            int center,
            int rounds,
            int startInterval,
            int minInterval,
            Inventory creatorInv,
            Inventory challengerInv,
            boolean[] showCreator,
            int[] tick,
            int[] pulseSlot,
            Material[] pulseMaterials,
            Integer taskIdHolder
    ) {
        if (!creator.isOnline() || !challenger.isOnline()) {
            if (taskIdHolder != null) {
                Bukkit.getScheduler().cancelTask(taskIdHolder);
            }
            refundAnimationAbort(creator, challenger, amount);
            return;
        }
        if (tick[0] >= rounds) {
            if (taskIdHolder != null) {
                Bukkit.getScheduler().cancelTask(taskIdHolder);
            }
            boolean creatorWins = Math.random() < 0.5;
            Player winner = creatorWins ? creator : challenger;
            Player loser = creatorWins ? challenger : creator;
            ItemStack head = playerHead(winner);
            creatorInv.setItem(center, head);
            challengerInv.setItem(center, head);
            for (int offset = -2; offset <= 2; offset++) {
                if (offset == 0) {
                    continue;
                }
                Material pane = offset % 2 == 0 ? Material.LIME_STAINED_GLASS_PANE : Material.YELLOW_STAINED_GLASS_PANE;
                creatorInv.setItem(center + offset, namedItem(pane, " ", List.of()));
                challengerInv.setItem(center + offset, namedItem(pane, " ", List.of()));
            }
            plugin.getCoinflipService().finishMatch(winner, loser, amount);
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

        Material pulse = pulseMaterials[tick[0] % pulseMaterials.length];
        for (int offset = -2; offset <= 2; offset++) {
            if (offset == 0) {
                continue;
            }
            creatorInv.setItem(center + offset, namedItem(pulse, " ", List.of()));
            challengerInv.setItem(center + offset, namedItem(pulse, " ", List.of()));
        }

        float pitch = 0.9f + (tick[0] * 0.04f);
        creator.playSound(creator.getLocation(), org.bukkit.Sound.BLOCK_NOTE_BLOCK_PLING, 0.9f, pitch);
        challenger.playSound(challenger.getLocation(), org.bukkit.Sound.BLOCK_NOTE_BLOCK_PLING, 0.9f, pitch);
        if (tick[0] % 4 == 0) {
            Title.Times times = Title.Times.times(Duration.ZERO, Duration.ofMillis(350), Duration.ofMillis(150));
            String flash = tick[0] % 8 < 4 ? "&#FFD700&lFLIPPING..." : "&#FFFFFF&l" + shown.getName();
            creator.showTitle(Title.title(TextUtil.parse(flash), TextUtil.parse("&#AAAAAA&l???"), times));
            challenger.showTitle(Title.title(TextUtil.parse(flash), TextUtil.parse("&#AAAAAA&l???"), times));
        }
        tick[0]++;

        int nextInterval = Math.max(minInterval, startInterval - (tick[0] / 5));
        Bukkit.getScheduler().runTaskLater(plugin, () -> runAnimationTick(
                creator, challenger, amount, config, center, rounds, startInterval, minInterval,
                creatorInv, challengerInv, showCreator, tick, pulseSlot, pulseMaterials, taskIdHolder),
                nextInterval);
    }

    private Inventory buildAnimationInventory(Player creator, Player challenger, double amount) {
        CoinflipHolder holder = new CoinflipHolder(CoinflipHolder.View.ANIMATION,
                creator.getUniqueId(), challenger.getUniqueId(), amount);
        Inventory inventory = Bukkit.createInventory(holder, 45,
                TextUtil.parseGuiTitle(plugin.getCoinflipConfig().getString("gui.animation.title", "Flipping")));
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
        return playerHead(entry.creatorName(), entry.creatorId(), entryLore(entry, true));
    }

    private ItemStack entryDisplayHead(CoinflipEntry entry) {
        return playerHead(entry.creatorName(), entry.creatorId(), entryLore(entry, false));
    }

    private List<String> entryLore(CoinflipEntry entry, boolean clickable) {
        EconomyService economy = plugin.getEconomyService();
        String amount = economy != null ? economy.format(entry.amount()) : String.valueOf(entry.amount());
        double feePercent = plugin.getCoinflipConfig().getDouble("settings.fee-percent", 10.0);
        String accent = plugin.getCoinflipConfig().getString("sort-accent", "&#55AAFF");
        List<String> lore = new ArrayList<>();
        lore.add("&8Coinflip");
        lore.add("&7");
        lore.add("&#FFD700Information:");
        lore.add("&#FFFFFFCreator: &#FFD700" + entry.creatorName());
        lore.add("&#FFFFFFWager: &#55FF55" + amount);
        lore.add("&7");
        lore.add(accent + "Settings:");
        lore.add("&#FFFFFFChance: " + accent + "Fifty-fifty");
        lore.add("&#FFFFFFHouse fee: " + accent + trimFeePercent(feePercent) + "%");
        if (clickable) {
            lore.add("&7");
            lore.add(TextUtil.guiClickLine("to join"));
        }
        return lore;
    }

    private static String trimFeePercent(double feePercent) {
        if (Math.rint(feePercent) == feePercent) {
            return String.valueOf((long) feePercent);
        }
        return String.valueOf(feePercent);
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
                back ? "&fGo to the previous page" : "&fGo to the next page",
                "&7",
                "&#FFFF00▶ &#FFFF00&l&nCLICK&r &#FFFF00to navigate"));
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
