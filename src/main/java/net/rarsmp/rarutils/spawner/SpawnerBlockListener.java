package net.rarsmp.rarutils.spawner;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.security.EntityLimiterListener;
import net.rarsmp.rarutils.util.MessageUtil;
import net.rarsmp.rarutils.util.SoundUtil;
import org.bukkit.Chunk;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.CreatureSpawner;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Item;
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
        if (isProtectedStash(location)) {
            event.setCancelled(true);
            return;
        }

        Player player = event.getPlayer();
        SpawnerService service = plugin.getSpawnerService();
        ItemStack hand = player.getInventory().getItemInMainHand();

        if (hand.getType() == Material.SPAWNER) {
            int toTry = player.isSneaking() ? hand.getAmount() : 1;
            int added = tryStackSpawner(player, hand, location, service, toTry);
            if (added > 0) {
                hand.setAmount(hand.getAmount() - added);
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

        Chunk chunk = block.getChunk();
        EntityLimiterListener limiter = plugin.getEntityLimiterListener();
        if (limiter != null && limiter.isEntityLimitReached(chunk)) {
            event.setCancelled(true);
            MessageUtil.sendFeature(event.getPlayer(), plugin.getSpawnersConfig(), "entity-limit");
            SoundUtil.play(event.getPlayer(), plugin.getSpawnersConfig(), "fail");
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
        if (isProtectedStash(block.getLocation())) {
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
        for (long delay : new long[] {1L, 2L, 4L, 8L}) {
            plugin.getServer().getScheduler().runTaskLater(plugin, () -> attemptDropStack(player, entity), delay);
        }
    }

    private void attemptDropStack(Player player, Item entity) {
        if (!entity.isValid() || entity.isDead()) {
            return;
        }
        ItemStack stack = entity.getItemStack();
        if (stack.getType() != Material.SPAWNER || stack.getAmount() <= 0) {
            return;
        }

        Block spawner = findSpawnerNear(entity.getLocation());
        if (spawner == null) {
            return;
        }
        if (isProtectedStash(spawner.getLocation())) {
            return;
        }

        int added = tryStackSpawner(player, stack, spawner.getLocation(), plugin.getSpawnerService(), stack.getAmount());
        if (added <= 0) {
            return;
        }
        if (stack.getAmount() <= added) {
            entity.remove();
        } else {
            stack.setAmount(stack.getAmount() - added);
            entity.setItemStack(stack);
        }
    }

    private Block findSpawnerNear(Location location) {
        World world = location.getWorld();
        if (world == null) {
            return null;
        }
        int bx = location.getBlockX();
        int by = location.getBlockY();
        int bz = location.getBlockZ();
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    Block block = world.getBlockAt(bx + dx, by + dy, bz + dz);
                    if (block.getType() == Material.SPAWNER) {
                        return block;
                    }
                }
            }
        }
        return null;
    }

    private int tryStackSpawner(Player player, ItemStack hand, Location location, SpawnerService service, int amount) {
        if (hand.getAmount() <= 0 || amount <= 0) {
            return 0;
        }

        EntityType handType = SpawnerItems.readType(hand);
        if (handType == null) {
            return 0;
        }

        SpawnerData existing = resolveOrRegister(service, location);
        if (existing == null) {
            return 0;
        }

        if (handType != existing.getEntityType()) {
            return 0;
        }

        int max = service.maxSpawnerCount();
        int space = max - existing.getCount();
        if (space <= 0) {
            MessageUtil.sendFeature(player, plugin.getSpawnersConfig(), "max-stacked",
                    "{max}", String.valueOf(max));
            SoundUtil.play(player, plugin.getSpawnersConfig(), "fail");
            return 0;
        }

        int toAdd = Math.min(amount, Math.min(hand.getAmount(), space));
        existing.addCount(toAdd);
        notifyStacked(player, existing.getCount());
        return toAdd;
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

    private boolean isProtectedStash(Location location) {
        return plugin.getSpawnStashService() != null
                && plugin.getSpawnStashService().getRepository().isProtectedBlock(
                location.getWorld().getName(), location.getBlockX(), location.getBlockY(), location.getBlockZ());
    }

    private EntityType serviceType(Block block) {
        if (block.getState() instanceof CreatureSpawner spawner) {
            EntityType type = spawner.getSpawnedType();
            return type != null && type != EntityType.UNKNOWN ? type : null;
        }
        return null;
    }
}
