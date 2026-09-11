package net.rarsmp.rarutils.language;

import org.bukkit.Material;

public record LanguageDefinition(
        String id,
        String displayName,
        Material icon,
        String texture,
        int slotOrder
) {
}
