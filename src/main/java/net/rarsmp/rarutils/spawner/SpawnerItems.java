package net.rarsmp.rarutils.spawner;

import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.TooltipDisplay;
import net.kyori.adventure.text.Component;
import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.CreatureSpawner;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.EntityType;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BlockStateMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class SpawnerItems {

    private static NamespacedKey entityTypeKey;

    private SpawnerItems() {
    }

    public static void init(RarUtils plugin) {
        entityTypeKey = new NamespacedKey(plugin, "spawner-entity-type");
    }

    public static ItemStack create(RarUtils plugin, EntityType type, int amount) {
        ensureKey(plugin);
        ItemStack item = new ItemStack(Material.SPAWNER, Math.max(1, amount));
        applyMeta(plugin, item, type);
        return item;
    }

    /** Refreshes legacy spawner stacks (removes vanilla warning lines and block entity data). */
    public static void refresh(RarUtils plugin, ItemStack item) {
        if (item == null || item.getType() != Material.SPAWNER) {
            return;
        }
        EntityType type = readType(item);
        if (type == null) {
            return;
        }
        applyMeta(plugin, item, type);
    }

    public static EntityType readType(ItemStack item) {
        if (item == null || item.getType() != Material.SPAWNER) {
            return null;
        }
        if (!(item.getItemMeta() instanceof ItemMeta meta)) {
            return null;
        }
        if (entityTypeKey != null) {
            String stored = meta.getPersistentDataContainer().get(entityTypeKey, PersistentDataType.STRING);
            EntityType fromPdc = parseEntityType(stored);
            if (fromPdc != null) {
                return fromPdc;
            }
        }
        if (meta instanceof BlockStateMeta blockMeta
                && blockMeta.getBlockState() instanceof CreatureSpawner spawner) {
            EntityType type = spawner.getSpawnedType();
            return type != null && type != EntityType.UNKNOWN ? type : null;
        }
        return null;
    }

    private static void applyMeta(RarUtils plugin, ItemStack item, EntityType type) {
        ItemMeta meta = item.getItemMeta();
        if (meta instanceof BlockStateMeta) {
            ItemMeta plain = Bukkit.getItemFactory().getItemMeta(Material.SPAWNER);
            if (plain != null) {
                meta = plain;
            }
        }
        if (meta == null) {
            return;
        }
        meta.getPersistentDataContainer().set(entityTypeKey, PersistentDataType.STRING, type.name());

        FileConfiguration config = plugin.getSpawnersConfig();
        String typeName = plugin.getSpawnerService().prettyEntityName(type);
        String nameColor = config.getString("item.name-color", "&f");
        String displayPlain = (typeName + " Spawner").toLowerCase(Locale.ROOT);
        meta.displayName(TextUtil.parse(nameColor + TextUtil.toTinyCaps(displayPlain)));

        List<Component> lore = new ArrayList<>();
        double worth = config.getDouble("item.worth", 1.0);
        if (worth > 0.0 && plugin.getItemWorthService() != null) {
            lore.add(TextUtil.parseGuiLore(plugin.getItemWorthService().formatWorthLine(worth)));
        }
        meta.lore(lore.isEmpty() ? null : lore);
        item.setItemMeta(meta);

        item.unsetData(DataComponentTypes.BLOCK_DATA);
        item.setData(DataComponentTypes.TOOLTIP_DISPLAY, TooltipDisplay.tooltipDisplay()
                .addHiddenComponents(DataComponentTypes.BLOCK_DATA)
                .build());
    }

    private static EntityType parseEntityType(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            EntityType type = EntityType.valueOf(raw.toUpperCase(Locale.ROOT));
            return type != EntityType.UNKNOWN ? type : null;
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    private static void ensureKey(RarUtils plugin) {
        if (entityTypeKey == null) {
            init(plugin);
        }
    }
}
