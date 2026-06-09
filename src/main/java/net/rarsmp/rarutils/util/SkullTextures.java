package net.rarsmp.rarutils.util;

import org.bukkit.Bukkit;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.profile.PlayerProfile;

import java.net.MalformedURLException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.UUID;

public final class SkullTextures {

    private SkullTextures() {
    }

    public static void apply(SkullMeta skullMeta, String texture) {
        if (texture == null || texture.isBlank()) {
            return;
        }
        try {
            String decoded = new String(Base64.getDecoder().decode(texture), StandardCharsets.UTF_8);
            int urlStart = decoded.indexOf("http");
            if (urlStart < 0) {
                return;
            }
            int urlEnd = decoded.indexOf('"', urlStart);
            if (urlEnd < 0) {
                return;
            }
            UUID uuid = UUID.nameUUIDFromBytes(texture.getBytes(StandardCharsets.UTF_8));
            PlayerProfile profile = Bukkit.createPlayerProfile(uuid);
            profile.getTextures().setSkin(new URL(decoded.substring(urlStart, urlEnd)));
            skullMeta.setOwnerProfile(profile);
        } catch (IllegalArgumentException | MalformedURLException ignored) {
        }
    }
}
