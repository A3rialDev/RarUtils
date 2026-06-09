package net.rarsmp.rarutils.invsee;

public enum InventorySnapshotReason {
    JOIN("Joined"),
    QUIT("Quit"),
    DEATH("Death"),
    CHANGE("Inventory change"),
    ROLLBACK("Rollback"),
    INVSEE("Invsee edit");

    private final String display;

    InventorySnapshotReason(String display) {
        this.display = display;
    }

    public String display() {
        return display;
    }
}
