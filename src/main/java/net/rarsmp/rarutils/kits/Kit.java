package net.rarsmp.rarutils.kits;

import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.Map;

public final class Kit {

    private final String id;
    private String displayName;
    private int cooldownSeconds;
    private String permission;
    private final Map<Integer, ItemStack> items = new HashMap<>();

    public Kit(String id, String displayName, int cooldownSeconds) {
        this.id = id;
        this.displayName = displayName;
        this.cooldownSeconds = cooldownSeconds;
    }

    public String getId() { return id; }

    public String getDisplayName() { return displayName; }
    public void setDisplayName(String displayName) { this.displayName = displayName; }

    public int getCooldownSeconds() { return cooldownSeconds; }
    public void setCooldownSeconds(int seconds) { this.cooldownSeconds = seconds; }

    public String getPermission() {
        return permission != null && !permission.isBlank()
                ? permission
                : KitService.defaultKitPermission(id);
    }

    public void setPermission(String permission) { this.permission = permission; }

    public Map<Integer, ItemStack> getItems() { return items; }

    public void setItems(Map<Integer, ItemStack> newItems) {
        items.clear();
        items.putAll(newItems);
    }
}
