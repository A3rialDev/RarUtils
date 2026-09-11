package net.rarsmp.rarutils.spoof;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.GuiCloseItems;
import net.rarsmp.rarutils.util.GuiUtil;
import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

/** /spoof gui — chest menu for the spoof player settings. */
public final class SpoofGui implements Listener {

    private record Pace(String label, long min, long max) {
    }

    private static final List<Pace> PACES = List.of(
            new Pace("Chatty", 20L, 70L),
            new Pace("Normal", 45L, 160L),
            new Pace("Quiet", 120L, 320L));

    private final class Holder implements InventoryHolder {
        @Override
        public @NotNull Inventory getInventory() {
            return Bukkit.createInventory(this, 27);
        }
    }

    private final RarUtils plugin;

    public SpoofGui(RarUtils plugin) {
        this.plugin = plugin;
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    public void open(Player player) {
        FileConfiguration config = plugin.getSpoofConfig();
        int size = config.getInt("gui.size", 27);
        String title = config.getString("gui.title", "&8Spoof Settings");
        Inventory inventory = Bukkit.createInventory(new Holder(), size, TextUtil.parseGuiTitle(title));
        render(inventory);
        player.openInventory(inventory);
    }

    private void render(Inventory inventory) {
        SpoofPlayerService service = plugin.getSpoofPlayerService();
        if (service == null) {
            return;
        }
        FileConfiguration config = plugin.getSpoofConfig();
        Material fillerMaterial = Material.matchMaterial(config.getString("gui.filler", "GRAY_STAINED_GLASS_PANE"));
        if (fillerMaterial == null) {
            fillerMaterial = Material.GRAY_STAINED_GLASS_PANE;
        }
        GuiUtil.applyOutlineFillers(inventory, namedItem(fillerMaterial, " "));

        int chatSlot = config.getInt("gui.chat-slot", 10);
        int paceSlot = config.getInt("gui.pace-slot", 12);
        int visibleSlot = config.getInt("gui.visible-slot", 14);
        int infoSlot = config.getInt("gui.info-slot", 16);
        int closeSlot = config.getInt("gui.close-slot", 18);

        boolean chat = service.isChatEnabled();
        ConfigurationSection chatSection = config.getConfigurationSection(chat
                ? "gui.chat.enabled" : "gui.chat.disabled");
        inventory.setItem(chatSlot, fromSection(chatSection));

        Pace pace = currentPace(service);
        ConfigurationSection paceSection = config.getConfigurationSection("gui.pace");
        inventory.setItem(paceSlot, fromSection(paceSection,
                "{pace}", pace.label(),
                "{min}", String.valueOf(service.chatMinSeconds()),
                "{max}", String.valueOf(service.chatMaxSeconds())));

        SpoofPlayerService.Visibility level = service.visibility();
        ConfigurationSection visibleSection = config.getConfigurationSection(
                "gui.visibility." + level.name().toLowerCase(java.util.Locale.ROOT));
        inventory.setItem(visibleSlot, fromSection(visibleSection));

        ConfigurationSection infoSection = config.getConfigurationSection("gui.info");
        inventory.setItem(infoSlot, fromSection(infoSection,
                "{count}", String.valueOf(service.count()),
                "{bodies}", String.valueOf(service.bodyCount())));

        ConfigurationSection closeSection = config.getConfigurationSection("gui.close");
        if (closeSection != null) {
            inventory.setItem(closeSlot, fromSection(closeSection));
        } else {
            inventory.setItem(closeSlot, GuiCloseItems.build(plugin));
        }
    }

    private Pace currentPace(SpoofPlayerService service) {
        for (Pace pace : PACES) {
            if (pace.min() == service.chatMinSeconds() && pace.max() == service.chatMaxSeconds()) {
                return pace;
            }
        }
        return new Pace("Custom", service.chatMinSeconds(), service.chatMaxSeconds());
    }

    private ItemStack fromSection(ConfigurationSection section, String... replacements) {
        if (section == null) {
            return new ItemStack(Material.PAPER);
        }
        Material material = Material.matchMaterial(section.getString("material", "PAPER"));
        if (material == null) {
            material = Material.PAPER;
        }
        String name = section.getString("name", " ");
        List<String> lore = new ArrayList<>(section.getStringList("lore"));
        for (int i = 0; i + 1 < replacements.length; i += 2) {
            String key = replacements[i];
            String value = replacements[i + 1];
            name = name.replace(key, value);
            for (int j = 0; j < lore.size(); j++) {
                lore.set(j, lore.get(j).replace(key, value));
            }
        }
        return namedItem(material, name, lore.toArray(new String[0]));
    }

    private ItemStack fromSection(ConfigurationSection section) {
        return fromSection(section, new String[0]);
    }

    private ItemStack namedItem(Material material, String name, String... lore) {
        ItemStack stack = new ItemStack(material);
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.displayName(TextUtil.parseGuiItemName(name));
            if (lore.length > 0) {
                meta.lore(TextUtil.parseGuiLoreList(List.of(lore)));
            }
            stack.setItemMeta(meta);
        }
        return stack;
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof Holder)) {
            return;
        }
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player) || !player.hasPermission("rarutils.spoof")) {
            return;
        }
        SpoofPlayerService service = plugin.getSpoofPlayerService();
        if (service == null) {
            return;
        }

        FileConfiguration config = plugin.getSpoofConfig();
        int slot = event.getRawSlot();
        if (slot == config.getInt("gui.close-slot", 18)) {
            player.closeInventory();
            return;
        }
        if (slot == config.getInt("gui.chat-slot", 10)) {
            service.setChatEnabled(!service.isChatEnabled());
        } else if (slot == config.getInt("gui.pace-slot", 12)) {
            Pace current = currentPace(service);
            int index = 0;
            for (int i = 0; i < PACES.size(); i++) {
                if (PACES.get(i).label().equals(current.label())) {
                    index = (i + 1) % PACES.size();
                    break;
                }
            }
            Pace next = PACES.get(index);
            service.setChatInterval(next.min(), next.max());
        } else if (slot == config.getInt("gui.visible-slot", 14)) {
            SpoofPlayerService.Visibility next = service.visibility().next();
            service.setVisibilityLevel(next);
            String prefix = config.getString("prefix", "&#FF9500&lSPOOF &#888888▶");
            String description = switch (next) {
                case LOW -> "&#FFFFFFLow &7— tab list and chat only";
                case MEDIUM -> "&#FFD700Medium &7— plus the multiplayer server list";
                case HIGH -> "&#b5ff00High &7— plus NPC bodies &8(" + service.bodyCount() + " at spawn)";
            };
            player.sendMessage(TextUtil.parse(prefix + " &fVisibility set to " + description));
        } else {
            return;
        }
        render(event.getInventory());
    }
}
