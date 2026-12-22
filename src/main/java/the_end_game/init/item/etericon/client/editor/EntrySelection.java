package the_end_game.init.item.etericon.client.editor;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.PacketDistributor;
import the_end_game.init.item.etericon.book.BookEntry;
import the_end_game.init.item.etericon.client.ClientEtericonData;
import the_end_game.init.item.etericon.client.EtericonScreen;
import the_end_game.init.item.etericon.client.scene.map.MapScene;
import the_end_game.init.item.etericon.network.editor.MoveEntriesPayload;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

public final class EntrySelection {
    private final Set<ResourceLocation> selected = new LinkedHashSet<>();
    private final MapScene map;
    private ResourceLocation chapter;
    private ResourceLocation anchor;
    private String version;
    private boolean pressed, moved, toggle;
    private int startX, startY, endX, endY, dx, dy;

    public EntrySelection(MapScene map) { this.map = map; }

    public void sync(ResourceLocation current, boolean editing) {
        if (!editing || !Objects.equals(chapter, current)) {
            clear();
            chapter = current;
        } else if (pressed && !Objects.equals(version, ClientEtericonData.version())) clear();
        selected.removeIf(id -> ClientEtericonData.catalog().entry(id) == null);
    }

    public void clear() {
        selected.clear();
        pressed = false;
        dx = dy = 0;
    }

    public boolean press(int x, int y) {
        if (chapter == null || !map.inMapView(x, y) || map.overlayHovered()) return false;
        var entry = map.entryAt(x, y);
        boolean ctrl = Screen.hasControlDown();
        if (!ctrl && (entry == null || !selected.contains(entry.id()))) {
            clear();
            return false;
        }
        version = ClientEtericonData.version();
        startX = endX = x;
        startY = endY = y;
        pressed = true;
        moved = false;
        anchor = entry == null ? null : entry.id();
        toggle = ctrl && anchor != null && selected.contains(anchor);
        if (anchor != null) selected.add(anchor);
        return true;
    }

    public boolean dragging() { return pressed; }

    public boolean drag(int x, int y) {
        if (!pressed) return false;
        endX = Math.clamp(x, map.mapViewX(), map.mapViewX() + map.mapViewWidth());
        endY = Math.clamp(y, map.mapViewY(), map.mapViewY() + map.mapViewHeight());
        moved |= Math.abs(endX - startX) + Math.abs(endY - startY) >= 2;
        if (moved && anchor != null) {
            var entry = ClientEtericonData.catalog().entry(anchor);
            if (entry == null) { clear(); return true; }
            dx = offset(entry.x(), endX - startX);
            dy = offset(entry.y(), endY - startY);
        }
        return true;
    }

    private int offset(float origin, int change) {
        double delta = change / map.zoom();
        return Screen.hasShiftDown() ? Math.round((float) (Math.round((origin + delta) / 16) * 16 - origin)) : (int) Math.round(delta);
    }

    public boolean release() {
        if (!pressed) return false;
        if (anchor == null) {
            if (!moved) selected.clear();
            else for (var entry : ClientEtericonData.catalog().entriesFor(chapter)) {
                if (inside(entry)) selected.add(entry.id());
            }
        } else if (moved && (dx != 0 || dy != 0)) {
            PacketDistributor.sendToServer(new MoveEntriesPayload(version, List.copyOf(selected), dx, dy));
        } else if (toggle && !moved) selected.remove(anchor);
        pressed = false;
        dx = dy = 0;
        return true;
    }

    private boolean inside(BookEntry entry) {
        int x = (int) map.mapX(entry.x()), y = (int) map.mapY(entry.y());
        return x >= Math.min(startX, endX) && x <= Math.max(startX, endX)
                && y >= Math.min(startY, endY) && y <= Math.max(startY, endY);
    }

    public boolean highlighted(BookEntry entry) {
        return selected.contains(entry.id()) || pressed && anchor == null && moved && inside(entry);
    }

    public double x(BookEntry entry) { return map.mapX(entry.x() + (selected.contains(entry.id()) ? dx : 0)); }
    public double y(BookEntry entry) { return map.mapY(entry.y() + (selected.contains(entry.id()) ? dy : 0)); }

    public void draw(GuiGraphics graphics, EtericonScreen screen) {
        if (!pressed || anchor != null || !moved) return;
        graphics.fill(startX, startY, endX, endY, 0x3035ACCC);
        screen.drawBorder(graphics, Math.min(startX, endX), Math.min(startY, endY),
                Math.abs(endX - startX) + 1, Math.abs(endY - startY) + 1, 0xFF23839B);
    }
}
