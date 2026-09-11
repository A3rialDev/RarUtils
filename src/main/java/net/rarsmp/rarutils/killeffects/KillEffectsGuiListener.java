package net.rarsmp.rarutils.killeffects;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.shardshop.ShardBalanceService;
import net.rarsmp.rarutils.util.GuiUtil;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.SoundUtil;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;

public final class KillEffectsGuiListener implements Listener {

    private final RarUtils plugin;

    public KillEffectsGuiListener(RarUtils plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof KillEffectsHolder holder)) {
            return;
        }
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (event.getClickedInventory() == null || event.getClickedInventory() != event.getView().getTopInventory()) {
            return;
        }
        event.setCancelled(true);

        KillEffectsGuiService gui = plugin.getKillEffectsGuiService();
        PlayerKillEffectService service = plugin.getPlayerKillEffectService();
        if (gui == null || service == null) {
            return;
        }
        if (!GuiUtil.hasTopInventoryItem(event)) {
            return;
        }

        FileConfiguration config = plugin.getKillEffectsConfig();
        int slot = event.getSlot();

        int prevSlot = controlSlot(config, "prev-slot", 48);
        int nextSlot = controlSlot(config, "next-slot", 50);
        int clearSlot = controlSlot(config, "clear-slot", 3);
        int closeSlot = controlSlot(config, "close-slot", 49);
        int infoSlot = controlSlot(config, "info-slot", 4);
        int equippedSlot = controlSlot(config, "equipped-slot", 5);

        SoundUtil.play(player, config, "ui-click");

        if (slot == closeSlot) {
            if (gui.shouldReturnToShardshop(player) && plugin.getShardshopGuiService() != null) {
                gui.markNavigating(player);
                gui.clearReturnToShardshop(player);
                plugin.getShardshopGuiService().markNavigating(player);
                plugin.getShardshopGuiService().openCosmeticHub(player);
                return;
            }
            gui.markNavigating(player);
            gui.clearReturnToShardshop(player);
            player.closeInventory();
            return;
        }
        if (slot == prevSlot && holder.page() > 0) {
            SoundUtil.play(player, config, "page-turn");
            gui.markNavigating(player);
            gui.open(player, holder.page() - 1);
            return;
        }
        if (slot == nextSlot && holder.page() + 1 < gui.pages(player)) {
            SoundUtil.play(player, config, "page-turn");
            gui.markNavigating(player);
            gui.open(player, holder.page() + 1);
            return;
        }
        if (slot == clearSlot) {
            service.clearSelected(player.getUniqueId());
            SoundUtil.play(player, config, "clear");
            MessageUtil.sendFeature(player, config, "effect-cleared");
            gui.markNavigating(player);
            gui.open(player, holder.page());
            return;
        }
        if (slot == infoSlot || slot == equippedSlot) {
            return;
        }

        KillEffectDefinition effect = gui.effectAtSlot(player, holder, slot);
        if (effect == null) {
            return;
        }

        // Shift-click previews any effect, owned or not, so the shop doubles as a showcase.
        if (event.isShiftClick()) {
            KillEffectAnimator animator = plugin.getKillEffectAnimator();
            if (animator != null) {
                animator.play(effect, player.getLocation());
            }
            MessageUtil.sendFeature(player, config, "effect-preview", "effect", effect.formattedDisplay());
            return;
        }

        boolean owned = service.owns(player.getUniqueId(), effect.id()) || effect.defaultOwned();
        if (owned) {
            if (effect.id().equals(service.getSelectedId(player.getUniqueId()))) {
                return;
            }
            service.grantEffect(player.getUniqueId(), effect.id());
            service.setSelected(player.getUniqueId(), effect.id());
            SoundUtil.play(player, config, "select");
            MessageUtil.sendFeature(player, config, "effect-equipped", "effect", effect.formattedDisplay());
            gui.markNavigating(player);
            gui.open(player, holder.page());
            return;
        }

        // Purchase only — the player clicks again to equip (no auto-equip).
        ShardBalanceService shards = plugin.getShardBalanceService();
        if (shards == null) {
            return;
        }
        long balance = shards.getBalance(player);
        if (balance < effect.price() || !shards.removeShards(player.getUniqueId(), effect.price())) {
            SoundUtil.play(player, config, "fail");
            long needed = Math.max(1L, effect.price() - shards.getBalance(player));
            MessageUtil.sendFeature(player, config, "insufficient-gems",
                    "{amount}", "&#b347ff" + needed);
            return;
        }

        service.grantEffect(player.getUniqueId(), effect.id());
        SoundUtil.play(player, config, "purchase");
        MessageUtil.sendFeature(player, config, "effect-purchased",
                "effect", effect.formattedDisplay(),
                "price", String.valueOf(effect.price()));
        gui.markNavigating(player);
        gui.open(player, holder.page());
    }

    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        if (!(event.getInventory().getHolder() instanceof KillEffectsHolder)) {
            return;
        }
        if (!(event.getPlayer() instanceof Player player)) {
            return;
        }
        KillEffectsGuiService gui = plugin.getKillEffectsGuiService();
        if (gui == null) {
            return;
        }
        if (gui.consumeNavigating(player)) {
            return;
        }
        if (gui.shouldReturnToShardshop(player)) {
            gui.clearReturnToShardshop(player);
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (!player.isOnline() || plugin.getShardshopGuiService() == null) {
                    return;
                }
                plugin.getShardshopGuiService().markNavigating(player);
                plugin.getShardshopGuiService().openCosmeticHub(player);
            });
        }
    }

    private static int controlSlot(FileConfiguration config, String key, int fallback) {
        String controlsPath = "gui.controls." + key;
        if (config.contains(controlsPath)) {
            return config.getInt(controlsPath, fallback);
        }
        return config.getInt("gui." + key, fallback);
    }
}
