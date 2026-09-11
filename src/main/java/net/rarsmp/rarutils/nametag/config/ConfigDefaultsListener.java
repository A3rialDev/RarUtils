package net.rarsmp.rarutils.nametag.config;

import net.rarsmp.rarutils.nametag.NameTagService;
import net.rarsmp.rarutils.nametag.entity.NameTagEntity;
import net.rarsmp.rarutils.nametag.entity.trait.RefreshTrait;
import net.rarsmp.rarutils.nametag.entity.trait.SneakTrait;
import net.rarsmp.rarutils.nametag.event.NameTagEntityCreateEvent;
import me.tofaa.entitylib.meta.display.AbstractDisplayMeta;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Map;

public class ConfigDefaultsListener implements Listener {
    private final @NotNull NameTagService plugin;

    public ConfigDefaultsListener(@NotNull NameTagService plugin) {
        this.plugin = plugin;

        NameTagService.getInstance()
            .getEntityManager()
            .setDefaultProvider(((entity, meta) -> {
                meta.setUseDefaultBackground(false);
                meta.setTransformationInterpolationDuration(5);
                meta.setPositionRotationInterpolationDuration(5);
                TextDisplayMetaConfiguration.applyMeta(defaultSection(), meta);
            }));
    }

    private ConfigurationSection defaultSection() {
        return plugin.getConfig().getConfigurationSection("defaults");
    }

    @EventHandler
    public void onCreate(@NotNull NameTagEntityCreateEvent event) {
        if (!(event.getNameTag().getBukkitEntity() instanceof Player player)) return;

        // By default, we shouldn't notify until we have finished processing.
        event.getNameTag()
            .getPassenger()
            .getEntityMeta()
            .setNotifyAboutChanges(false);

        long refreshMillis = plugin.getConfig().getLong("defaults.refresh-every", 50);

        if (refreshMillis == 0L) {
            return;
        }

        registerDefaultRefreshListener(event.getNameTag(), refreshMillis);
    }

    public void refreshNameTag(@NotNull NameTagEntity tag) {
        if (!(tag.getBukkitEntity() instanceof Player player) || !player.isOnline()) {
            return;
        }
        applyRefresh(tag, player, plugin.getConfig().getLong("defaults.refresh-every", 50));
    }

    public void registerDefaultRefreshListener(@NotNull NameTagEntity tag, long refreshMillis) {
        Player player = (Player) tag.getBukkitEntity();

        tag.getTraits().getOrAddTrait(RefreshTrait.class, () ->
            RefreshTrait.ofMillis(
                plugin.getPlugin(),
                refreshMillis,
                (entity) -> {
                    if (entity.getBukkitEntity() instanceof Player owner && !owner.isOnline()) {
                        entity.destroy();
                        plugin.getEntityManager().removeEntity(owner);
                        return;
                    }
                    if (entity.getBukkitEntity() instanceof Player owner) {
                        applyRefresh(entity, owner, refreshMillis);
                    }
                }
            )
        );
    }

    private void applyRefresh(@NotNull NameTagEntity entity, @NotNull Player player, long refreshMillis) {
        if (entity.isPassengerHidden()) {
            return;
        }
        TextDisplayMetaConfiguration.applyMeta(defaultSection(), entity.getMeta());
        TextDisplayMetaConfiguration.applyTextMeta(defaultSection(), entity.getMeta(), player);

        List<Map.Entry<String, ConfigurationSection>> groups = plugin.getGroups()
            .entrySet()
            .stream()
            .filter((e) -> player.hasPermission(e.getKey()))
            .sorted(GroupPriorityComparator.get())
            .toList();

        long recentRefreshEvery = plugin.getConfig().getLong("defaults.refresh-every", 50);
        if (!groups.isEmpty()) {
            Map.Entry<String, ConfigurationSection> highest = groups.getLast();

            TextDisplayMetaConfiguration.applyMeta(highest.getValue(), entity.getMeta());
            TextDisplayMetaConfiguration.applyTextMeta(highest.getValue(), entity.getMeta(), player);

            long groupRefresh = highest.getValue().getLong("refresh-every", -1);
            if (groupRefresh > 0) {
                recentRefreshEvery = groupRefresh;
            }
        }

        if (recentRefreshEvery != refreshMillis) {
            entity.getTraits().removeTrait(RefreshTrait.class);
            registerDefaultRefreshListener(entity, recentRefreshEvery);
        }

        if (entity.getMeta().getBillboardConstraints() == AbstractDisplayMeta.BillboardConstraints.CENTER) {
            entity.getPassenger().rotateHead(0f, 90f);
        }

        entity.getTraits()
            .getTrait(SneakTrait.class)
            .ifPresent(SneakTrait::manuallyUpdateSneakingOpacity);

        entity.updateVisibility();
        entity.getPassenger().refresh();
    }

}
