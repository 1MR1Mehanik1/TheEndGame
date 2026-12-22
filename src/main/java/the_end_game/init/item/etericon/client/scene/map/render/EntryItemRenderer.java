package the_end_game.init.item.etericon.client.scene.map.render;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphics;
import the_end_game.init.item.etericon.book.BookIcon;
import the_end_game.init.item.etericon.client.render.ItemIconRenderer;

import java.util.ArrayList;
import java.util.List;

public final class EntryItemRenderer {
    private record Icon(BookIcon.ItemIcon item, float x, float y, float width, float height, boolean dim) {}

    private final List<Icon> icons = new ArrayList<>();

    void add(BookIcon.ItemIcon item, float x, float y, float width, float height, boolean dim) {
        icons.add(new Icon(item, x, y, width, height, dim));
    }

    void draw(GuiGraphics graphics, float depth) {
        if (icons.isEmpty()) { return; }
        for (Icon icon : icons) {
            if (icon.dim) { RenderSystem.setShaderColor(0.35F, 0.35F, 0.35F, 1.0F); }
            try {
                ItemIconRenderer.drawModel(graphics, icon.item.stack(), icon.x, icon.y, icon.width, icon.height, depth);
            } finally {
                if (icon.dim) { RenderSystem.setShaderColor(1, 1, 1, 1); }
            }
        }
    }
}
