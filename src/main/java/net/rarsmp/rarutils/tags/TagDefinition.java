package net.rarsmp.rarutils.tags;

import org.bukkit.Material;

import java.util.List;

public record TagDefinition(
        String id,
        Material material,
        String display,
        String description,
        boolean defaultOwned,
        List<String> gradient
) {
    public boolean gradientTag() {
        return gradient != null && !gradient.isEmpty();
    }

    public String formattedDisplay() {
        return display;
    }
}
