package net.rarsmp.rarutils.toast;

import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer;
import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.ConfigLoader;
import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.advancement.Advancement;
import org.bukkit.advancement.AdvancementProgress;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Command-triggered "achievements" shown ONLY as the advancement toast (top right),
 * never in chat: hidden advancements with announce_to_chat=false are registered at
 * runtime, then awarded and revoked a few ticks later so only the popup remains.
 */
public final class ToastService {

    private record ToastTrigger(String key, Set<String> commands, Set<String> events, Material icon,
                                String title, String frame, boolean once) {
    }

    private final RarUtils plugin;
    private FileConfiguration config;
    private List<ToastTrigger> triggers = List.of();
    private final Map<UUID, Set<String>> granted = new ConcurrentHashMap<>();
    private FileConfiguration grantedData;

    public ToastService(RarUtils plugin) {
        this.plugin = plugin;
        reload();
    }

    public void reload() {
        config = ConfigLoader.load(plugin, "utils/gameplay/achievements.yml");
        loadGranted();
        List<ToastTrigger> loaded = new ArrayList<>();
        ConfigurationSection root = config.getConfigurationSection("triggers");
        if (root != null) {
            for (String key : root.getKeys(false)) {
                ConfigurationSection section = root.getConfigurationSection(key);
                if (section == null || !section.getBoolean("enabled", true)) {
                    continue;
                }
                Set<String> commands = new HashSet<>();
                for (String command : section.getStringList("commands")) {
                    if (command != null && !command.isBlank()) {
                        commands.add(command.toLowerCase(Locale.ROOT));
                    }
                }
                Set<String> events = new HashSet<>();
                for (String event : section.getStringList("events")) {
                    if (event != null && !event.isBlank()) {
                        events.add(event.toLowerCase(Locale.ROOT));
                    }
                }
                if (commands.isEmpty() && events.isEmpty()) {
                    continue;
                }
                Material icon = Material.matchMaterial(section.getString("icon", "PAPER"));
                if (icon == null || !icon.isItem()) {
                    icon = Material.PAPER;
                }
                String frame = switch (section.getString("frame", "TASK").toUpperCase(Locale.ROOT)) {
                    case "GOAL" -> "goal";
                    case "CHALLENGE" -> "challenge";
                    default -> "task";
                };
                loaded.add(new ToastTrigger(key.toLowerCase(Locale.ROOT), commands, events, icon,
                        section.getString("title", key), frame, section.getBoolean("once", true)));
            }
        }
        triggers = List.copyOf(loaded);
        if (isEnabled()) {
            for (ToastTrigger trigger : triggers) {
                registerAdvancement(trigger);
            }
        }
    }

    public boolean isEnabled() {
        return config.getBoolean("enabled", true);
    }

    /** Called for every player command; base is the lowercase command without slash or namespace. */
    public void handleCommand(Player player, String base) {
        if (!isEnabled() || base == null || base.isBlank()) {
            return;
        }
        for (ToastTrigger trigger : triggers) {
            if (!trigger.commands().contains(base)) {
                continue;
            }
            award(player, trigger);
        }
    }

    /** Called when a gameplay action completes (teleport success, etc.). */
    public void handleEvent(Player player, String eventKey) {
        if (!isEnabled() || player == null || eventKey == null || eventKey.isBlank()) {
            return;
        }
        String normalized = eventKey.toLowerCase(Locale.ROOT);
        for (ToastTrigger trigger : triggers) {
            if (!trigger.events().contains(normalized)) {
                continue;
            }
            award(player, trigger);
        }
    }

    private void award(Player player, ToastTrigger trigger) {
        UUID uuid = player.getUniqueId();
        Set<String> playerGranted = granted.computeIfAbsent(uuid, ignored -> ConcurrentHashMap.newKeySet());
        if (trigger.once()) {
            if (!playerGranted.add(trigger.key())) {
                return;
            }
            grantedData.set(uuid + "." + trigger.key(), System.currentTimeMillis());
            plugin.getYamlBlobStore().saveYamlAsync("toast-achievements", grantedData, "toast-achievements");
        }
        showToast(player, trigger);
    }

    private NamespacedKey keyFor(ToastTrigger trigger) {
        return new NamespacedKey(plugin, "toast_" + trigger.key().replaceAll("[^a-z0-9_.-]", "_"));
    }

    @SuppressWarnings("deprecation")
    private void registerAdvancement(ToastTrigger trigger) {
        NamespacedKey key = keyFor(trigger);
        if (Bukkit.getAdvancement(key) != null) {
            return;
        }
        String titleJson = GsonComponentSerializer.gson().serialize(TextUtil.parse(trigger.title()));
        String json = """
                {
                  "parent": "minecraft:recipes/root",
                  "criteria": {"impossible": {"trigger": "minecraft:impossible"}},
                  "display": {
                    "icon": {"id": "%s"},
                    "title": %s,
                    "description": {"text": "RarSMP"},
                    "frame": "%s",
                    "show_toast": true,
                    "announce_to_chat": false,
                    "hidden": true
                  }
                }
                """.formatted(trigger.icon().getKey(), titleJson, trigger.frame());
        try {
            Bukkit.getUnsafe().loadAdvancement(key, json);
        } catch (Exception ex) {
            plugin.getLogger().warning("[Toast] Could not register toast advancement '" + trigger.key()
                    + "': " + ex.getMessage());
        }
    }

    private void showToast(Player player, ToastTrigger trigger) {
        Advancement advancement = Bukkit.getAdvancement(keyFor(trigger));
        if (advancement == null) {
            return;
        }
        AdvancementProgress progress = player.getAdvancementProgress(advancement);
        for (String criteria : progress.getRemainingCriteria()) {
            progress.awardCriteria(criteria);
        }
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!player.isOnline()) {
                return;
            }
            AdvancementProgress current = player.getAdvancementProgress(advancement);
            for (String criteria : new ArrayList<>(current.getAwardedCriteria())) {
                current.revokeCriteria(criteria);
            }
        }, 3L);
    }

    private void loadGranted() {
        grantedData = plugin.getYamlBlobStore().loadYaml("toast-achievements", "data/toast-achievements.yml");
        granted.clear();
        for (String uuidKey : grantedData.getKeys(false)) {
            try {
                UUID uuid = UUID.fromString(uuidKey);
                ConfigurationSection section = grantedData.getConfigurationSection(uuidKey);
                if (section == null) {
                    continue;
                }
                Set<String> keys = ConcurrentHashMap.newKeySet();
                keys.addAll(section.getKeys(false));
                granted.put(uuid, keys);
            } catch (IllegalArgumentException ignored) {
                // skip non-uuid keys
            }
        }
    }
}
