package net.rarsmp.rarutils.punish;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.punish.*;
import net.rarsmp.rarutils.util.ChatUtils;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import net.rarsmp.rarutils.punish.BanScreen;
import org.bukkit.event.player.PlayerLoginEvent;
import org.bukkit.event.player.PlayerLoginEvent.Result;
import org.bukkit.inventory.InventoryHolder;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

public class PunishmentListener implements Listener {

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
            plugin.getPunishMessageService().playSound(player, "gui-click");
            handleListClick(player, listHolder, event.getSlot(), event.getClick());

        } else if (holder instanceof PunishDetailHolder detailHolder) {
            event.setCancelled(true);
            plugin.getPunishMessageService().playSound(player, "gui-click");
            handleDetailClick(player, detailHolder, event.getSlot(), event.getClick());

        } else if (holder instanceof BanHistoryHolder histHolder) {
            event.setCancelled(true);
            plugin.getPunishMessageService().playSound(player, "gui-click");
            handleBanHistoryClick(player, histHolder, event.getSlot());

        } else if (holder instanceof BanListHolder banListHolder) {
            event.setCancelled(true);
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
            case PunishListGUI.SLOT_REFRESH      -> PunishListGUI.open(player, plugin, state);
            case PunishListGUI.SLOT_SORT -> {
                state.filterType = PunishListGUI.nextFilter(state.filterType);
                state.page = 0;
                PunishListGUI.open(player, plugin, state);
            }
            case PunishListGUI.SLOT_PREV         -> { if (state.page > 0) { state.page--; PunishListGUI.open(player, plugin, state); } }
            case PunishListGUI.SLOT_NEXT         -> { state.page++; PunishListGUI.open(player, plugin, state); }
            case PunishListGUI.SLOT_ACTIVE_TOGGLE -> { state.activeOnly = !state.activeOnly; state.page = 0; PunishListGUI.open(player, plugin, state); }
            default -> {
                if (slot < 0 || slot > 44) return;
                List<Punishment> entries = mgr.query(state.filterType, state.activeOnly, state.search);
                int idx = state.page * PunishListGUI.ENTRIES_PER_PAGE + slot;
                if (idx >= entries.size()) return;
                Punishment p = entries.get(idx);
                if (click.isRightClick()) {
                    if (!player.hasPermission("rarutils.punish.revoke")) { noPerms(player); return; }
                    if (mgr.revoke(p.getId(), player.getName())) {
                        player.sendMessage(ChatUtils.colorize(prefix() + "&aRevoked §b" + p.getId() + " &8(§f" + p.getPlayerName() + "§8)"));
                        PunishListGUI.open(player, plugin, state);
                    }
                } else {
                    player.sendMessage(ChatUtils.colorize(prefix() + "&7" + p.getType().getDisplay() + " &8| &f" + p.getPlayerName() + " &8| &7Reason: &f" + p.getReason()));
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

    private void handleBanHistoryClick(Player player, BanHistoryHolder state, int slot) {
        if (slot == BanHistoryGUI.SLOT_CLOSE) {
            if (state.returnChatTargetUuid != null && state.returnChatTargetName != null) {
                player.closeInventory();
            } else {
                player.closeInventory();
            }
            return;
        }
        if (slot == BanHistoryGUI.SLOT_PREV) {
            if (state.page > 0) { state.page--; BanHistoryGUI.open(player, plugin, state); }
            return;
        }
        if (slot == BanHistoryGUI.SLOT_NEXT) {
            state.page++;
            BanHistoryGUI.open(player, plugin, state);
            return;
        }

        // Content slot?
        int contentIdx = findContentIndex(slot);
        if (contentIdx < 0) return;

        List<Punishment> entries = plugin.getPunishmentManager()
                .getForPlayer(state.playerUuid)
                .stream()
                .filter(p -> p.getType() == state.type)
                .collect(Collectors.toList());

        int entryIdx = state.page * BanHistoryGUI.ENTRIES_PER_PAGE + contentIdx;
        if (entryIdx >= entries.size()) return;

        Punishment p = entries.get(entryIdx);
        PunishDetailGUI.openFromHistory(player, p, state, plugin);
    }

    // ---- Ban List GUI ----

    private void handleBanListClick(Player player, BanListHolder state, int slot) {
        if (slot == BanHistoryGUI.SLOT_CLOSE) {
            player.closeInventory();
            return;
        }
        if (slot == BanHistoryGUI.SLOT_PREV) {
            if (state.page > 0) { state.page--; BanListGUI.open(player, plugin, state); }
            return;
        }
        if (slot == BanHistoryGUI.SLOT_NEXT) {
            state.page++;
            BanListGUI.open(player, plugin, state);
            return;
        }

        int contentIdx = findContentIndex(slot);
        if (contentIdx < 0) return;

        List<Punishment> entries = plugin.getPunishmentManager().query(PunishType.BAN, true, null);
        int entryIdx = state.page * BanListGUI.ENTRIES_PER_PAGE + contentIdx;
        if (entryIdx >= entries.size()) return;

        PunishDetailGUI.open(player, entries.get(entryIdx), new PunishListHolder(), plugin);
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
        for (int i = 0; i < BanHistoryGUI.CONTENT_SLOTS.length; i++) {
            if (BanHistoryGUI.CONTENT_SLOTS[i] == slot) return i;
        }
        return -1;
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
        if (!player.hasPermission("rarutils.punish.modify")) { noPerms(player); return; }
        if (mgr.extend(p.getId(), ms)) {
            player.sendMessage(ChatUtils.colorize(
                    prefix() + "&aExtended §b" + p.getId() + " §7by §f" + label + "§7."));
            PunishDetailGUI.open(player, p, holder.listState, plugin);
        }
    }

    private void noPerms(Player player) {
        player.sendMessage(plugin.getPunishMessageService().getComponent("no-permission"));
    }
}
