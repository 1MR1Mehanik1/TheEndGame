package the_end_game.init.item.etericon.client.scene.map.render;

import net.minecraft.client.gui.GuiGraphics;
import the_end_game.init.item.etericon.book.BookChapter;
import the_end_game.init.item.etericon.book.BookEntry;
import the_end_game.init.item.etericon.book.BookProgress;
import the_end_game.init.item.etericon.client.editor.EditorMenu;
import the_end_game.init.item.etericon.client.scene.map.MapScene;

import java.util.List;

public final class MapRenderLayers {
    private static final float NODE_Z = 2.0F;
    private static final float ENTRY_ITEM_Z = 24.0F;
    private static final float EDITOR_Z = 200.0F;

    private MapRenderLayers() {}

    public static void draw(MapScene scene, GuiGraphics graphics, BookChapter chapter,
                     List<MapScene.BookmarkPlacement> chapters, int pages) {
        scene.drawCover(graphics);
        scene.drawBookmarks(graphics, chapters);
        scene.drawTopTabs(graphics);
        scene.drawBottomTabs(graphics);
        scene.drawField(graphics, chapter);
        scene.drawControls(graphics, pages);
    }

    public static void drawContent(MapScene scene, GuiGraphics graphics, BookChapter chapter, List<BookEntry> entries,
                            BookProgress progress, boolean searching, boolean editing) {
        if (editing) { scene.drawEditorGrid(graphics); }
        scene.drawConnections(graphics, chapter, entries, progress, searching, editing);
        EntryItemRenderer items = new EntryItemRenderer();
        graphics.flush();
        graphics.pose().pushPose();
        try {
            graphics.pose().translate(0, 0, NODE_Z);
            scene.drawNodes(graphics, items, entries, progress, searching, editing);
            graphics.flush();
        } finally {
            graphics.pose().popPose();
        }
        items.draw(graphics, ENTRY_ITEM_Z);
    }

    public static void drawEditor(GuiGraphics graphics, EditorMenu editor) {
        graphics.flush();
        graphics.pose().pushPose();
        try {
            graphics.pose().translate(0, 0, EDITOR_Z);
            editor.draw(graphics);
            graphics.flush();
        } finally {
            graphics.pose().popPose();
        }
    }
}
