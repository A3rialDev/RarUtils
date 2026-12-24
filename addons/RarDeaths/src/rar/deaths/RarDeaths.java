package rar.deaths;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;

/** Death messages: a red skull, a grey arrow, red names, white words. */
public final class RarDeaths extends JavaPlugin implements Listener {
    private static final TextColor RED = TextColor.color(0xFF1F5A);

    @Override
    public void onEnable() {
        getServer().getPluginManager().registerEvents(this, this);
    }

    private static final int CONFIRM = 11, CANCEL = 15;

    /** Marks the /die confirmation menu. */
    private static final class Confirm implements InventoryHolder {
        private Inventory inventory;
        @Override public Inventory getInventory() { return inventory; }
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player) || player.isDead()) return true;
        Confirm confirm = new Confirm();
        confirm.inventory = getServer().createInventory(confirm, 27, Component.text("Do you want to die?"));
        confirm.inventory.setItem(CONFIRM, button(Material.LIME_STAINED_GLASS_PANE, "Confirm", NamedTextColor.GREEN, "Click to kill yourself"));
        confirm.inventory.setItem(CANCEL, button(Material.RED_STAINED_GLASS_PANE, "Cancel", NamedTextColor.RED, "Click to stay alive"));
        player.openInventory(confirm.inventory);
        return true;
    }

    private static ItemStack button(Material material, String name, NamedTextColor color, String hint) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(Component.text(name, color).decoration(TextDecoration.ITALIC, false));
        meta.lore(java.util.List.of(Component.text(hint, NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false)));
        item.setItemMeta(meta);
        return item;
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof Confirm)) return;
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)) return;
        int slot = event.getRawSlot();
        if (slot != CONFIRM && slot != CANCEL) return;
        // closing from inside the click is unsafe, so act on the next tick
        player.getScheduler().run(this, task -> {
            if (!(player.getOpenInventory().getTopInventory().getHolder() instanceof Confirm)) return;
            player.closeInventory();
            if (slot == CONFIRM) player.setHealth(0); // a recent attacker still gets the kill
        }, null);
    }

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof Confirm) event.setCancelled(true);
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
