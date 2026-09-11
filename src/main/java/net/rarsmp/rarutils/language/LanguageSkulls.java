package net.rarsmp.rarutils.language;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.object.ObjectContents;
import net.kyori.adventure.text.object.PlayerHeadObjectContents;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.profile.PlayerProfile;

import java.net.MalformedURLException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Map;
import java.util.UUID;

public final class LanguageSkulls {

    private static final String FALLBACK_HASH = "b3acf3292c4e6b7b9c9c5c5c5c5c5c5c5c5c5c5c5c5c5c5c5c5c5c5c5c5c5c5c5c";

    private static final Map<String, String> HASHES = Map.ofEntries(
            Map.entry("en", "cd91456877f54bf1ace251e4cee40dba597d2cc40362cb8f4ed711e50b0be5b3"),
            Map.entry("es", "32bd4521983309e0ad76c1ee29874287957ec3d96f8d889324da8c887e485ea8"),
            Map.entry("fr", "6903349fa45bdd87126d9cd3c6c0abba7dbd6f56fb8d78701873a1e7c8ee33cf"),
            Map.entry("de", "5e7899b4806858697e283f084d9173fe487886453774626b24bd8cfecc77b3f"),
            Map.entry("it", "85ce89223fa42fe06ad65d8d44ca412ae899c831309d68924dfe0d142fdbeea4"),
            Map.entry("pt", "ebd51f4693af174e6fe1979233d23a40bb987398e3891665fafd2ba567b5a53a"),
            Map.entry("pt_br", "9668a1fb6af81b231bbcc4de5f7f95803bbd194f5827da027fa70321cf47c"),
            Map.entry("nl", "c23cf210edea396f2f5dfbced69848434f93404eefeabf54b23c073b090adf"),
            Map.entry("pl", "921b2af8d2322282fce4a1aa4f257a52b68e27eb334f4a181fd976bae6d8eb"),
            Map.entry("ru", "16eafef980d6117dabe8982ac4b4509887e2c4621f6a8fe5c9b735a83d775ad"),
            Map.entry("uk", "28b9f52e36aa5c7caaa1e7f26ea97e28f635e8eac9aef74cec97f465f5a6b51"),
            Map.entry("cs", "48152b7334d7ecf335e47a4f35defbd2eb6957fc7bfe94212642d62f46e61e"),
            Map.entry("hu", "4a9c3c4b6c5031332dd2bfece5e31e999f8deff55474065cc86993d7bdcdbd0"),
            Map.entry("ro", "dceb1708d5404ef326103e7b60559c9178f3dce729007ac9a0b498bdebe46107"),
            Map.entry("fi", "59f2349729a7ec8d4b1478adfe5ca8af96479e983fbad238ccbd81409b4ed"),
            Map.entry("sv", "e910904bff9c86f6ed47688e9429c26e8d9c5d5743bd3ebb8e6f5040be192998"),
            Map.entry("no", "e0596e165ec3f389b59cfdda93dd6e363e97d9c6456e7c2e123973fa6c5fda"),
            Map.entry("da", "10c23055c392606f7e531daa2676ebe2e348988810c15f15dc5b3733998232"),
            Map.entry("el", "1514de6dd2b7682b1d3ebcd10291ae1f021e3012b5c8beffeb75b1819eb4259d"),
            Map.entry("tr", "9852b9aba3482348514c1034d0affe73545c9de679ae4647f99562b5e5f47d09"),
            Map.entry("ar", "a4be759a9cf7f0a19a7e8e62f23789ad1d21cebae38af9d9541676a3db001572"),
            Map.entry("he", "5a1b4fa09b3a63273cb2a7cde2f5cd62c3218faca7525d9d4a44c2eee3a2963c"),
            Map.entry("ja", "d6c2ca7238666ae1b9dd9daa3d4fc829db22609fb569312dec1fb0c8d6dd6c1d"),
            Map.entry("ko", "fc1be5f12f45e413eda56f3de94e08d90ede8e339c7b1e8f32797390e9a5f"),
            Map.entry("zh_cn", "7f9bc035cdc80f1ab5e1198f29f3ad3fdd2b42d9a69aeb64de990681800b98dc"),
            Map.entry("zh_tw", "702a4afb2e1e2e3a1894a8b74272f95cfa994ce53907f9ac140bd3c932f9f"),
            Map.entry("th", "2a7916e4a852f7e6f3f3de19c7fb57686a37bce834bd54684a7dbef8d53fb"),
            Map.entry("vi", "1c8b7c7fb08ab8947812bb9d14da049ed2d51ad8cb932b392c2266b257adc2ac"),
            Map.entry("id", "cbe63fcaa0203f8046fb96375d079a5c09b4161d0119d7194566e689cab18f68"),
            Map.entry("hi", "2f89e46f1d5454c967676efb4977a84a18d0084326c76c7bfc4e7843bb1a901")
    );

    private LanguageSkulls() {
    }

    public static String textureFor(LanguageDefinition language) {
        if (language == null) {
            return fromHash(FALLBACK_HASH);
        }
        if (language.texture() != null && !language.texture().isBlank()) {
            return language.texture();
        }
        String hash = HASHES.get(language.id());
        return fromHash(hash != null ? hash : FALLBACK_HASH);
    }

    public static String fromHash(String hash) {
        String json = "{\"textures\":{\"SKIN\":{\"url\":\"http://textures.minecraft.net/texture/"
                + hash + "\"}}}";
        return Base64.getEncoder().encodeToString(json.getBytes(StandardCharsets.UTF_8));
    }

    public static void apply(SkullMeta skullMeta, LanguageDefinition language) {
        applyTexture(skullMeta, textureFor(language));
    }

    public static void applyTexture(SkullMeta skullMeta, String texture) {
        if (skullMeta == null || texture == null || texture.isBlank()) {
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

    /** Inline player-head flag for chat-style labels (dialogs, components). */
    public static Component headComponent(LanguageDefinition language) {
        if (language == null) {
            return Component.empty();
        }
        try {
            String texture = textureFor(language);
            UUID uuid = UUID.nameUUIDFromBytes(("lang:" + language.id()).getBytes(StandardCharsets.UTF_8));
            PlayerHeadObjectContents.Builder headBuilder = ObjectContents.playerHead()
                    .id(uuid)
                    .name("flag_" + language.id());
            headBuilder.profileProperty(PlayerHeadObjectContents.property("textures", texture, ""));
            return Component.object(headBuilder.build());
        } catch (Throwable ignored) {
            return Component.empty();
        }
    }

    public static ItemStack createItem(LanguageDefinition language, String displayName, boolean selected) {
        ItemStack stack = new ItemStack(Material.PLAYER_HEAD);
        SkullMeta meta = (SkullMeta) stack.getItemMeta();
        if (meta == null) {
            return stack;
        }
        apply(meta, language);
        meta.displayName(net.rarsmp.rarutils.util.TextUtil.parseGuiItemName(
                (selected ? "&#b5ff00&l" : "&#FFFFFF") + displayName));
        stack.setItemMeta(meta);
        return stack;
    }
}
