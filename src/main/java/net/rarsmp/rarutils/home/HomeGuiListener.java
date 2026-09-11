package net.rarsmp.rarutils.home;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.home.HomeNameUtil;
import net.rarsmp.rarutils.util.GuiUtil;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.SoundUtil;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.UUID;

public final class HomeGuiListener implements Listener {

    private final RarUtils plugin;

    public HomeGuiListener(RarUtils plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        plugin.getHomeService().loadPlayer(event.getPlayer().getUniqueId());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        plugin.getHomeTeleportService().cancelTeleport(player, false);
        plugin.getHomeService().evict(player.getUniqueId());
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (!(event.getInventory().getHolder() instanceof HomeHolder holder)) {
            return;
        }
        if (event.getClickedInventory() == null || event.getClickedInventory() != event.getView().getTopInventory()) {
            return;
        }
        event.setCancelled(true);
        if (!GuiUtil.hasTopInventoryItem(event)) {
            return;
        }

        if (holder.getType() == HomeHolder.GuiType.MAIN) {
            handleMainClick(player, holder, event.getRawSlot(), event.getClick());
            return;
        }
        handleConfirmationClick(player, holder, event.getRawSlot());
    }

    private void handleMainClick(Player player, HomeHolder holder, int slot, ClickType click) {
        if (slot == plugin.getHomeGuiService().informationSlot()) {
            return;
        }
        int index = plugin.getHomeGuiService().slotIndex(slot);
        if (index < 0) {
            return;
        }

        UUID ownerUuid = holder.resolveOwnerUuid(player);
        boolean adminView = holder.isAdminView();
        var homeService = plugin.getHomeService();

        if (index >= homeService.getPlayerLimit(ownerUuid)) {
            MessageUtil.sendFeature(player, plugin.getHomesConfig(), "no-permission-slot");
            SoundUtil.play(player, plugin.getHomesConfig(), "fail");
            return;
        }

        var homeNames = homeService.getHomeNames(ownerUuid);
        boolean set = index < homeNames.size();

        if (adminView) {
            if (!set) {
                return;
            }
            String homeName = homeNames.get(index);
            if (click.isShiftClick()) {
                plugin.getHomeGuiService().openConfirmation(
                        player,
                        HomeHolder.GuiType.CONFIRM_DELETE,
                        homeName,
                        holder.getTargetUuid(),
                        holder.getTargetName());
            } else {
                player.closeInventory();
                plugin.getHomeTeleportService().beginTeleport(player, ownerUuid, homeName, false);
            }
            return;
        }

        if (set) {
            String homeName = homeNames.get(index);
            if (click.isShiftClick()) {
                plugin.getHomeGuiService().openConfirmation(player, HomeHolder.GuiType.CONFIRM_DELETE, homeName);
            } else if (click.isRightClick()) {
                homeService.beginRenaming(player.getUniqueId(), homeName);
                player.closeInventory();
                MessageUtil.sendFeature(player, plugin.getHomesConfig(), "enter-name");
                SoundUtil.play(player, plugin.getHomesConfig(), "chat-prompt");
            } else {
                player.closeInventory();
                plugin.getHomeTeleportService().beginTeleport(player, homeName);
            }
            return;
        }

        if (homeService.isBlockedWorld(player.getWorld().getName())) {
            MessageUtil.sendFeature(player, plugin.getHomesConfig(), "blocked-world");
            SoundUtil.play(player, plugin.getHomesConfig(), "fail");
            return;
        }
        FileConfiguration homesConfig = plugin.getHomesConfig();
        String accent = homesConfig.getString("accent", "&#FF8C42");
        int next = homeService.getHomeCount(player.getUniqueId()) + 1;
        String newName = HomeNameUtil.defaultName(next, accent);
        if (homeService.getHomeCount(player.getUniqueId()) >= homeService.getPlayerLimit(player)) {
            MessageUtil.sendFeature(player, homesConfig, "max-homes");
            SoundUtil.play(player, plugin.getHomesConfig(), "fail");
            return;
        }
        homeService.setHome(player, newName).thenRun(() ->
                plugin.getServer().getScheduler().runTask(plugin, () -> {
                    MessageUtil.sendFeature(player, homesConfig, "home-set", "{name}",
                            HomeNameUtil.forMessage(newName, accent));
                    SoundUtil.play(player, plugin.getHomesConfig(), "success");
                    plugin.getHomeGuiService().openMain(player);
                }));
    }

    private void handleConfirmationClick(Player player, HomeHolder holder, int slot) {
        if (slot == plugin.getHomeGuiService().cancelSlot()) {
            reopenMain(player, holder);
            return;
        }
        if (slot != plugin.getHomeGuiService().confirmSlot() || holder.getType() != HomeHolder.GuiType.CONFIRM_DELETE) {
            return;
        }

        player.closeInventory();
        String homeName = holder.getHomeName();
        if (homeName == null) {
            return;
        }
        UUID ownerUuid = holder.resolveOwnerUuid(player);
        boolean adminView = holder.isAdminView();

        plugin.getHomeService().deleteHome(ownerUuid, homeName).thenRun(() ->
                plugin.getServer().getScheduler().runTask(plugin, () -> {
                    if (adminView) {
                        MessageUtil.sendFeature(player, plugin.getHomesConfig(), "hadmin-deleted",
                                "{name}", homeName,
                                "{player}", holder.getTargetName() != null ? holder.getTargetName() : "?");
                    } else {
                        MessageUtil.sendFeature(player, plugin.getHomesConfig(), "home-deleted", "{name}", homeName);
                    }
                    SoundUtil.play(player, plugin.getHomesConfig(), "success");
                    reopenMain(player, holder);
                }));
    }

    private void reopenMain(Player player, HomeHolder holder) {
        if (holder.isAdminView() && holder.getTargetUuid() != null && holder.getTargetName() != null) {
            plugin.getHomeGuiService().openAdminMain(player, holder.getTargetUuid(), holder.getTargetName());
        } else {
            plugin.getHomeGuiService().openMain(player);
        }
    }

    @EventHandler
    public void onChat(AsyncPlayerChatEvent event) {
        Player player = event.getPlayer();
        if (!plugin.getHomeService().isRenaming(player.getUniqueId())) {
            return;
        }
        event.setCancelled(true);
        String message = event.getMessage().trim();
        String oldName = plugin.getHomeService().takeRenaming(player.getUniqueId()).orElse(null);
        if (oldName == null) {
            return;
        }

        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (message.equalsIgnoreCase("cancel")) {
                plugin.getHomeGuiService().openMain(player);
                return;
            }
            FileConfiguration homesConfig = plugin.getHomesConfig();
            String accent = homesConfig.getString("accent", "&#FF8C42");
            String newName = HomeNameUtil.withHomePrefix(message, accent);
            var homeService = plugin.getHomeService();
            if (HomeNameUtil.isBlank(newName)) {
                MessageUtil.sendFeature(player, homesConfig, "name-empty");
                plugin.getHomeGuiService().openMain(player);
                return;
            }
            int maxLen = homesConfig.getInt("settings.max-name-length", 32);
            if (HomeNameUtil.exceedsPlainLength(newName, maxLen)) {
                MessageUtil.sendFeature(player, homesConfig, "name-too-long", "{max}", String.valueOf(maxLen));
                plugin.getHomeGuiService().openMain(player);
                return;
            }
            if (HomeNameUtil.nameTaken(homeService.getHomeNames(player.getUniqueId()), newName, oldName)) {
                MessageUtil.sendFeature(player, homesConfig, "name-taken", "{name}",
                        HomeNameUtil.forMessage(newName, accent));
                plugin.getHomeGuiService().openMain(player);
                return;
            }
            homeService.renameHome(player.getUniqueId(), oldName, newName).thenRun(() ->
                    plugin.getServer().getScheduler().runTask(plugin, () -> {
                        MessageUtil.sendFeature(player, homesConfig, "renamed", "{name}",
                                HomeNameUtil.forMessage(newName, accent));
                        plugin.getHomeGuiService().openMain(player);
                    }));
        });
    }
}
