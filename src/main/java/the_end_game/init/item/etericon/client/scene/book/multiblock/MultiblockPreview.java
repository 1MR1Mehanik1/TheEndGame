package the_end_game.init.item.etericon.client.scene.book.multiblock;

import com.mojang.math.Axis;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.AABB;
import the_end_game.init.item.etericon.book.BookContent;
import the_end_game.init.item.etericon.client.EtericonScreen;
import the_end_game.init.item.etericon.client.render.EtericonAtlas;
import the_end_game.init.multiblock.StructurePayload;
import the_end_game.init.multiblock.StructurePayload.Part;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class MultiblockPreview {
    public static final int HEIGHT = 82;
    static final String KEY = "gui.the_end_game.etericon.multiblock.";
    private final Map<BookContent.Multiblock, View> views = new HashMap<>();
    private final EtericonScreen screen;

    public MultiblockPreview(EtericonScreen screen) { this.screen = screen; }

    private static final class View {
        StructurePayload source;
        float yaw = -36;
        float pitch = 26;
        AABB bounds;

        View(BookContent.Multiblock content) {
            if (!content.layers().isEmpty()) {
                try { source = StructurePayload.of(content.toMultiblock()); }
                catch (IllegalArgumentException ignored) { source = null; }
            }
        }
    }

    private View dragging;

    public void release() { dragging = null; }

    public boolean drag(double dx, double dy) {
        if (dragging == null) return false;
        dragging.yaw = (float) ((dragging.yaw + dx * 2) % 360);
        dragging.pitch = (float) Math.clamp(dragging.pitch + dy * 2, -89, 89);
        return true;
    }

    private void drawFrame(GuiGraphics g, int x, int y, int width, int height) {
        screen.drawBorder(g, x, y, width, height, 0x99795335);
        if (height < 16) return;
        for (int i = 0; i < 4; i++) {
            int left = (i & 1) == 0 ? x : x + width - 1;
            int top = (i & 2) == 0 ? y : y + height - 1;
            int dx = (i & 1) == 0 ? 1 : -1;
            int dy = (i & 2) == 0 ? 1 : -1;
            g.hLine(left, left + dx * 6, top, 0xFF795335);
            g.vLine(left, top, top + dy * 7, 0xFF795335);
            int dotX = left + dx * 2;
            int dotY = top + dy * 2;
            g.fill(dotX, dotY, dotX + 1, dotY + 1, 0xFFAA7D46);
        }
    }

    public int draw(GuiGraphics g, BookContent.Multiblock content, int x, int y, int width, Integer height) {
        int h = height == null ? HEIGHT : height;
        var view = views.computeIfAbsent(content, View::new);
        if (content.layers().isEmpty()) {
            var next = StructurePayload.models().get(content.id());
            if (next != view.source) {
                view.source = next;
                view.bounds = null;
            }
        }
        if (view.source == null || view.source.parts().isEmpty() || h < 20 || width < 60) {
            screen.drawCentered(g, Component.translatable(KEY + "invalid"), x + width / 2, y, .5f, 0xFF8A2A2A);
            return h;
        }
        if (view.bounds == null) {
            view.bounds = view.source.parts().stream().map(p -> new AABB(p.pos())).reduce(AABB::minmax).orElseThrow();
        }
        var box = view.bounds;
        int frameHeight = h - 12;
        int inset = Math.min(5, frameHeight / 4);
        drawFrame(g, x, y, width, frameHeight);
        double diagonal = Math.hypot(box.getXsize(), box.getZsize());
        float scale = (float) Math.min((width - 2 * inset) / diagonal, (frameHeight - 2 * inset) / Math.hypot(diagonal, box.getYsize() + .3));
        var center = box.getCenter();
        g.flush();
        if (screen.editorMenuOpen()) screen.editorScissor(g, x + 1, y + 1, width - 2, frameHeight - 2);
        else screen.enableScissor(g, x + 1, y + 1, width - 2, frameHeight - 2);
        var pose = g.pose();
        pose.pushPose();
        pose.translate(x + width * .5, y + frameHeight * .5, 65);
        pose.scale(scale, -scale, scale);
        pose.mulPose(Axis.XP.rotationDegrees(view.pitch));
        pose.mulPose(Axis.YP.rotationDegrees(view.yaw));
        pose.translate(-center.x, -center.y, -center.z);
        for (var part : view.source.parts()) {
            StructureRenderer.draw(part, pose, g.bufferSource(), false);
            StructureRenderer.drawItems(part, pose, g.bufferSource(), null);
        }
        g.flush();
        pose.popPose();
        screen.disableScissor(g);

        screen.addClickable(x, y, width, frameHeight, () -> dragging = view);
        int eyeX = x + (width - 13) / 2;
        int eyeY = y + frameHeight;
        boolean active = StructureProjection.active(view.source);
        boolean hovered = screen.isInside(screen.sceneMouseX(), screen.sceneMouseY(), eyeX, eyeY, 13, 12);
        EtericonAtlas.drawEye(g, eyeX + 1, eyeY + 2, active != hovered);
        if (hovered) {
            screen.setHoveredButtonTooltip(List.of(Component.translatable(KEY + (active ? "clear" : "project"))));
        }
        screen.addClickable(eyeX, eyeY, 13, 12, () -> {
            if (active) StructureProjection.clear();
            else {
                screen.onClose();
                StructureProjection.start(view.source, content.layers().isEmpty());
            }
        });
        return h;
    }
}
