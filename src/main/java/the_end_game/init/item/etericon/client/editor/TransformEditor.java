package the_end_game.init.item.etericon.client.editor;

import net.minecraft.client.gui.screens.Screen;
import the_end_game.init.item.etericon.book.BookEntry;
import the_end_game.init.item.etericon.book.ChapterLayout.Decoration;
import the_end_game.init.item.etericon.client.ClientEtericonData;
import the_end_game.init.item.etericon.client.EtericonScreen;
import the_end_game.init.item.etericon.network.editor.MapEditPayload.Action;

public final class TransformEditor {
    private final EtericonScreen screen;
    private EntrySelection.Group target;
    private String version;
    private boolean rotate;
    private float x, y;

    public TransformEditor(EtericonScreen screen) { this.screen = screen; }

    void open(EntrySelection.Group group, boolean angle) {
        var catalog = ClientEtericonData.catalog();
        if (group.entries().isEmpty()) {
            var object = catalog.chapter(group.chapter()).layout().objects().stream()
                    .filter(o -> group.objects().contains(o.id())).findFirst().orElse(null);
            if (object == null) return;
            x = object.x();
            y = object.y();
        } else {
            var entry = catalog.entry(group.entries().getFirst());
            if (entry == null) return;
            x = entry.x();
            y = entry.y();
        }
        version = ClientEtericonData.version();
        target = group;
        rotate = angle;
    }

    boolean active() {
        return target != null && target.chapter().equals(screen.chapterId()) && version.equals(ClientEtericonData.version());
    }

    void close() { target = null; }

    private int value() {
        var map = screen.mapScene();
        double dx = map.mapCoordX(screen.editorMouseX()) - x;
        double dy = map.mapCoordY(screen.editorMouseY()) - y;
        int step = Screen.hasControlDown() ? (rotate ? 15 : 4) : 1;
        if (rotate) return Math.floorMod((int) Math.round(Math.toDegrees(Math.atan2(dy, dx)) / step) * step, 360);
        int size = (int) Math.round(2 * Math.max(Math.abs(dx), Math.abs(dy)) / step) * step;
        return target.entries().isEmpty() ? Math.clamp(size, 4, 256) : Math.clamp(size, 12, 72);
    }

    public int size(BookEntry entry) {
        return active() && target.entries().contains(entry.id()) ? value() : entry.appearance().size();
    }

    public Decoration preview(Decoration object) {
        if (!active() || !target.objects().contains(object.id())) return object;
        return rotate ? object.transform(0, value() - object.rotation()) : object.transform(value() - object.size(), 0);
    }

    String label() { return value() + (rotate ? "°" : " px"); }

    void click(int button) {
        if (button == 0 && active() && screen.mapScene().inMapView(screen.editorMouseX(), screen.editorMouseY()))
            target.send(rotate ? Action.SET_ANGLE : Action.SET_SIZE, null, value(), 0);
        close();
    }
}
