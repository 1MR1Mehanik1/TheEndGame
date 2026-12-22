package the_end_game.init.item.etericon.client.scene.map.render;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphics;
import the_end_game.init.item.etericon.book.BookEntry;
import the_end_game.init.item.etericon.book.BookIcon;
import the_end_game.init.item.etericon.book.BookProgress;
import the_end_game.init.item.etericon.book.EntryState;
import the_end_game.init.item.etericon.client.EtericonScreen;
import the_end_game.init.item.etericon.client.render.EtericonAtlas;
import the_end_game.init.item.etericon.client.render.EtericonLayout;
import the_end_game.init.item.etericon.client.scene.map.MapScene;

import java.util.List;
import java.util.function.Predicate;

public final class EntryNodeLayer {
    private final EtericonScreen screen;
    private final MapScene map;

    public EntryNodeLayer(EtericonScreen screen, MapScene map) {
        this.screen = screen;
        this.map = map;
    }

    public void draw(GuiGraphics graphics, EntryItemRenderer items, List<BookEntry> entries, BookProgress progress, boolean searchActive, boolean editorMode, Predicate<BookEntry> searchMatch) {
        int viewX = this.map.mapViewX();
        int viewY = this.map.mapViewY();
        int viewWidth = this.map.mapViewWidth();
        int viewHeight = this.map.mapViewHeight();
        int contentBottom = viewY + viewHeight;
        boolean mouseInMap = !this.screen.editorMenuOpen() && !this.screen.overlayBase() && !this.map.overlayHovered()
                && this.screen.isInside(this.screen.sceneMouseX(), this.screen.sceneMouseY(), viewX, viewY, viewWidth, viewHeight);
        int box = this.map.nodeBoxSize();
        float zoom = (float) this.map.zoom();
        for (BookEntry entry : entries) {
            int centerX = (int) this.map.selection().x(entry);
            int centerY = (int) this.map.selection().y(entry);
            int left = centerX - box / 2;
            int top = centerY - box / 2;
            int nativeWidth = Math.max(1, Math.min(entry.icon().width(), EtericonLayout.NODE_ICON_MAX));
            int nativeHeight = Math.max(1, Math.min(entry.icon().height(), EtericonLayout.NODE_ICON_MAX));
            boolean mouseInNode = mouseInMap && this.screen.isInside(this.screen.sceneMouseX(), this.screen.sceneMouseY(), left, top, box, box);
            EntryState state = progress.stateOf(entry);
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
            int completed = progress.stageOf(entry);
            if (state == EntryState.AVAILABLE && entry.hasStages() && completed > 0) {
                EtericonAtlas.drawStageProgress(graphics, entry.shape(), entry.stageFill(), drawLeft, drawTop, drawSize, completed, entry.stages().size());
            } else {
                EtericonAtlas.drawNode(graphics, entry.shape(), state, drawLeft, drawTop, drawSize, drawSize);
            }
            if (editorMode && map.selection().highlighted(entry)) {
                RenderSystem.setShaderColor(1, 1, 1, 1);
                screen.drawBorder(graphics, drawLeft - 2, drawTop - 2, drawSize + 4, drawSize + 4, 0xFF178CA3);
                if (dimNode) RenderSystem.setShaderColor(0.35F, 0.35F, 0.35F, 1.0F);
            }
            float fit = (box - 2.0F) / Math.max(nativeWidth, nativeHeight);
            float scale = Math.max(0.2F, Math.min(zoom, fit));
            float x = left + box / 2.0F;
            float y = top + box / 2.0F;
            if (entry.icon() instanceof BookIcon.ItemIcon item) {
                if (left + box > viewX && left < viewX + viewWidth && top + box > viewY && top < contentBottom) {
                    items.add(item, x, y, nativeWidth * scale, nativeHeight * scale, dimNode);
                }
            } else {
                this.drawEntryIcon(graphics, entry, x, y, nativeWidth, nativeHeight, scale);
            }
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
            if (state != EntryState.LOCKED && !this.screen.editorMenuOpen() && !this.screen.overlayBase() && centerY <= contentBottom && this.screen.isInside(centerX, centerY, viewX, viewY, viewWidth, viewHeight)) {
                this.screen.addClickable(left, top, box, box, () -> this.screen.pressEntry(entry));
            }
        }
    }

    private void drawEntryIcon(GuiGraphics graphics, BookEntry entry, float centerX, float centerY, int nativeWidth, int nativeHeight, float scale) {
        graphics.pose().pushPose();
        graphics.pose().translate(centerX - nativeWidth * scale / 2.0F, centerY - nativeHeight * scale / 2.0F, 0.0F);
        graphics.pose().scale(scale, scale, 1.0F);
        EtericonAtlas.drawIcon(graphics, entry.icon(), 0, 0, nativeWidth, nativeHeight);
        graphics.pose().popPose();
    }
}
