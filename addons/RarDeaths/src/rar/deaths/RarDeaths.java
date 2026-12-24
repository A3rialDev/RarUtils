package rar.deaths;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.plugin.java.JavaPlugin;

/** Death messages: a red skull, a grey arrow, red names, white words. */
public final class RarDeaths extends JavaPlugin implements Listener {
    private static final TextColor RED = TextColor.color(0xFF1F5A);

    @Override
    public void onEnable() {
        getServer().getPluginManager().registerEvents(this, this);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onDeath(PlayerDeathEvent event) {
        Component vanilla = event.deathMessage();
        if (vanilla == null) return; // hidden by another plugin, leave it hidden

        Player victim = event.getPlayer();
        Component line = Component.text("\u2620 ", RED)
                .append(Component.text("\u27a0 ", NamedTextColor.DARK_GRAY))
                .append(Component.text(victim.getName() + " ", RED));

        Entity killer = victim.getKiller() != null ? victim.getKiller() : event.getDamageSource().getCausingEntity();
        if (killer instanceof LivingEntity living && living != victim) {
            line = line.append(Component.text("was killed by ", NamedTextColor.WHITE))
                    .append(Component.text(name(living), RED));
        } else {
            // falling, lava and so on: keep Minecraft's own wording without the name in front
            String text = PlainTextComponentSerializer.plainText().serialize(vanilla);
            if (text.startsWith(victim.getName() + " ")) text = text.substring(victim.getName().length() + 1);
            line = line.append(Component.text(text, NamedTextColor.WHITE));
        }
        event.deathMessage(line.append(Component.text(".", NamedTextColor.WHITE)));
    }

    private static String name(LivingEntity entity) {
        if (entity instanceof Player player) return player.getName();
        Component custom = entity.customName();
        if (custom != null) return PlainTextComponentSerializer.plainText().serialize(custom);
        StringBuilder out = new StringBuilder();
        for (String word : entity.getType().getKey().getKey().split("_")) {
            if (!out.isEmpty()) out.append(' ');
            out.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
        }
        return out.toString();
    }
}
