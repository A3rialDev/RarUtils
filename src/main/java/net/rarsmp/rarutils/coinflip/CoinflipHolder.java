package net.rarsmp.rarutils.coinflip;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

public final class CoinflipHolder implements InventoryHolder {

    public enum View {
        LIST,
        CONFIRM,
        ANIMATION
    }

    private Inventory inventory;
    private final View view;
    private final int page;
    private final CoinflipSort sort;
    private final UUID targetCreator;
    private final UUID playerOne;
    private final UUID playerTwo;
    private final double amount;

    public CoinflipHolder(View view, int page, CoinflipSort sort) {
        this(view, page, sort, null, null, null, 0);
    }

    public CoinflipHolder(View view, UUID targetCreator, double amount) {
        this(view, 0, CoinflipSort.NEWEST, targetCreator, null, null, amount);
    }

    public CoinflipHolder(View view, UUID playerOne, UUID playerTwo, double amount) {
        this(view, 0, CoinflipSort.NEWEST, null, playerOne, playerTwo, amount);
    }

    private CoinflipHolder(View view, int page, CoinflipSort sort, @Nullable UUID targetCreator,
                           @Nullable UUID playerOne, @Nullable UUID playerTwo, double amount) {
        this.view = view;
        this.page = page;
        this.sort = sort;
        this.targetCreator = targetCreator;
        this.playerOne = playerOne;
        this.playerTwo = playerTwo;
        this.amount = amount;
    }

    void bind(Inventory inventory) {
        this.inventory = inventory;
    }

    public View view() {
        return view;
    }

    public int page() {
        return page;
    }

    public CoinflipSort sort() {
        return sort;
    }

    @Nullable
    public UUID targetCreator() {
        return targetCreator;
    }

    @Nullable
    public UUID playerOne() {
        return playerOne;
    }

    @Nullable
    public UUID playerTwo() {
        return playerTwo;
    }

    public double amount() {
        return amount;
    }

    @Override
    public @NotNull Inventory getInventory() {
        return inventory;
    }
}
