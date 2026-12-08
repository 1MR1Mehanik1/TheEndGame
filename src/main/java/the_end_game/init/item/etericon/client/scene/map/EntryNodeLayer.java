package the_end_game.init.item.etericon.client.scene.map;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphics;
import the_end_game.init.item.etericon.book.BookEntry;
import the_end_game.init.item.etericon.book.BookProgress;
import the_end_game.init.item.etericon.book.EntryState;
import the_end_game.init.item.etericon.client.EtericonAtlas;
import the_end_game.init.item.etericon.client.EtericonLayout;
import the_end_game.init.item.etericon.client.EtericonScreen;

import java.util.List;
import java.util.function.Predicate;

public final class EntryNodeLayer {
    private final EtericonScreen screen;
    private final MapScene map;

    public EntryNodeLayer(EtericonScreen screen, MapScene map) {
        this.screen = screen;
        this.map = map;
    }

    public void draw(GuiGraphics graphics, List<BookEntry> entries, BookProgress progress, boolean searchActive, boolean editorMode, Predicate<BookEntry> searchMatch) {
        int viewX = this.map.mapViewX();
        int viewY = this.map.mapViewY();
        int viewWidth = this.map.mapViewWidth();
        int viewHeight = this.map.mapViewHeight();
        int contentBottom = viewY + viewHeight;
        boolean mouseInMap = !this.screen.overlayBase() && !this.map.overlayHovered()
                && this.screen.isInside(this.screen.sceneMouseX(), this.screen.sceneMouseY(), viewX, viewY, viewWidth, viewHeight);
        int box = this.map.nodeBoxSize();
        // Предмет внутри значка рисуется в натуральном разрешении и масштабируется трансформом
        // вместе с картой: при любом зуме он занимает одну и ту же долю значка и кажется
        // «приклеенным» к карте, а не отдельной иконкой поверх неё.
        float zoom = (float) this.map.zoom();
        for (BookEntry entry : entries) {
            int centerX = (int) this.map.mapX(entry.x());
            int centerY = (int) this.map.mapY(entry.y());
            int left = centerX - box / 2;
            int top = centerY - box / 2;
            int nativeWidth = Math.max(1, Math.min(entry.icon().width(), EtericonLayout.NODE_ICON_MAX));
            int nativeHeight = Math.max(1, Math.min(entry.icon().height(), EtericonLayout.NODE_ICON_MAX));
            boolean mouseInNode = mouseInMap && this.screen.isInside(this.screen.sceneMouseX(), this.screen.sceneMouseY(), left, top, box, box);
            EntryState state = editorMode ? EntryState.OPENED : progress.stateOf(entry);
            boolean grow = mouseInNode && (state == EntryState.AVAILABLE || state == EntryState.OPENED);
            boolean matches = !searchActive || searchMatch.test(entry);
            if (mouseInNode) { this.screen.setHoveredEntry(entry); }
            int drawLeft = left;
            int drawTop = top;
            int drawSize = box;
            if (grow) {
                drawLeft = left - 1;
                drawTop = top - 1;
                drawSize = box + 2;
            }
            boolean dimNode = !editorMode && (state == EntryState.LOCKED || !matches);
            if (dimNode) { RenderSystem.setShaderColor(0.35F, 0.35F, 0.35F, 1.0F); }
            EtericonAtlas.drawNode(graphics, entry.shape(), state, drawLeft, drawTop, drawSize, drawSize);
            this.drawEntryIcon(graphics, entry, left + box / 2.0F, top + box / 2.0F, nativeWidth, nativeHeight, zoom, box);
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
            if (!this.screen.editorMenuOpen() && !this.screen.overlayBase() && centerY <= contentBottom && this.screen.isInside(centerX, centerY, viewX, viewY, viewWidth, viewHeight)) {
                this.screen.addClickable(left, top, box, box, () -> this.screen.requestEntry(entry.id()));
            }
        }
    }

    // Предмет масштабируется тем же зумом, что и карта: дробный масштаб через позу убирает
    // дискретные скачки округления, поэтому значок растёт и уменьшается ровно вместе с полем.
    private void drawEntryIcon(GuiGraphics graphics, BookEntry entry, float centerX, float centerY, int nativeWidth, int nativeHeight, float zoom, int box) {
        float fit = (box - 2) / (float) Math.max(nativeWidth, nativeHeight);
        float scale = Math.max(0.2F, Math.min(zoom, fit));
        graphics.pose().pushPose();
        graphics.pose().translate(centerX - nativeWidth * scale / 2.0F, centerY - nativeHeight * scale / 2.0F, 0.0F);
        graphics.pose().scale(scale, scale, 1.0F);
        EtericonAtlas.drawIcon(graphics, entry.icon(), 0, 0, nativeWidth, nativeHeight);
        graphics.pose().popPose();
    }
}
