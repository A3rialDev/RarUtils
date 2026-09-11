package net.rarsmp.rarutils.invsee;

import net.kyori.adventure.text.Component;
import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class InvRollbackGuiService {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("MMM d, yyyy HH:mm:ss")
            .withZone(ZoneId.systemDefault());

    private final RarUtils plugin;

    public InvRollbackGuiService(RarUtils plugin) {
        this.plugin = plugin;
    }

    public void open(Player viewer, UUID targetUuid, String targetName, int page) {
        FileConfiguration config = plugin.getInvSeeConfig();
        InventorySnapshotService service = plugin.getInventorySnapshotService();
        int pageSize = config.getInt("rollback.gui.content-slots", 45);
        List<InventorySnapshot> all = service.query(targetUuid);
        int totalPages = service.pageCount(all.size(), pageSize);
        int safePage = Math.max(0, Math.min(page, totalPages - 1));
        List<InventorySnapshot> pageEntries = service.page(all, safePage, pageSize);

        String title = config.getString("rollback.gui.title", "&8Rollback: {player} {page}/{pages}")
                .replace("{player}", targetName)
                .replace("{page}", String.valueOf(safePage + 1))
                .replace("{pages}", String.valueOf(totalPages));

        InvRollbackHolder holder = new InvRollbackHolder(targetUuid, targetName, safePage);
        Inventory inventory = Bukkit.createInventory(holder, config.getInt("rollback.gui.size", 54), TextUtil.parseGuiTitle(title));
        holder.bind(inventory);

        ItemStack filler = pane(Material.BLACK_STAINED_GLASS_PANE);
        for (int i = 0; i < inventory.getSize(); i++) {
            inventory.setItem(i, filler);
        }

        for (int i = 0; i < pageEntries.size() && i < pageSize; i++) {
            inventory.setItem(i, buildSnapshotItem(config, pageEntries.get(i)));
        }

        putControl(inventory, config, "previous-page", safePage > 0);
        putControl(inventory, config, "refresh", true);
        putControl(inventory, config, "next-page", safePage + 1 < totalPages);

        viewer.openInventory(inventory);
    }

    private ItemStack buildSnapshotItem(FileConfiguration config, InventorySnapshot snapshot) {
        Material material = Material.matchMaterial(config.getString("rollback.gui.entry-material", "CHEST"));
        if (material == null) {
            material = Material.CHEST;
        }
        ItemStack stack = new ItemStack(material);
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return stack;
        }

        int itemCount = 0;
        for (ItemStack item : snapshot.contents()) {
            if (item != null && !item.getType().isAir()) {
                itemCount++;
            }
        }

        meta.displayName(TextUtil.parseGuiItemName(config.getString("rollback.gui.entry-name", "&#55aaff&lSnapshot &#ffffff#{id}")
                .replace("{id}", String.valueOf(snapshot.id()))));

        List<String> template = config.getStringList("rollback.gui.entry-lore");
        if (template.isEmpty()) {
            template = List.of(
                    "&8Inventory Snapshot",
                    "&7",
                    "&#55aaffInformation:",
                    "&fReason: &#ffffff{reason}",
                    "&fItems: &#ffffff{items}",
                    "&fDate: &#ffffff{date}",
                    "&7",
                    "&#FFFF00▶ &#FFFF00&l&nCLICK&r &#FFFF00to rollback"
            );
        }

        List<Component> lore = new ArrayList<>(template.size());
        for (String line : template) {
            lore.add(TextUtil.parseGuiLore(line
                    .replace("{id}", String.valueOf(snapshot.id()))
                    .replace("{reason}", snapshot.reason().display())
                    .replace("{items}", String.valueOf(itemCount))
                    .replace("{date}", DATE.format(Instant.ofEpochMilli(snapshot.timestamp())))));
        }
        meta.lore(lore);
        stack.setItemMeta(meta);
        return stack;
    }

    private void putControl(Inventory inventory, FileConfiguration config, String key, boolean enabled) {
        ConfigurationSection section = config.getConfigurationSection("rollback.gui.controls." + key);
        if (section == null) {
            return;
        }
        int slot = section.getInt("slot", -1);
        if (slot < 0 || slot >= inventory.getSize()) {
            return;
        }
        Material material = Material.matchMaterial(section.getString("material", "PAPER"));
        if (material == null) {
            material = Material.PAPER;
        }
        ItemStack stack = new ItemStack(material);
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.displayName(TextUtil.parseGuiItemName(section.getString("name", "&fControl")));
            List<String> loreLines = enabled
                    ? section.getStringList("lore")
                    : section.getStringList("disabled-lore");
            if (loreLines.isEmpty()) {
                loreLines = section.getStringList("lore");
            }
            List<Component> lore = new ArrayList<>(loreLines.size());
            for (String line : loreLines) {
                lore.add(TextUtil.parseGuiLore(line));
            }
            meta.lore(lore);
            stack.setItemMeta(meta);
        }
        inventory.setItem(slot, stack);
    }

    private static ItemStack pane(Material material) {
        ItemStack stack = new ItemStack(material);
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.displayName(Component.empty());
            stack.setItemMeta(meta);
        }
        return stack;
    }
}
