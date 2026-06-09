package net.rarsmp.rarutils.nametag;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.PacketEventsAPI;
import com.google.common.util.concurrent.ThreadFactoryBuilder;
import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.nametag.config.ConfigDefaultsListener;
import net.rarsmp.rarutils.nametag.config.TextFormatter;
import net.rarsmp.rarutils.nametag.entity.NameTagEntityManager;
import net.rarsmp.rarutils.nametag.hook.NeznamyTABHook;
import net.rarsmp.rarutils.nametag.hook.SkinRestorerHook;
import net.rarsmp.rarutils.util.ConfigLoader;
import me.tofaa.entitylib.APIConfig;
import me.tofaa.entitylib.EntityLib;
import me.tofaa.entitylib.spigot.SpigotEntityLibPlatform;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.event.HandlerList;
import org.bukkit.permissions.Permission;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

public final class NameTagService implements net.rarsmp.rarutils.integration.NameTagHandle {

    public static final int TRANSPARENT = Color.fromARGB(0).asARGB();
    public static final char LEGACY_CHAR = (char) 167;

    private static @Nullable NameTagService instance;

    private final RarUtils plugin;
    private final HashMap<String, ConfigurationSection> groups = new HashMap<>();
    private FileConfiguration config;
    private @Nullable Executor executor;
    private @NotNull TextFormatter formatter = TextFormatter.LEGACY;
    private NameTagEntityManager entityManager;
    private EventsListener eventsListener;
    private SneakOcclusionTask sneakOcclusionTask;
    private OutgoingPacketListener packetListener;
    private @Nullable ConfigDefaultsListener defaultsListener;

    public NameTagService(RarUtils plugin) {
        this.plugin = plugin;
    }

    public static @NotNull NameTagService getInstance() {
        return Objects.requireNonNull(instance, "NameTagService has not initialized yet");
    }

    public void enable() {
        instance = this;
        if (Bukkit.getPluginManager().getPlugin("PacketEvents") == null) {
            plugin.getLogger().severe("PacketEvents is required for nametags. Install PacketEvents and restart.");
            return;
        }

        entityManager = new NameTagEntityManager();
        eventsListener = new EventsListener(this);
        packetListener = new OutgoingPacketListener(this);
        sneakOcclusionTask = new SneakOcclusionTask(this);

        reload();

        executor = Executors.newFixedThreadPool(
                config.getInt("options.threads", 2),
                new ThreadFactoryBuilder()
                        .setPriority(Thread.NORM_PRIORITY + 1)
                        .setNameFormat("RarUtils-NameTags")
                        .build()
        );

        SpigotEntityLibPlatform platform = new SpigotEntityLibPlatform(plugin);
        APIConfig settings = new APIConfig(PacketEvents.getAPI()).usePlatformLogger();
        EntityLib.init(platform, settings);

        PacketEventsAPI<?> packetEvents = PacketEvents.getAPI();
        packetEvents.getEventManager().registerListener(packetListener);

        NeznamyTABHook.inject(this);
        SkinRestorerHook.inject(this);

        Bukkit.getPluginManager().registerEvents(eventsListener, plugin);
        sneakOcclusionTask.start();
        Bukkit.getScheduler().runTaskLater(plugin, DependencyVersionChecker::checkPacketEventsVersion, 10L);
    }

    public void disable() {
        if (eventsListener != null) {
            HandlerList.unregisterAll(eventsListener);
        }
        if (defaultsListener != null) {
            HandlerList.unregisterAll(defaultsListener);
        }
        if (sneakOcclusionTask != null) {
            sneakOcclusionTask.stop();
        }
        if (packetListener != null && Bukkit.getPluginManager().getPlugin("PacketEvents") != null) {
            PacketEvents.getAPI().getEventManager().unregisterListener(packetListener);
        }
        if (entityManager != null) {
            for (var entity : entityManager.getAllEntities()) {
                entity.destroy();
            }
        }
        instance = null;
    }

    public void reload() {
        config = ConfigLoader.load(plugin, "utils/player/nametags.yml");

        ConfigurationSection defaults = config.getConfigurationSection("defaults");
        if (defaults != null && defaults.getBoolean("enabled")) {
            plugin.getLogger().info("Using nametag defaults from config.");
            if (defaultsListener != null) {
                HandlerList.unregisterAll(defaultsListener);
            }
            defaultsListener = new ConfigDefaultsListener(this);
            Bukkit.getPluginManager().registerEvents(defaultsListener, plugin);
        }

        String textFormatterIdentifier = config.getString("formatter", "legacy");
        formatter = TextFormatter.getById(textFormatterIdentifier).orElse(TextFormatter.LEGACY);
        plugin.getLogger().info("Using " + formatter.name() + " as nametag formatter.");

        for (String permissionNode : groups.keySet()) {
            Bukkit.getPluginManager().removePermission(permissionNode);
        }
        groups.clear();

        ConfigurationSection groupSection = config.getConfigurationSection("groups");
        if (groupSection != null) {
            for (String key : groupSection.getKeys(false)) {
                String permissionNode = "rarutils.nametags.groups." + key;
                ConfigurationSection sub = groupSection.getConfigurationSection(key);
                if (sub == null) {
                    continue;
                }
                groups.put(permissionNode, sub);
                Bukkit.getPluginManager().addPermission(new Permission(permissionNode));
            }
        }
    }

    public @NotNull RarUtils getPlugin() {
        return plugin;
    }

    public FileConfiguration getConfig() {
        return config;
    }

    public Executor getExecutor() {
        if (executor == null) {
            throw new IllegalStateException("NameTagService executor is not ready yet.");
        }
        return executor;
    }

    public @NotNull NameTagEntityManager getEntityManager() {
        return entityManager;
    }

    public HashMap<String, ConfigurationSection> getGroups() {
        return groups;
    }

    public @NotNull TextFormatter getFormatter() {
        return formatter;
    }
}
