package net.rarsmp.rarutils.spoof;

import net.luckperms.api.LuckPermsProvider;
import net.luckperms.api.model.group.Group;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import java.util.*;

final class RosterRanks {
    private static final String MEMBER_COLOR = "&#828282";

    private static Group group(String key) {
        try {
            return LuckPermsProvider.get().getGroupManager().getGroup(key);
        } catch (IllegalStateException | LinkageError unavailable) {
            return null;
        }
    }

    static String prefix(String key) {
        if ("default".equals(key) || "member".equals(key)) {
            return MEMBER_COLOR;
        }
        Group group = group(key);
        if (group == null) {
            return MEMBER_COLOR;
        }
        var meta = group.getCachedData().getMetaData();
        return formatPrefix(meta.getPrefix(), meta.getMetaValue("name-color"));
    }

    static String formatPrefix(String prefix, String color) {
        String badge = Objects.toString(prefix, "").stripTrailing();
        String nameColor = color != null && color.matches("[0-9a-fA-F]{6}") ? "&#" + color : "&f";
        return badge.isEmpty() ? nameColor : badge + " " + nameColor;
    }

    static int order(String key) {
        Group g = group(key);
        return g == null ? 0 : Math.max(0,g.getWeight().orElse(0));
    }

    // Use the same client ordering for actual players and cosmetic entries.
    // Restore prior list orders when the roster is cleared or the plugin stops.
    private final Map<UUID,Integer> prior = new HashMap<>();
    private final Map<UUID,Integer> applied = new HashMap<>();
    void refresh(boolean active) {
        for(Player p:Bukkit.getOnlinePlayers()){
            UUID id=p.getUniqueId();
            if(!active) {
                if(applied.containsKey(id) && p.getPlayerListOrder()==applied.get(id))
                    p.setPlayerListOrder(prior.get(id));
                continue;
            }
            try {
                var user=LuckPermsProvider.get().getUserManager().getUser(id);
                if(user==null) continue;
                int weight=order(user.getPrimaryGroup());
                prior.putIfAbsent(id,p.getPlayerListOrder());
                if(p.getPlayerListOrder()!=weight)p.setPlayerListOrder(weight);
                applied.put(id,weight);
            } catch (IllegalStateException | LinkageError unavailable) {
                return;
            }
        }
        if(!active){prior.clear();applied.clear();}
        else {
            prior.keySet().removeIf(id -> Bukkit.getPlayer(id)==null);
            applied.keySet().retainAll(prior.keySet());
        }
    }
}
