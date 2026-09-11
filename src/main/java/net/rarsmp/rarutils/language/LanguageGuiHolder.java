package net.rarsmp.rarutils.language;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.jetbrains.annotations.NotNull;

import java.util.List;

public final class LanguageGuiHolder implements InventoryHolder {

    private Inventory inventory;
    private List<String> slotLanguages = List.of();

    public void bind(Inventory inventory) {
        this.inventory = inventory;
    }

    public void setSlotLanguages(List<String> slotLanguages) {
        this.slotLanguages = slotLanguages == null ? List.of() : List.copyOf(slotLanguages);
    }

    public String languageIdForSlot(int slot) {
        for (int i = 0; i + 1 < slotLanguages.size(); i += 2) {
            if (Integer.parseInt(slotLanguages.get(i)) == slot) {
                return slotLanguages.get(i + 1);
            }
        }
        return null;
    }

    @Override
    public @NotNull Inventory getInventory() {
        return inventory;
    }
}
