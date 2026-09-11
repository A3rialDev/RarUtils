package net.rarsmp.rarutils.spoof;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.rarsmp.rarutils.RarUtils;
import org.bukkit.Bukkit;

import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Fetches a pool of real, signed player skins from Mojang so spoof bots render with genuine
 * skins on the tab list (instead of the default Steve). Fetched once, off the main thread.
 */
public final class SpoofSkinPool {

    public record Skin(String value, String signature) {
    }

    /** Real premium accounts to borrow skins from. Overridable via spoof data (skin-usernames). */
    private static final List<String> DEFAULT_NAMES = List.of(
            "Technoblade", "Dream", "GeorgeNotFound", "Sapnap", "TommyInnit", "Ph1LzA",
            "Ranboo", "Tubbo", "WilburSoot", "Skeppy", "BadBoyHalo", "Purpled",
            "Fundy", "Nihachu", "Quackity", "Slimecicle", "Punz", "TinaKitten",
            "Notch", "jeb_", "Dinnerbone", "Grumm", "CaptainSparklez", "xNestorio",
            "Vikkstar123", "LDShadowLady", "Grian", "Mumbo", "PewDiePie", "Antfrost");

    private final RarUtils plugin;
    private final List<Skin> skins = new CopyOnWriteArrayList<>();

    public SpoofSkinPool(RarUtils plugin) {
        this.plugin = plugin;
    }

    public boolean isReady() {
        return !skins.isEmpty();
    }

    public Skin random() {
        if (skins.isEmpty()) {
            return null;
        }
        return skins.get(ThreadLocalRandom.current().nextInt(skins.size()));
    }

    /** Fetches all skins off-thread, then runs {@code onReady} on the main thread if any loaded. */
    public void load(Runnable onReady) {
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            List<Skin> fetched = new ArrayList<>();
            for (String name : DEFAULT_NAMES) {
                Skin skin = fetch(name);
                if (skin != null) {
                    fetched.add(skin);
                }
            }
            if (!fetched.isEmpty()) {
                skins.clear();
                skins.addAll(fetched);
                plugin.getLogger().info("[Spoof] Loaded " + fetched.size() + " real skins for bots.");
                if (onReady != null) {
                    Bukkit.getScheduler().runTask(plugin, onReady);
                }
            } else {
                plugin.getLogger().warning("[Spoof] Could not load any skins (bots will use default skin).");
            }
        });
    }

    private Skin fetch(String name) {
        try {
            String uuid = readUuid(name);
            if (uuid == null) {
                return null;
            }
            URL url = new URL("https://sessionserver.mojang.com/session/minecraft/profile/"
                    + uuid + "?unsigned=false");
            HttpURLConnection connection = (HttpURLConnection) url.openConnection();
            connection.setConnectTimeout(4000);
            connection.setReadTimeout(4000);
            if (connection.getResponseCode() != 200) {
                return null;
            }
            JsonObject object = JsonParser.parseReader(
                    new InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8)).getAsJsonObject();
            JsonArray properties = object.getAsJsonArray("properties");
            if (properties == null) {
                return null;
            }
            for (int i = 0; i < properties.size(); i++) {
                JsonObject property = properties.get(i).getAsJsonObject();
                if ("textures".equals(property.get("name").getAsString())) {
                    String value = property.get("value").getAsString();
                    String signature = property.has("signature") ? property.get("signature").getAsString() : null;
                    if (value != null && !value.isBlank()) {
                        return new Skin(value, signature);
                    }
                }
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    private String readUuid(String name) {
        try {
            URL url = new URL("https://api.mojang.com/users/profiles/minecraft/" + name);
            HttpURLConnection connection = (HttpURLConnection) url.openConnection();
            connection.setConnectTimeout(4000);
            connection.setReadTimeout(4000);
            if (connection.getResponseCode() != 200) {
                return null;
            }
            JsonObject object = JsonParser.parseReader(
                    new InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8)).getAsJsonObject();
            return object.has("id") ? object.get("id").getAsString() : null;
        } catch (Exception ignored) {
            return null;
        }
    }
}
