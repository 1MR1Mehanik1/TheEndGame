package the_end_game.init.item.etericon.client.editor;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;
import the_end_game.init.item.etericon.book.BookEntry;
import the_end_game.init.item.etericon.book.EntryAppearance.Curve;
import the_end_game.init.item.etericon.book.EntryState;
import the_end_game.init.item.etericon.client.ClientEtericonData;
import the_end_game.init.item.etericon.client.EtericonScreen;
import the_end_game.init.item.etericon.client.scene.map.render.CurveRenderer;
import the_end_game.init.item.etericon.network.editor.EditorEntryActionPayload;

final class CurveEditor {
    private final EtericonScreen screen;
    private BookEntry parent, child;
    private int ax, ay;
    private boolean second;

    CurveEditor(EtericonScreen screen) { this.screen = screen; }
    boolean active() { return child != null; }
    void close() { child = parent = null; }

    void open(BookEntry entry, BookEntry source) {
        child = entry;
        parent = source;
        second = false;
    }

    private Curve preview() {
        var map = screen.mapScene();
        double x = map.mapCoordX(screen.editorMouseX());
        double y = map.mapCoordY(screen.editorMouseY());
        return new Curve(second ? ax : (int) Math.round(x - parent.x()), second ? ay : (int) Math.round(y - parent.y()),
                (int) Math.round(x - child.x()), (int) Math.round(y - child.y()));
    }

    void click(int button) {
        if (button != 0 || !screen.mapScene().inMapView(screen.editorMouseX(), screen.editorMouseY())) { close(); return; }
        var curve = preview();
        if (!second) {
            ax = curve.ax();
            ay = curve.ay();
            second = true;
            return;
        }
        String request = "curve " + parent.id() + " " + ax + " " + ay + " " + curve.bx() + " " + curve.by();
        PacketDistributor.sendToServer(new EditorEntryActionPayload(EditorEntryActionPayload.CONFIGURE, child.id().toString(), request));
        close();
    }

    void draw(GuiGraphics g) {
        var catalog = ClientEtericonData.catalog();
        if (catalog.entry(child.id()) != child || catalog.entry(parent.id()) != parent || !child.chapter().equals(screen.chapterId())) {
            close();
            return;
        }
        var map = screen.mapScene();
        var c = preview();
        int x = map.mapViewX(), y = map.mapViewY();
        screen.enableScissor(g, x, y, map.mapViewWidth(), map.mapViewHeight());
        CurveRenderer.draw(g, map.mapX(parent.x()), map.mapY(parent.y()), map.mapX(child.x()), map.mapY(child.y()),
                0, map.zoom(), 0, c, EntryState.LOCKED, EntryState.LOCKED, true, false);
        if (second) {
            int px = (int) map.mapX(parent.x() + ax), py = (int) map.mapY(parent.y() + ay);
            g.fill(px - 2, py - 2, px + 2, py + 2, EditorTheme.ACCENT);
        }
        screen.disableScissor(g);
        var hint = Component.translatable("gui.the_end_game.etericon.editor.menu.curve_" + (second ? "end" : "start"));
        g.fill(x, y, x + map.mapViewWidth(), y + 12, EditorTheme.TOOLTIP);
        screen.drawCentered(g, hint, x + map.mapViewWidth() / 2, y + 3, 0.6F, EditorTheme.TEXT);
    }
}
