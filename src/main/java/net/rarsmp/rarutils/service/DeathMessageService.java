package net.rarsmp.rarutils.service;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import net.rarsmp.rarutils.RarUtils;
import net.rarsmp.rarutils.util.TextUtil;
import org.bukkit.Material;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.inventory.ItemStack;

public final class DeathMessageService {

    private final RarUtils plugin;

    public DeathMessageService(RarUtils plugin) {
        this.plugin = plugin;
    }

    public FileConfiguration config() {
        return plugin.getDeathMessagesConfig();
    }

    public boolean isEnabled() {
        return config().getBoolean("enabled", true);
    }

    public double nearbyRadius() {
        return config().getDouble("nearby-radius", 48.0);
    }

    public Component buildMessage(PlayerDeathEvent event) {
        Player player = event.getEntity();
        FileConfiguration config = config();

        String playerName = player.getName();
        CauseDetails details = resolveCause(event, player);
        String template = details.natural()
                ? config.getString("death-message-natural",
                        "{prefix} &#E11B34{player} &#E11B34{cause}")
                : config.getString("death-message",
                        "{prefix} &#E11B34{player} &#A0A0A0was defeated by &#69FF47{cause}");
        String prefix = TextUtil.normalizePrefix(config.getString("prefix", "&#E11B34&lDEATH &#888888▶ &#E11B34☠"));

        String formatted = template
                .replace("{prefix}", prefix)
                .replace("{player}", playerName)
                .replace("{cause}", details.causeText());

        Component message = TextUtil.parse(formatted);
        if (details.item() != null && details.item().getType() != Material.AIR) {
            String itemPrefix = config.getString("item-prefix", " &#A0A0A0using ");
            message = message.append(TextUtil.parse(itemPrefix)).append(details.item().displayName());
        }
        return message;
    }

    private CauseDetails resolveCause(PlayerDeathEvent event, Player player) {
        Player killer = player.getKiller();
        if (killer != null) {
            ItemStack weapon = killer.getInventory().getItemInMainHand();
            return new CauseDetails(killer.getName(), shouldShowItem(weapon) ? weapon : null, false);
        }

        Entity causing = event.getDamageSource().getCausingEntity();
        if (causing instanceof LivingEntity living && !(causing instanceof Player)) {
            String name = living.customName() != null
                    ? PlainTextComponentSerializer.plainText().serialize(living.customName())
                    : formatEntityName(living);
            return new CauseDetails(name, null, false);
        }

        if (causing instanceof Player other) {
            ItemStack weapon = other.getInventory().getItemInMainHand();
            return new CauseDetails(other.getName(), shouldShowItem(weapon) ? weapon : null, false);
        }

        Entity direct = event.getDamageSource().getDirectEntity();
        if (direct instanceof Projectile projectile && projectile.getShooter() instanceof LivingEntity shooter) {
            if (shooter instanceof Player shooterPlayer) {
                ItemStack weapon = shooterPlayer.getInventory().getItemInMainHand();
                return new CauseDetails(shooterPlayer.getName(), shouldShowItem(weapon) ? weapon : null, false);
            }
            String name = shooter.customName() != null
                    ? PlainTextComponentSerializer.plainText().serialize(shooter.customName())
                    : formatEntityName(shooter);
            return new CauseDetails(name, null, false);
        }

        Component vanilla = event.deathMessage();
        if (vanilla != null) {
            String plain = PlainTextComponentSerializer.plainText().serialize(vanilla);
            String playerName = player.getName();
            if (plain.startsWith(playerName)) {
                plain = plain.substring(playerName.length()).trim();
            }
            if (plain.startsWith("was ")) {
                plain = plain.substring(4).trim();
            }
            if (!plain.isBlank()) {
                return new CauseDetails(plain, null, true);
            }
        }

        return new CauseDetails("died of unknown causes", null, true);
    }

    private boolean shouldShowItem(ItemStack item) {
        if (item == null || item.getType() == Material.AIR) {
            return false;
        }
        return item.hasItemMeta() && item.getItemMeta().hasDisplayName();
    }

    private String formatEntityName(LivingEntity entity) {
        return entity.getType().name().toLowerCase().replace('_', ' ');
    }

    private record CauseDetails(String causeText, ItemStack item, boolean natural) {
    }
}
