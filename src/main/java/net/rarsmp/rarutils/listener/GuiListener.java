package net.rarsmp.rarutils.listener;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.gui.GuiHolder;
import net.rarsmp.rarutils.util.SoundUtil;
import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

public final class GuiListener implements Listener {

    private final RarUtils plugin;
    private final Set<UUID> navigating = new HashSet<>();

    public GuiListener(RarUtils plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof GuiHolder holder)) {
            return;
        }
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (event.getClickedInventory() == null || event.getClickedInventory() != event.getView().getTopInventory()) {
            return;
        }
        event.setCancelled(true);

        int slot = event.getSlot();
        GuiContext context = resolveContext(holder);
        if (context == null || !getItemSlots(context.config(), context.path()).contains(slot)) {
            return;
        }

        ConfigurationSection item = findItemBySlot(context.config(), context.path(), slot);
        if (item == null) {
            return;
        }

        SoundUtil.play(player, context.config(), "ui-click");
        handleAction(player, holder, context, item);
    }

    @EventHandler
    public void onInventoryClose(InventoryCloseEvent event) {
        if (!(event.getInventory().getHolder() instanceof GuiHolder holder)) {
            return;
        }
        if (holder != GuiHolder.RANKS) {
            return;
        }
        if (!(event.getPlayer() instanceof Player player)) {
            return;
        }
        if (navigating.remove(player.getUniqueId())) {
            return;
        }
        Bukkit.getScheduler().runTask(plugin, () -> plugin.getGuiService().openStore(player));
    }

    private void handleAction(Player player, GuiHolder holder, GuiContext context, ConfigurationSection item) {
        String action = item.getString("action", "");
        boolean closeOnClick = context.config().getBoolean(context.path() + ".close-on-click", false);

        switch (action) {
            case "close" -> {
                player.closeInventory();
                return;
            }
            case "back" -> {
                navigating.add(player.getUniqueId());
                plugin.getGuiService().openStore(player);
                return;
            }
            case "open-gui" -> {
                if ("ranks".equalsIgnoreCase(item.getString("target-gui", ""))) {
                    navigating.add(player.getUniqueId());
                    plugin.getGuiService().openRanks(player);
                }
                return;
            }
            case "store-link", "ranks-link" -> {
                player.closeInventory();
                plugin.getLinkService().sendRanks(player);
                return;
            }
            case "link" -> {
                String messageType = item.getString("message-type");
                if (messageType != null) {
                    plugin.getLinkService().sendLink(player, messageType);
                }
                if (closeOnClick) {
                    player.closeInventory();
                }
                return;
            }
            default -> {
                if (holder == GuiHolder.MEDIA) {
                    String messageType = item.getString("message-type");
                    if (messageType != null) {
                        plugin.getLinkService().sendLink(player, messageType);
                    }
                    if (closeOnClick) {
                        player.closeInventory();
                    }
                } else if (holder == GuiHolder.RULES) {
                    player.performCommand(context.config().getString(context.path() + ".click-command", "discord"));
                }
            }
        }
    }

    private GuiContext resolveContext(GuiHolder holder) {
        return switch (holder) {
            case MEDIA -> new GuiContext(plugin.getLinksConfig(), "media-gui");
            case RULES -> new GuiContext(plugin.getRulesConfig(), "rules-gui");
            case STORE -> new GuiContext(plugin.getLinksConfig(), "store-gui");
            case RANKS -> new GuiContext(plugin.getLinksConfig(), "ranks-gui");
            case LINKS -> new GuiContext(plugin.getLinksConfig(), "links-gui");
        };
    }

    private Set<Integer> getItemSlots(FileConfiguration config, String path) {
        Set<Integer> slots = new HashSet<>();
        ConfigurationSection items = config.getConfigurationSection(path + ".items");
        if (items == null) {
            return slots;
        }
        for (String key : items.getKeys(false)) {
            ConfigurationSection section = items.getConfigurationSection(key);
            if (section != null) {
                slots.add(section.getInt("slot", -1));
            }
        }
        return slots;
    }

    private ConfigurationSection findItemBySlot(FileConfiguration config, String path, int slot) {
        ConfigurationSection items = config.getConfigurationSection(path + ".items");
        if (items == null) {
            return null;
        }
        for (String key : items.getKeys(false)) {
            ConfigurationSection section = items.getConfigurationSection(key);
            if (section != null && section.getInt("slot", -1) == slot) {
                return section;
            }
        }
        return null;
    }

    private record GuiContext(FileConfiguration config, String path) {
    }
}
