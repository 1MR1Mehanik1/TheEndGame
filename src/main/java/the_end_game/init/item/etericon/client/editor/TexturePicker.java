package the_end_game.init.item.etericon.client.editor;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.PngInfo;
import org.lwjgl.glfw.GLFW;
import the_end_game.init.item.etericon.book.BookIcon;
import the_end_game.init.item.etericon.client.EtericonScreen;
import the_end_game.init.item.etericon.client.render.EtericonAtlas;
import the_end_game.init.item.etericon.editor.TextureSelection;

import java.io.IOException;

final class TexturePicker {
    private final EditorSettings ui;
    private final EtericonScreen screen;
    private final ResourceLocation texture;
    private final int width, height;
    private final int[] box = new int[4];
    private int x, y, left, top, shownW, shownH;
    private int viewX, viewY, viewW, viewH;
    private int startU, startV, field = -1;
    private boolean atlas, dragging;
    private String digits = "";

    TexturePicker(EditorSettings ui, EtericonScreen screen, ResourceLocation texture, boolean atlas,
                  BookIcon.AtlasIcon previous) throws IOException {
        this.ui = ui;
        this.screen = screen;
        this.texture = texture;
        this.atlas = atlas;
        if (!TextureSelection.validPath(texture)) throw new IOException();
        try (var stream = Minecraft.getInstance().getResourceManager().open(texture)) {
            var info = PngInfo.fromStream(stream);
            width = info.width();
            height = info.height();
        }
        if (!whole().valid()) throw new IOException();
        reset();
        if (previous != null) {
            box[0] = previous.u();
            box[1] = previous.v();
            box[2] = previous.sourceWidth();
            box[3] = previous.sourceHeight();
            if (!selection().valid()) reset();
        }
    }

    private TextureSelection whole() {
        return new TextureSelection(texture, width, height, 0, 0, width, height, false);
    }

    private TextureSelection selection() {
        return atlas ? new TextureSelection(texture, width, height, box[0], box[1], box[2], box[3], true) : whole();
    }

    private void reset() {
        box[0] = box[1] = viewX = viewY = 0;
        box[2] = viewW = width;
        box[3] = viewH = height;
        field = -1;
        digits = "";
        dragging = false;
    }

    private void layout() {
        double fit = Math.min(124.0 / viewW, 110.0 / viewH);
        shownW = Math.max(1, (int) Math.round(viewW * fit));
        shownH = Math.max(1, (int) Math.round(viewH * fit));
        left = x + 6 + (124 - shownW) / 2;
        top = y + 22 + (110 - shownH) / 2;
    }

    private boolean overImage() {
        return screen.isInside(screen.editorMouseX(), screen.editorMouseY(), left, top, shownW, shownH);
    }

    private int u(double mx) {
        return viewX + Math.clamp((int) Math.floor((mx - left) * viewW / shownW), 0, viewW - 1);
    }

    private int v(double my) {
        return viewY + Math.clamp((int) Math.floor((my - top) * viewH / shownH), 0, viewH - 1);
    }

    boolean press() {
        if (!atlas || !overImage()) return false;
        startU = u(screen.editorMouseX());
        startV = v(screen.editorMouseY());
        field = -1;
        dragging = true;
        return drag(screen.editorMouseX(), screen.editorMouseY(), false);
    }

    boolean drag(double mx, double my, boolean release) {
        if (!dragging) return false;
        int endU = u(mx), endV = v(my);
        box[0] = Math.min(startU, endU);
        box[1] = Math.min(startV, endV);
        box[2] = Math.abs(startU - endU) + 1;
        box[3] = Math.abs(startV - endV) + 1;
        dragging = !release;
        return true;
    }

    void scroll(int delta) {
        if (!atlas || dragging) return;
        if (!overImage()) {
            if (field >= 0) adjust(field, -delta);
            return;
        }
        int mx = screen.editorMouseX(), my = screen.editorMouseY();
        int anchorU = u(mx), anchorV = v(my);
        double factor = delta < 0 ? 0.5 : 2;
        viewW = Math.clamp((int) Math.round(viewW * factor), Math.min(4, width), width);
        viewH = Math.clamp((int) Math.round(viewH * factor), Math.min(4, height), height);
        layout();
        viewX = Math.clamp(viewX + anchorU - u(mx), 0, width - viewW);
        viewY = Math.clamp(viewY + anchorV - v(my), 0, height - viewH);
    }

    private void set(int i, int value) {
        int limit = i % 2 == 0 ? width : height;
        if (i < 2) {
            box[i] = Math.clamp(value, 0, limit - 1);
            box[i + 2] = Math.min(box[i + 2], limit - box[i]);
        } else box[i] = Math.clamp(value, 1, limit - box[i - 2]);
    }

    private void focus(int i) {
        field = i;
        digits = "";
    }

    private void adjust(int i, int delta) {
        focus(i);
        set(i, box[i] + delta);
    }

    void key(int key) {
        if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
            if (field >= 0) focus(-1);
            else ui.saveTexture(selection());
        } else if (atlas && key == GLFW.GLFW_KEY_TAB) focus((field + 1) % 4);
        else if (field >= 0) {
            if (key == GLFW.GLFW_KEY_BACKSPACE) {
                String value = digits.isEmpty() ? Integer.toString(box[field]) : digits;
                digits = value.substring(0, value.length() - 1);
                set(field, digits.isEmpty() ? 0 : Integer.parseInt(digits));
            } else if (key == GLFW.GLFW_KEY_UP) adjust(field, 1);
            else if (key == GLFW.GLFW_KEY_DOWN) adjust(field, -1);
        }
    }

    void type(char c) {
        if (field < 0 || c < '0' || c > '9' || digits.length() >= 5) return;
        digits += c;
        set(field, Integer.parseInt(digits));
    }

    private Component tr(String key) {
        return Component.translatable("gui.the_end_game.etericon.editor.icon_" + key);
    }

    void draw(GuiGraphics g, int x, int y) {
        this.x = x;
        this.y = y;
        layout();
        String path = texture.getPath();
        ui.label(g, Component.literal(screen.font().plainSubstrByWidth(path, 246, true)), 7, 7, 156);
        ui.button(g, 168, 4, 62, Component.translatable("gui.the_end_game.etericon.editor.back"), ui::returnFromTexture);
        g.fill(x + 5, y + 21, x + 131, y + 133, EditorTheme.FIELD);
        g.fill(left, top, left + shownW, top + shownH, EditorTheme.BORDER);
        g.blit(texture, left, top, shownW, shownH, (float) viewX, (float) viewY, viewW, viewH, width, height);
        if (atlas) outline(g);
        g.fill(x + 136, y + 21, x + 169, y + 54, EditorTheme.FIELD);
        EtericonAtlas.drawFittedIcon(g, selection().icon(), x + 138, y + 23, 29);
        ui.label(g, Component.literal(width + "×" + height), 172, 25, 58);
        ui.button(g, 172, 39, 58, tr(atlas ? "whole" : "crop"), () -> {
            atlas = !atlas;
            focus(-1);
            viewX = viewY = 0;
            viewW = width;
            viewH = height;
        });
        if (atlas) {
            for (int i = 0; i < 4; i++) {
                int n = i, row = 57 + 15 * i;
                ui.label(g, Component.literal("UVWH".substring(i, i + 1)), 137, row + 4, 9);
                ui.button(g, 147, row, 14, Component.literal("−"), () -> adjust(n, -1));
                ui.button(g, 163, row, 50, Component.literal(box[i] + (field == i ? "_" : "")), () -> focus(n));
                ui.button(g, 215, row, 15, Component.literal("+"), () -> adjust(n, 1));
            }
            ui.button(g, 136, 119, 94, tr("reset"), this::reset);
        }
        ui.label(g, tr(atlas ? "drag" : "full_hint"), 6, 140, 157);
        ui.button(g, 165, 136, 65, Component.translatable("gui.the_end_game.etericon.editor.form.save"),
                () -> ui.saveTexture(selection()));
    }

    private void outline(GuiGraphics g) {
        int x0 = left + Math.clamp((box[0] - viewX) * shownW / viewW, 0, shownW);
        int y0 = top + Math.clamp((box[1] - viewY) * shownH / viewH, 0, shownH);
        int x1 = left + Math.clamp((int) Math.ceil((box[0] + box[2] - viewX) * (double) shownW / viewW), 0, shownW);
        int y1 = top + Math.clamp((int) Math.ceil((box[1] + box[3] - viewY) * (double) shownH / viewH), 0, shownH);
        if (x1 > x0 && y1 > y0) screen.drawBorder(g, x0, y0, x1 - x0, y1 - y0, 0xFF72FFFF);
    }
}
