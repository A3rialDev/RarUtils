package net.rarsmp.rarutils.shardshop;

import org.bukkit.Material;

import java.util.Collections;
import java.util.List;

public final class ShardshopItem {

    public enum Type {
        TAG,
        KILL_EFFECT,
        ITEM
    }

    private final String id;
    private final String categoryId;
    private final int page;
    private final int slot;
    private final Type type;
    private final Material material;
    private final long price;
    private final String displayName;
    private final String tagId;
    private final int amount;
    private final List<String> commands;

    public ShardshopItem(String id, String categoryId, int page, int slot, Type type, Material material,
                         long price, String displayName, String tagId, int amount, List<String> commands) {
        this.id = id;
        this.categoryId = categoryId;
        this.page = page;
        this.slot = slot;
        this.type = type;
        this.material = material;
        this.price = price;
        this.displayName = displayName;
        this.tagId = tagId;
        this.amount = amount;
        this.commands = commands == null ? List.of() : List.copyOf(commands);
    }

    public String id() {
        return id;
    }

    public String categoryId() {
        return categoryId;
    }

    public int page() {
        return page;
    }

    public int slot() {
        return slot;
    }

    public Type type() {
        return type;
    }

    public Material material() {
        return material;
    }

    public long price() {
        return price;
    }

    public String displayName() {
        return displayName;
    }

    public String tagId() {
        return tagId;
    }

    public int amount() {
        return amount;
    }

    public List<String> commands() {
        return commands;
    }
}
