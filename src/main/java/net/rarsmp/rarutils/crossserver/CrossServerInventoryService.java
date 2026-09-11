package net.rarsmp.rarutils.crossserver;

import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.AsyncExecutor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.io.BukkitObjectInputStream;
import org.bukkit.util.io.BukkitObjectOutputStream;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.UUID;
import java.util.logging.Level;

public final class CrossServerInventoryService {

    private final RarUtils plugin;
    private final CrossServerInventoryRepository repository;

    public CrossServerInventoryService(RarUtils plugin, AsyncExecutor asyncExecutor) {
        this.plugin = plugin;
        this.repository = new CrossServerInventoryRepository(plugin, asyncExecutor);
    }

    public void connect() throws Exception {
        repository.connect();
    }

    public void close() {
        repository.close();
    }

    public boolean isConnected() {
        return repository.isConnected();
    }

    public void savePlayer(Player player) {
        String serverName = resolveServerName();
        byte[] invData = serializeContents(buildInvArray(player));
        byte[] enderData = serializeContents(player.getEnderChest().getStorageContents());
        if (invData == null || enderData == null) return;
        repository.save(player.getUniqueId(), invData, enderData, serverName);
    }

    public void restorePlayer(Player player) {
        UUID uuid = player.getUniqueId();
        repository.load(uuid).thenAccept(opt -> {
            if (opt.isEmpty()) return;
            var snapshot = opt.get();
            ItemStack[] invItems = deserializeContents(snapshot.invData());
            ItemStack[] enderItems = deserializeContents(snapshot.enderData());
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (!player.isOnline()) return;
                if (invItems != null) {
                    applyInvArray(player, invItems);
                }
                if (enderItems != null) {
                    player.getEnderChest().setStorageContents(enderItems);
                }
            });
        });
    }

    private ItemStack[] buildInvArray(Player player) {
        // Pack: [0-35 storage] [36-39 armor] [40 offhand]
        ItemStack[] storage = player.getInventory().getStorageContents();
        ItemStack[] armor = player.getInventory().getArmorContents();
        ItemStack offhand = player.getInventory().getItemInOffHand();
        ItemStack[] all = new ItemStack[41];
        System.arraycopy(storage, 0, all, 0, Math.min(storage.length, 36));
        System.arraycopy(armor, 0, all, 36, Math.min(armor.length, 4));
        all[40] = offhand;
        return all;
    }

    private void applyInvArray(Player player, ItemStack[] all) {
        if (all.length < 41) return;
        ItemStack[] storage = new ItemStack[36];
        ItemStack[] armor = new ItemStack[4];
        System.arraycopy(all, 0, storage, 0, 36);
        System.arraycopy(all, 36, armor, 0, 4);
        player.getInventory().setStorageContents(storage);
        player.getInventory().setArmorContents(armor);
        player.getInventory().setItemInOffHand(all[40]);
        player.updateInventory();
    }

    private byte[] serializeContents(ItemStack[] items) {
        try (ByteArrayOutputStream byteOut = new ByteArrayOutputStream();
             BukkitObjectOutputStream out = new BukkitObjectOutputStream(byteOut)) {
            out.writeInt(items.length);
            for (ItemStack item : items) {
                out.writeObject(item);
            }
            out.flush();
            return byteOut.toByteArray();
        } catch (Exception ex) {
            plugin.getLogger().log(Level.WARNING, "Failed to serialize inventory", ex);
            return null;
        }
    }

    private ItemStack[] deserializeContents(byte[] data) {
        try (ByteArrayInputStream byteIn = new ByteArrayInputStream(data);
             BukkitObjectInputStream in = new BukkitObjectInputStream(byteIn)) {
            int length = in.readInt();
            ItemStack[] items = new ItemStack[length];
            for (int i = 0; i < length; i++) {
                items[i] = (ItemStack) in.readObject();
            }
            return items;
        } catch (Exception ex) {
            plugin.getLogger().log(Level.WARNING, "Failed to deserialize inventory", ex);
            return null;
        }
    }

    private String resolveServerName() {
        CrossServerService cs = plugin.getCrossServerService();
        if (cs != null) {
            String name = cs.currentServerName();
            if (name != null && !name.isBlank()) return name.trim();
        }
        return plugin.getDatabaseService().getServerName();
    }
}
