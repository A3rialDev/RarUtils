package net.rarsmp.rarutils.security;

import org.bukkit.entity.Player;
import org.bukkit.map.MapCanvas;
import org.bukkit.map.MapCursor;
import org.bukkit.map.MapCursorCollection;
import org.bukkit.map.MapRenderer;
import org.bukkit.map.MapView;

import java.util.ArrayList;
import java.util.List;

/**
 * Strips structure POI markers from explorer/cartography maps after the vanilla renderer runs.
 */
final class AntiSeedCrackMapRenderer extends MapRenderer {

    private final AntiSeedCrackService service;

    AntiSeedCrackMapRenderer(AntiSeedCrackService service) {
        super(false);
        this.service = service;
    }

    @Override
    public void render(MapView map, MapCanvas canvas, Player player) {
        if (!service.stripMapStructureMarkers()) {
            return;
        }
        MapCursorCollection cursors = canvas.getCursors();
        if (cursors == null || cursors.size() == 0) {
            return;
        }
        List<MapCursor> remove = new ArrayList<>();
        for (int i = 0; i < cursors.size(); i++) {
            MapCursor cursor = cursors.getCursor(i);
            if (cursor != null && service.isStructureMapMarker(cursor.getType())) {
                remove.add(cursor);
            }
        }
        for (MapCursor cursor : remove) {
            cursors.removeCursor(cursor);
        }
    }
}
