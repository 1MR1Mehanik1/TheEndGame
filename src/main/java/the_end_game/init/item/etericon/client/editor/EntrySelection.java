package the_end_game.init.item.etericon.client.editor;

import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.PacketDistributor;
import the_end_game.init.item.etericon.book.BookEntry;
import the_end_game.init.item.etericon.book.ChapterLayout.Decoration;
import the_end_game.init.item.etericon.client.ClientEtericonData;
import the_end_game.init.item.etericon.client.EtericonScreen;
import the_end_game.init.item.etericon.client.scene.map.MapScene;
import the_end_game.init.item.etericon.network.editor.MapEditPayload;
import the_end_game.init.item.etericon.network.editor.MapEditPayload.Action;

import java.util.*;

public final class EntrySelection {
    public record Group(ResourceLocation chapter, List<ResourceLocation> entries, List<UUID> objects) {
        public void send(Action action, ResourceLocation target, int x, int y) {
            PacketDistributor.sendToServer(new MapEditPayload(ClientEtericonData.version(), action, chapter, entries, objects, target, x, y));
        }
    }

    private record PendingMove(Set<ResourceLocation> entries, Set<UUID> objects, int dx, int dy,
                               String version, long expires) {
        boolean active() {
            return version.equals(ClientEtericonData.version()) && Util.getMillis() < expires;
        }
    }

    private PendingMove pending;
    private final Set<ResourceLocation> selected = new LinkedHashSet<>();
    private final Set<UUID> objects = new LinkedHashSet<>();
    private final MapScene map;
    private ResourceLocation chapter;
    private BookEntry anchor;
    private Decoration decoration;
    private String version;
    private boolean pressed, moved, toggle;
    private int startX, startY, endX, endY, dx, dy;

    public EntrySelection(MapScene map) { this.map = map; }

    public Group group() { return new Group(chapter, List.copyOf(selected), List.copyOf(objects)); }
    public int count() { return selected.size() + objects.size(); }
    public boolean contains(ResourceLocation id) { return selected.contains(id); }
    public boolean contains(UUID id) { return objects.contains(id); }
    public boolean hasEntries() { return !selected.isEmpty(); }
    public boolean dragging() { return pressed; }

    public void sync(ResourceLocation current, boolean editing) {
        if (!editing || !Objects.equals(chapter, current)) {
            clear();
            pending = null;
            chapter = current;
        }
        if (pending != null && !pending.active()) {
            pending = null;
        }
        if (!Objects.equals(version, ClientEtericonData.version())) {
            if (pressed) clear();
            version = ClientEtericonData.version();
            var catalog = ClientEtericonData.catalog();
            selected.removeIf(id -> catalog.entry(id) == null);
            var active = catalog.chapter(current);
            if (active != null) objects.retainAll(active.layout().objects().stream().map(Decoration::id).toList());
        }
    }

    public void clear() {
        selected.clear();
        objects.clear();
        pressed = false;
        dx = dy = 0;
    }

    public void all() {
        clear();
        var catalog = ClientEtericonData.catalog();
        catalog.entriesFor(chapter).forEach(entry -> selected.add(entry.id()));
        catalog.chapter(chapter).layout().objects().forEach(o -> objects.add(o.id()));
    }

    public boolean press(int x, int y) { return press(x, y, false); }

    public boolean press(int x, int y, boolean middle) {
        if (chapter == null || !map.inMapView(x, y) || map.overlayHovered()) return false;
        if (pending != null && pending.active()) {
            var entry = map.entryAt(x, y);
            var object = entry == null ? map.objectAt(x, y) : null;
            if ((entry != null && awaiting(entry)) || (object != null && awaiting(object))) return true;
        }
        anchor = map.entryAt(x, y);
        decoration = anchor == null ? map.objectAt(x, y) : null;
        boolean ctrl = Screen.hasControlDown();
        boolean included = anchor != null ? selected.contains(anchor.id()) : decoration != null && objects.contains(decoration.id());
        if (!ctrl && !included) {
            clear();
            if (!middle || marquee()) return false;
        }
        map.unfocusSearch();
        version = ClientEtericonData.version();
        startX = endX = x;
        startY = endY = y;
        pressed = true;
        moved = false;
        toggle = ctrl && included && !middle;
        if (anchor != null) selected.add(anchor.id());
        if (decoration != null) objects.add(decoration.id());
        return true;
    }

    private boolean marquee() { return anchor == null && decoration == null; }

    public boolean drag(int x, int y) {
        if (!pressed) return false;
        endX = Math.clamp(x, map.mapViewX(), map.mapViewX() + map.mapViewWidth());
        endY = Math.clamp(y, map.mapViewY(), map.mapViewY() + map.mapViewHeight());
        moved |= Math.abs(endX - startX) + Math.abs(endY - startY) >= 2;
        if (moved && !marquee()) {
            dx = offset(anchor == null ? decoration.x() : anchor.x(), endX - startX);
            dy = offset(anchor == null ? decoration.y() : anchor.y(), endY - startY);
        }
        return true;
    }

    private int offset(float origin, int change) {
        double delta = change / map.zoom();
        return Math.round(map.snap(origin + delta) - origin);
    }

    public boolean release() {
        if (!pressed) return false;
        if (marquee()) {
            if (!moved) clear();
            else {
                var catalog = ClientEtericonData.catalog();
                for (var entry : catalog.entriesFor(chapter)) if (inside(entry.x(), entry.y())) selected.add(entry.id());
                for (var o : catalog.chapter(chapter).layout().objects()) if (inside(o.x(), o.y())) objects.add(o.id());
            }
        } else if (moved && (dx != 0 || dy != 0)) {
            if (Objects.equals(version, ClientEtericonData.version())) {
                group().send(Action.MOVE, null, dx, dy);
                pending = new PendingMove(Set.copyOf(selected), Set.copyOf(objects), dx, dy, version, Util.getMillis() + 5000);
            }
        } else if (toggle && !moved) {
            if (anchor != null) selected.remove(anchor.id());
            else objects.remove(decoration.id());
        }
        pressed = false;
        dx = dy = 0;
        return true;
    }

    private boolean inside(float ox, float oy) {
        int x = (int) map.mapX(ox), y = (int) map.mapY(oy);
        return x >= Math.min(startX, endX) && x <= Math.max(startX, endX)
                && y >= Math.min(startY, endY) && y <= Math.max(startY, endY);
    }

    public boolean highlighted(BookEntry entry) {
        return selected.contains(entry.id()) || pressed && marquee() && moved && inside(entry.x(), entry.y());
    }

    public boolean highlighted(Decoration object) {
        return objects.contains(object.id()) || pressed && marquee() && moved && inside(object.x(), object.y());
    }

    private boolean awaiting(Decoration object) { return pending != null && pending.objects().contains(object.id()); }
    private boolean awaiting(BookEntry entry) { return pending != null && pending.entries().contains(entry.id()); }

    public double x(Decoration object) {
        return map.mapX(object.x() + (awaiting(object) ? pending.dx() : objects.contains(object.id()) ? dx : 0));
    }

    public double y(Decoration object) {
        return map.mapY(object.y() + (awaiting(object) ? pending.dy() : objects.contains(object.id()) ? dy : 0));
    }

    public double x(BookEntry entry) {
        return map.mapX(entry.x() + (awaiting(entry) ? pending.dx() : selected.contains(entry.id()) ? dx : 0));
    }

    public double y(BookEntry entry) {
        return map.mapY(entry.y() + (awaiting(entry) ? pending.dy() : selected.contains(entry.id()) ? dy : 0));
    }

    public void draw(GuiGraphics graphics, EtericonScreen screen) {
        if (!pressed || !marquee() || !moved) return;
        graphics.fill(startX, startY, endX, endY, 0x3035ACCC);
        screen.drawBorder(graphics, Math.min(startX, endX), Math.min(startY, endY),
                Math.abs(endX - startX) + 1, Math.abs(endY - startY) + 1, 0xFF23839B);
    }
}
