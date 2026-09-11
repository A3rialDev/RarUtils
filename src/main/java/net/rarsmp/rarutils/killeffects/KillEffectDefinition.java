package net.rarsmp.rarutils.killeffects;

import org.bukkit.Color;
import org.bukkit.Material;

public record KillEffectDefinition(
        String id,
        Material material,
        String display,
        String description,
        String tier,
        String animation,
        Color color,
        String sound,
        boolean defaultOwned,
        long price
) {
    public String formattedDisplay() {
        return display;
    }
}
