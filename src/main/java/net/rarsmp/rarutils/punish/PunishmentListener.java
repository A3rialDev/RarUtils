package net.rarsmp.rarutils.punish;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.punish.*;
import net.rarsmp.rarutils.util.ChatUtils;
import net.rarsmp.rarutils.util.GuiUtil;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import net.rarsmp.rarutils.punish.BanScreen;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerLoginEvent;
import org.bukkit.event.player.PlayerLoginEvent.Result;
import org.bukkit.inventory.InventoryHolder;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

public class PunishmentListener implements Listener {

    private static final String INVENTORY_WIPE_NOTE_TAG = "[inventory-wipe-applied]";

    private final RarUtils plugin;
    private final Map<UUID, String> pendingInput = new HashMap<>();

    public PunishmentListener(RarUtils plugin) {
        this.plugin = plugin;
    }

    private String prefix() {
        return plugin.getPunishMessageService().get("prefix");
    }

    // ---- IP recording ----

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onLogin(PlayerLoginEvent event) {
        Player player = event.getPlayer();
        String ip = event.getAddress().getHostAddress();
        plugin.getAsyncExecutor().runAsync(() ->
                plugin.getAltService().recordLogin(player.getUniqueId(), player.getName(), ip));

        if (plugin.getPunishmentManager() == null || plugin.isPunishBypass(player)) {
            return;
        }
        Punishment ban = plugin.getPunishmentManager().getActiveBan(player.getUniqueId());
        if (ban != null) {
            event.disallow(Result.KICK_BANNED, BanScreen.build(ban, plugin));
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        if (plugin.getPunishmentManager() == null || plugin.isPunishBypass(player)) {
            return;
        }

        Punishment pendingWipe = findPendingInventoryWipeBan(player.getUniqueId());
        if (pendingWipe == null) {
            return;
        }

        // Run one tick later so inventory state is fully initialized on join.
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (!player.isOnline()) {
                return;
            }
            wipePlayerInventory(player);
            pendingWipe.addNote(INVENTORY_WIPE_NOTE_TAG + " on " + Punishment.formatShortDate(System.currentTimeMillis()));
            plugin.getPunishmentManager().saveAsync();
            player.sendMessage(plugin.getPunishMessageService().getComponent(
                    "post-ban-inventory-wipe",
                    "id", pendingWipe.getId(),
                    "reason", pendingWipe.getReason()));
        });
    }

    // ---- Chat: staff search / note input ----

    @EventHandler(priority = EventPriority.LOWEST)
    public void onChat(AsyncPlayerChatEvent event) {
        Player player  = event.getPlayer();
        String pending = pendingInput.remove(player.getUniqueId());
        if (pending == null) return;

        event.setCancelled(true);
        String msg = event.getMessage().trim();

        if (pending.equals("search")) {
            handleSearchInput(player, msg);
        } else if (pending.startsWith("note:")) {
            handleNoteInput(player, pending.substring(5), msg);
        }
    }

    public void setPendingSearch(UUID uuid)                    { pendingInput.put(uuid, "search");           }
    public void setPendingNote(UUID uuid, String punishmentId) { pendingInput.put(uuid, "note:" + punishmentId); }

    // ---- Inventory clicks ----

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return;
        if (event.getClickedInventory() == null) return;

        InventoryHolder holder = event.getView().getTopInventory().getHolder();

        if (holder instanceof PunishListHolder listHolder) {
            event.setCancelled(true);
            if (!GuiUtil.hasTopInventoryItem(event)) {
                return;
            }
            plugin.getPunishMessageService().playSound(player, "gui-click");
            handleListClick(player, listHolder, event.getSlot(), event.getClick());

        } else if (holder instanceof PunishDetailHolder detailHolder) {
            event.setCancelled(true);
            if (!GuiUtil.hasTopInventoryItem(event)) {
                return;
            }
            plugin.getPunishMessageService().playSound(player, "gui-click");
            handleDetailClick(player, detailHolder, event.getSlot(), event.getClick());

        } else if (holder instanceof BanHistoryHolder histHolder) {
            event.setCancelled(true);
            if (!GuiUtil.hasTopInventoryItem(event)) {
                return;
            }
            if (handleBanHistoryClick(player, histHolder, event.getSlot())) {
                plugin.getPunishMessageService().playSound(player, "gui-click");
            }

        } else if (holder instanceof BanListHolder banListHolder) {
            event.setCancelled(true);
            if (!GuiUtil.hasTopInventoryItem(event)) {
                return;
            }
            plugin.getPunishMessageService().playSound(player, "gui-click");
            handleBanListClick(player, banListHolder, event.getSlot());

        } else if (holder instanceof WaveConfirmHolder waveHolder) {
            event.setCancelled(true);
            handleWaveConfirmClick(player, waveHolder, event.getSlot());
        }
    }

    // ---- List GUI ----

    private void handleListClick(Player player, PunishListHolder state, int slot, ClickType click) {
        PunishmentManager mgr = plugin.getPunishmentManager();

        switch (slot) {
            case PunishListGUI.SLOT_SEARCH -> {
                if (click.isRightClick() && state.search != null) {
                    state.search = null;
                    PunishListGUI.open(player, plugin, state);
                } else {
                    player.closeInventory();
                    player.sendMessage(ChatUtils.colorize(
                            prefix() + "&7Type a player name to search, or type &ccancel&7:"));
                    setPendingSearch(player.getUniqueId());
                }
            }
            case PunishListGUI.SLOT_REFRESH -> PunishListGUI.open(player, plugin, state);
            case PunishListGUI.SLOT_SORT -> {
                state.filterType = PunishListGUI.nextFilter(state.filterType);
                state.page = 0;
                PunishListGUI.open(player, plugin, state);
            }
            case PunishListGUI.SLOT_PREV -> {
                if (state.page > 0) {
                    state.page--;
                    PunishListGUI.open(player, plugin, state);
                }
            }
            case PunishListGUI.SLOT_NEXT -> {
                state.page++;
                PunishListGUI.open(player, plugin, state);
            }
            case PunishListGUI.SLOT_ACTIVE_TOGGLE -> {
                state.activeOnly = !state.activeOnly;
                state.page = 0;
                PunishListGUI.open(player, plugin, state);
            }
            default -> {
                int contentIdx = PunishGuiUtil.contentIndex(slot);
                if (contentIdx < 0) {
                    return;
                }
                List<Punishment> entries = mgr.query(state.filterType, state.activeOnly, state.search);
                int idx = state.page * PunishListGUI.ENTRIES_PER_PAGE + contentIdx;
                if (idx >= entries.size()) {
                    return;
                }
                Punishment p = entries.get(idx);
                if (click.isRightClick()) {
                    if (!player.hasPermission("rarutils.punish.revoke")) {
                        noPerms(player);
                        return;
                    }
                    if (mgr.revoke(p.getId(), player.getName())) {
                        PunishListGUI.open(player, plugin, state);
                    }
                } else {
                    PunishDetailGUI.open(player, p, state, plugin);
                }
            }
        }
    }

    // ---- Detail GUI ----

    private void handleDetailClick(Player player, PunishDetailHolder holder, int slot, ClickType click) {
        Punishment p = holder.punishment;
        PunishmentManager mgr = plugin.getPunishmentManager();
        if (holder.historyState != null) {
            if (slot == PunishDetailGUI.SLOT_HISTORY_BACK) {
                BanHistoryGUI.open(player, plugin, holder.historyState);
            }
            return;
        }

        switch (slot) {
            case PunishDetailGUI.SLOT_BACK   -> {
                if (holder.historyState != null) {
                    BanHistoryGUI.open(player, plugin, holder.historyState);
                } else {
                    PunishListGUI.open(player, plugin, holder.listState != null ? holder.listState : new PunishListHolder());
                }
            }
            case PunishDetailGUI.SLOT_EXT_1H -> extend(player, mgr, p, holder,  3_600_000L,     "1 hour");
            case PunishDetailGUI.SLOT_EXT_1D -> extend(player, mgr, p, holder,  86_400_000L,    "1 day");
            case PunishDetailGUI.SLOT_EXT_7D -> extend(player, mgr, p, holder,  604_800_000L,   "7 days");
            case PunishDetailGUI.SLOT_EXT_30D -> extend(player, mgr, p, holder, 2_592_000_000L, "30 days");
            case PunishDetailGUI.SLOT_PERM -> {
                if (!player.hasPermission("rarutils.punish.modify")) { noPerms(player); return; }
                if (!p.isPermanent()) {
                    mgr.makePermanent(p.getId());
                    player.sendMessage(ChatUtils.colorize(prefix() + "&c" + p.getId() + " §7is now permanent."));
                    if (holder.historyState != null) {
                        PunishDetailGUI.openFromHistory(player, p, holder.historyState, plugin);
                    } else {
                        PunishDetailGUI.open(player, p, holder.listState, plugin);
                    }
                }
            }
            case PunishDetailGUI.SLOT_REVOKE -> {
                if (!player.hasPermission("rarutils.punish.revoke")) { noPerms(player); return; }
                if (!click.isRightClick()) {
                    player.sendMessage(ChatUtils.colorize(prefix() + "&eRight-click to confirm revoking §b" + p.getId() + "§e."));
                    return;
                }
                if (mgr.revoke(p.getId(), player.getName())) {
                    player.sendMessage(ChatUtils.colorize(prefix() + "&aRevoked §b" + p.getId() + " &8(§f" + p.getPlayerName() + "§8)"));
                    if (holder.historyState != null) {
                        BanHistoryGUI.open(player, plugin, holder.historyState);
                    } else {
                        PunishListGUI.open(player, plugin, holder.listState != null ? holder.listState : new PunishListHolder());
                    }
                }
            }
            case PunishDetailGUI.SLOT_NOTES -> {
                if (!player.hasPermission("rarutils.punish.note")) { noPerms(player); return; }
                player.closeInventory();
                player.sendMessage(ChatUtils.colorize(prefix() + "&7Type a note for §b" + p.getId() + " &7(or &ccancel&7):"));
                setPendingNote(player.getUniqueId(), p.getId());
            }
        }
    }

    // ---- Ban History GUI ----

    private boolean handleBanHistoryClick(Player player, BanHistoryHolder state, int slot) {
        if (slot == BanHistoryGUI.SLOT_PREV) {
            if (state.page > 0) {
                state.page--;
                markMonitorNavigating(player);
                BanHistoryGUI.open(player, plugin, state);
            }
            return true;
        }
        if (slot == BanHistoryGUI.SLOT_REFRESH) {
            markMonitorNavigating(player);
            BanHistoryGUI.open(player, plugin, state);
            return true;
        }
        if (slot == BanHistoryGUI.SLOT_SORT) {
            state.sort = state.sort.next();
            state.page = 0;
            markMonitorNavigating(player);
            BanHistoryGUI.open(player, plugin, state);
            return true;
        }
        if (slot == BanHistoryGUI.SLOT_SEARCH) {
            player.closeInventory();
            plugin.getSignSearchService().openPunishHistorySearch(player, state);
            return true;
        }
        if (slot == BanHistoryGUI.SLOT_NEXT) {
            int total = historyEntryCount(state);
            int totalPages = Math.max(1, (int) Math.ceil((double) total / BanHistoryGUI.ENTRIES_PER_PAGE));
            if (state.page + 1 < totalPages) {
                state.page++;
                markMonitorNavigating(player);
                BanHistoryGUI.open(player, plugin, state);
            }
            return true;
        }

        int contentIdx = PunishGuiUtil.contentIndex(slot);
        if (contentIdx < 0) {
            return false;
        }

        List<Punishment> entries = historyEntries(state);
        int entryIdx = state.page * BanHistoryGUI.ENTRIES_PER_PAGE + contentIdx;
        if (entryIdx >= entries.size()) {
            return false;
        }

        markMonitorNavigating(player);
        PunishDetailGUI.openFromHistory(player, entries.get(entryIdx), state, plugin);
        return true;
    }

    private List<Punishment> historyEntries(BanHistoryHolder state) {
        return plugin.getPunishmentManager()
                .getForPlayer(state.playerUuid)
                .stream()
                .filter(p -> p.getType() == state.type)
                .filter(p -> matchesHistorySearch(p, state.search))
                .sorted(historyComparator(state.sort))
                .collect(Collectors.toList());
    }

    private int historyEntryCount(BanHistoryHolder state) {
        return historyEntries(state).size();
    }

    private static boolean matchesHistorySearch(Punishment p, String search) {
        if (search == null || search.isBlank()) {
            return true;
        }
        String query = search.trim().toLowerCase();
        return p.getId().toLowerCase().contains(query)
                || p.getReason().toLowerCase().contains(query)
                || p.getStaffName().toLowerCase().contains(query);
    }

    private static java.util.Comparator<Punishment> historyComparator(PunishHistorySort sort) {
        return switch (sort) {
            case OLDEST -> java.util.Comparator.comparingLong(Punishment::getIssuedAt);
            case ACTIVE_FIRST -> java.util.Comparator
                    .comparing((Punishment p) -> !(p.isActive() && !p.isExpired()))
                    .thenComparing(java.util.Comparator.comparingLong(Punishment::getIssuedAt).reversed());
            case NEWEST -> java.util.Comparator.comparingLong(Punishment::getIssuedAt).reversed();
        };
    }

    private void markMonitorNavigating(Player player) {
        if (plugin.getMonitorReturnService() != null) {
            plugin.getMonitorReturnService().markNavigating(player);
        }
    }

    // ---- Ban List GUI ----

    private void handleBanListClick(Player player, BanListHolder state, int slot) {
        if (slot == BanHistoryGUI.SLOT_PREV) {
            if (state.page > 0) {
                state.page--;
                BanListGUI.open(player, plugin, state);
            }
            return;
        }
        if (slot == BanHistoryGUI.SLOT_REFRESH) {
            BanListGUI.open(player, plugin, state);
            return;
        }
        if (slot == BanHistoryGUI.SLOT_SORT) {
            state.sort = state.sort.next();
            state.page = 0;
            BanListGUI.open(player, plugin, state);
            return;
        }
        if (slot == BanHistoryGUI.SLOT_SEARCH) {
            player.closeInventory();
            plugin.getSignSearchService().openBanListSearch(player, state);
            return;
        }
        if (slot == BanHistoryGUI.SLOT_NEXT) {
            int totalPages = Math.max(1, (int) Math.ceil(
                    (double) banListEntryCount(state) / BanListGUI.ENTRIES_PER_PAGE));
            if (state.page + 1 < totalPages) {
                state.page++;
                BanListGUI.open(player, plugin, state);
            }
            return;
        }

        int contentIdx = PunishGuiUtil.contentIndex(slot);
        if (contentIdx < 0) {
            return;
        }

        List<Punishment> entries = banListEntries(state);
        int entryIdx = state.page * BanListGUI.ENTRIES_PER_PAGE + contentIdx;
        if (entryIdx >= entries.size()) {
            return;
        }

        PunishDetailGUI.open(player, entries.get(entryIdx), new PunishListHolder(), plugin);
    }

    private List<Punishment> banListEntries(BanListHolder state) {
        return plugin.getPunishmentManager().query(PunishType.BAN, true, null)
                .stream()
                .filter(p -> matchesBanListSearch(p, state.search))
                .sorted(historyComparator(state.sort))
                .collect(Collectors.toList());
    }

    private int banListEntryCount(BanListHolder state) {
        return banListEntries(state).size();
    }

    private static boolean matchesBanListSearch(Punishment p, String search) {
        if (search == null || search.isBlank()) {
            return true;
        }
        String query = search.trim().toLowerCase();
        return p.getPlayerName().toLowerCase().contains(query)
                || p.getId().toLowerCase().contains(query)
                || p.getReason().toLowerCase().contains(query);
    }

    // ---- Wave Confirm GUI ----

    private void handleWaveConfirmClick(Player player, WaveConfirmHolder holder, int slot) {
        if (slot == WaveConfirmGUI.SLOT_CANCEL) {
            plugin.getPunishMessageService().playSound(player, "gui-click");
            player.closeInventory();
            player.sendMessage(plugin.getPunishMessageService().getComponent("wave.cancelled"));
            return;
        }
        if (slot == WaveConfirmGUI.SLOT_CONFIRM) {
            plugin.getPunishMessageService().playSound(player, "wave");
            player.closeInventory();
            executeWave(player, holder.waveType);
        }
    }

    private void executeWave(Player player, WaveConfirmHolder.WaveType type) {
        PunishmentManager mgr = plugin.getPunishmentManager();
        PunishType punishType = type == WaveConfirmHolder.WaveType.UNBAN
                ? PunishType.BAN
                : PunishType.MUTE;

        List<Punishment> active = mgr.query(punishType, true, null);
        int count = 0;
        for (Punishment p : active) {
            if (mgr.revoke(p.getId(), player.getName())) count++;
        }

        String msgKey = type == WaveConfirmHolder.WaveType.UNBAN
                ? "wave.unban-success"
                : "wave.unmute-success";
        plugin.getPunishMessageService().broadcast(msgKey, "count", String.valueOf(count));
        plugin.getPunishMessageService().playSoundToStaff("wave");
    }

    // ---- Private helpers ----

    private static int findContentIndex(int slot) {
        return PunishGuiUtil.contentIndex(slot);
    }

    private void handleSearchInput(Player player, String msg) {
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            PunishListHolder state = new PunishListHolder();
            if (!msg.equalsIgnoreCase("cancel")) {
                state.search = msg;
                player.sendMessage(ChatUtils.colorize(prefix() + "&7Searching for: §f" + msg));
            }
            PunishListGUI.open(player, plugin, state);
        });
    }

    private void handleNoteInput(Player player, String punishmentId, String msg) {
        if (msg.equalsIgnoreCase("cancel")) {
            plugin.getServer().getScheduler().runTask(plugin, () -> {
                Punishment p = plugin.getPunishmentManager().getById(punishmentId);
                if (p != null) PunishDetailGUI.open(player, p, new PunishListHolder(), plugin);
            });
            return;
        }
        String note = player.getName() + ": " + msg;
        plugin.getPunishmentManager().addNote(punishmentId, note);
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            Punishment p = plugin.getPunishmentManager().getById(punishmentId);
            if (p != null) {
                player.sendMessage(ChatUtils.colorize(prefix() + "&aNoted: §f" + msg));
                PunishDetailGUI.open(player, p, new PunishListHolder(), plugin);
            }
        });
    }

    private void extend(Player player, PunishmentManager mgr, Punishment p,
                        PunishDetailHolder holder, long ms, String label) {
        if (!player.hasPermission("rarutils.punish.modify")) {
            noPerms(player);
            return;
        }
        if (!mgr.extend(p.getId(), ms)) {
            return;
        }
        Punishment updated = mgr.getById(p.getId());
        if (updated == null) {
            return;
        }
        if (holder.historyState != null) {
            PunishDetailGUI.openFromHistory(player, updated, holder.historyState, plugin);
        } else {
            PunishDetailGUI.open(player, updated,
                    holder.listState != null ? holder.listState : new PunishListHolder(), plugin);
        }
    }

    private void reopenDetail(Player player, PunishDetailHolder holder, Punishment p) {
        if (holder.historyState != null) {
            PunishDetailGUI.openFromHistory(player, p, holder.historyState, plugin);
        } else {
            PunishDetailGUI.open(player, p,
                    holder.listState != null ? holder.listState : new PunishListHolder(), plugin);
        }
    }

    private void noPerms(Player player) {
        plugin.getPunishMessageService().playSound(player, "fail");
        player.sendMessage(plugin.getPunishMessageService().getComponent("no-permission"));
    }

    private Punishment findPendingInventoryWipeBan(UUID playerUuid) {
        List<Punishment> history = plugin.getPunishmentManager().getForPlayer(playerUuid);
        for (Punishment punishment : history) {
            if (!isInventoryWipeReason(punishment)) {
                continue;
            }
            if (punishment.isActive() && !punishment.isExpired()) {
                continue;
            }
            if (hasWipeNote(punishment)) {
                continue;
            }
            return punishment;
        }
        return null;
    }

    private static boolean hasWipeNote(Punishment punishment) {
        return punishment.getNotes().stream()
                .map(String::toLowerCase)
                .anyMatch(note -> note.contains(INVENTORY_WIPE_NOTE_TAG));
    }

    private static boolean isInventoryWipeReason(Punishment punishment) {
        if (punishment.getType() != PunishType.BAN && punishment.getType() != PunishType.BLACKLIST) {
            return false;
        }
        String reason = punishment.getReason() == null ? "" : punishment.getReason().toLowerCase();
        return reason.contains("dupe")
                || reason.contains("duping")
                || reason.contains("duplicat")
                || reason.contains("irl trade")
                || reason.contains("irl-trade")
                || reason.contains("real money trade")
                || reason.contains("rmt")
                || reason.contains("inventory abuse")
                || reason.contains("economy abuse");
    }

    private static void wipePlayerInventory(Player player) {
        if (player.getInventory() != null) {
            player.getInventory().clear();
            player.getInventory().setArmorContents(null);
            player.getInventory().setExtraContents(null);
            player.getInventory().setItemInOffHand(null);
        }
        if (player.getEnderChest() != null) {
            player.getEnderChest().clear();
        }
        player.updateInventory();
    }
}
