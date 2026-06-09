package net.rarsmp.rarutils.spawner;

import org.bukkit.Material;
import org.bukkit.block.CreatureSpawner;
import org.bukkit.entity.EntityType;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BlockStateMeta;

public final class SpawnerItems {

    private SpawnerItems() {
    }

    public static ItemStack create(EntityType type, int amount) {
        ItemStack item = new ItemStack(Material.SPAWNER, Math.max(1, amount));
        BlockStateMeta meta = (BlockStateMeta) item.getItemMeta();
        if (meta.getBlockState() instanceof CreatureSpawner spawner) {
            spawner.setSpawnedType(type);
            meta.setBlockState(spawner);
        }
        item.setItemMeta(meta);
        return item;
    }

    public static EntityType readType(ItemStack item) {
        if (item == null || item.getType() != Material.SPAWNER) {
            return null;
        }
        if (!(item.getItemMeta() instanceof BlockStateMeta meta)) {
            return null;
        }
        if (meta.getBlockState() instanceof CreatureSpawner spawner) {
            EntityType type = spawner.getSpawnedType();
            return type != null && type != EntityType.UNKNOWN ? type : null;
        }
        return null;
    }
}
