package net.rarsmp.rarutils.spawner;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.SoundUtil;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.CreatureSpawner;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.SpawnerSpawnEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Item;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

public final class SpawnerBlockListener implements Listener {

    private final RarUtils plugin;

    public SpawnerBlockListener(RarUtils plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        if (event.getClickedBlock() == null || event.getClickedBlock().getType() != Material.SPAWNER) {
            return;
        }

        Location location = event.getClickedBlock().getLocation();
        if (plugin.getSpawnStashService() != null
                && plugin.getSpawnStashService().getRepository().isProtectedBlock(
                location.getWorld().getName(), location.getBlockX(), location.getBlockY(), location.getBlockZ())) {
            event.setCancelled(true);
            return;
        }

        Player player = event.getPlayer();
        SpawnerService service = plugin.getSpawnerService();
        ItemStack hand = player.getInventory().getItemInMainHand();

        if (hand.getType() == Material.SPAWNER) {
            if (tryStackSpawner(player, hand, location, service, hand.getAmount())) {
                event.setCancelled(true);
            }
            return;
        }

        SpawnerData spawner = resolveOrRegister(service, location);
        if (spawner == null) {
            return;
        }

        event.setCancelled(true);
        plugin.getSpawnerGuiService().openMain(player, spawner);
    }


    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        Block block = event.getBlockPlaced();
        if (block.getType() != Material.SPAWNER) {
            return;
        }
        EntityType type = SpawnerItems.readType(event.getItemInHand());
        if (type == null) {
            type = serviceType(block);
        }
        if (type == null || !SpawnerDropTable.supports(type)) {
            return;
        }
        SpawnerData data = plugin.getSpawnerService().register(block.getLocation(), type);
        data.setCount(1);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onSpawnerSpawn(SpawnerSpawnEvent event) {
        Location location = event.getSpawner().getLocation();
        SpawnerService service = plugin.getSpawnerService();
        if (service.get(location) != null) {
            event.setCancelled(true);
            return;
        }
        EntityType type = service.readBlockType(location);
        if (type != null && SpawnerDropTable.supports(type)) {
            service.register(location, type);
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        Block block = event.getBlock();
        if (block.getType() != Material.SPAWNER) {
            return;
        }
        if (plugin.getSpawnStashService() != null
                && plugin.getSpawnStashService().getRepository().isProtectedBlock(
                block.getWorld().getName(), block.getX(), block.getY(), block.getZ())) {
            event.setCancelled(true);
            return;
        }
        Player player = event.getPlayer();
        if (player.getGameMode() == GameMode.CREATIVE) {
            plugin.getSpawnerService().remove(block.getLocation());
            return;
        }

        SpawnerService service = plugin.getSpawnerService();
        if (!service.hasSilkTouch(player.getInventory().getItemInMainHand())) {
            event.setCancelled(true);
            MessageUtil.sendFeature(player, plugin.getSpawnersConfig(), "no-silk-touch");
            SoundUtil.play(player, plugin.getSpawnersConfig(), "break-denied");
            return;
        }

        SpawnerData spawner = service.get(block.getLocation());
        EntityType type = spawner != null ? spawner.getEntityType() : service.readBlockType(block.getLocation());
        if (type == null) {
            return;
        }

        event.setCancelled(true);
        event.setDropItems(false);

        int count = spawner != null ? spawner.getCount() : 1;
        int dropAmount = player.isSneaking() ? count : 1;
        ItemStack drop = SpawnerItems.create(type, dropAmount);

        block.getWorld().dropItemNaturally(block.getLocation().add(0.5, 0.5, 0.5), drop);

        if (spawner == null) {
            block.setType(Material.AIR);
            return;
        }

        if (player.isSneaking() || spawner.getCount() <= 1) {
            service.remove(block.getLocation());
            block.setType(Material.AIR);
            return;
        }

        spawner.addCount(-1);
        service.syncBlockType(block.getLocation(), type);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent event) {
        ItemStack stack = event.getItemDrop().getItemStack();
        if (stack.getType() != Material.SPAWNER || stack.getAmount() <= 0) {
            return;
        }

        Player player = event.getPlayer();
        Item entity = event.getItemDrop();
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (!entity.isValid() || entity.isDead()) {
                return;
            }
            Block spawner = findSpawnerNear(entity.getLocation());
            if (spawner == null) {
                return;
            }
            if (tryStackSpawner(player, stack, spawner.getLocation(), plugin.getSpawnerService(), stack.getAmount())) {
                entity.remove();
            }
        });
    }

    private Block findSpawnerNear(Location location) {
        Block at = location.getBlock();
        if (at.getType() == Material.SPAWNER) {
            return at;
        }
        Block below = at.getRelative(BlockFace.DOWN);
        if (below.getType() == Material.SPAWNER) {
            return below;
        }
        Block above = at.getRelative(BlockFace.UP);
        if (above.getType() == Material.SPAWNER) {
            return above;
        }
        return null;
    }

    private boolean tryStackSpawner(Player player, ItemStack hand, Location location, SpawnerService service, int amount) {
        if (hand.getAmount() <= 0 || amount <= 0) {
            return false;
        }

        int toAdd = Math.min(amount, hand.getAmount());
        EntityType handType = SpawnerItems.readType(hand);
        if (handType == null) {
            return false;
        }

        SpawnerData existing = resolveOrRegister(service, location);
        if (existing == null) {
            return false;
        }

        if (handType != existing.getEntityType()) {
            return false;
        }

        existing.addCount(toAdd);
        hand.setAmount(hand.getAmount() - toAdd);
        notifyStacked(player, existing.getCount());
        return true;
    }

    private SpawnerData resolveOrRegister(SpawnerService service, Location location) {
        SpawnerData spawner = service.get(location);
        if (spawner != null) {
            return spawner;
        }
        EntityType blockType = service.readBlockType(location);
        if (blockType == null || !SpawnerDropTable.supports(blockType)) {
            return null;
        }
        return service.register(location, blockType);
    }

    private void notifyStacked(Player player, int count) {
        MessageUtil.sendFeature(player, plugin.getSpawnersConfig(), "stacked",
                "{count}", String.valueOf(count));
        SoundUtil.play(player, plugin.getSpawnersConfig(), "stacked");
    }

    private EntityType serviceType(Block block) {
        if (block.getState() instanceof CreatureSpawner spawner) {
            EntityType type = spawner.getSpawnedType();
            return type != null && type != EntityType.UNKNOWN ? type : null;
        }
        return null;
    }
}
