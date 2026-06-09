package net.rarsmp.rarutils.warp;

import java.awt.Color;

public final class WarpColorUtil {

    private WarpColorUtil() {
    }

    public static String colorCode(String warpName) {
        int hash = Math.abs(warpName.toLowerCase().hashCode());
        float hue = (hash % 360) / 360f;
        float saturation = 0.55f + (hash % 25) / 100f;
        float brightness = 0.75f + (hash % 20) / 100f;
        Color color = Color.getHSBColor(hue, Math.min(1f, saturation), Math.min(1f, brightness));
        return String.format("&#%02x%02x%02x", color.getRed(), color.getGreen(), color.getBlue());
    }

    public static String normalizeStoredColor(String stored) {
        if (stored == null || stored.isBlank()) {
            return null;
        }
        String value = stored.trim();
        if (value.startsWith("&#")) {
            return value;
        }
        if (value.startsWith("#")) {
            return "&#" + value.substring(1);
        }
        if (value.matches("[A-Fa-f0-9]{6}")) {
            return "&#" + value;
        }
        return value;
    }
}
