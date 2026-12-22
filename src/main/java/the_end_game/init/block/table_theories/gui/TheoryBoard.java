package the_end_game.init.block.table_theories.gui;

import the_end_game.init.block.table_theories.gui.minigames.*;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.neoforge.network.PacketDistributor;
import the_end_game.handler.util.Handler;
import the_end_game.init.item.theory.PageTheory;

import static the_end_game.init.block.table_theories.gui.TheoryPuzzle.Game.*;

final class TheoryBoard {
    private static final ResourceLocation ATLAS = Handler.nameID("textures/other/gui/table_theories_gui.png");
    private static final int INK = 0xff402416, RED = 0xffa52b23, GREEN = 0xff245831;
    private static final int[] COLORS = {INK, RED, 0xff215899, GREEN, 0xff763383, 0xffba5700, 0xff087777, 0xff463128};
    private final TableTheoriesMenu menu;
    private TheoryPuzzle p;
    private CustomData snapshot;
    private int x, y, size, last = -1;
    private boolean drawing;

    TheoryBoard(TableTheoriesMenu menu) { this.menu = menu; }

    private Component label(String key, Object... args) {
        return Component.translatable("gui.the_end_game.theory." + key, args);
    }

    private void text(GuiGraphics g, Font font, String value, int cx, int cy, int width, int height, int color) {
        float scale = Math.min(1f, Math.min((float)width / Math.max(1, font.width(value)), height / 9f));
        g.pose().pushPose();
        g.pose().translate(cx, cy, 0);
        g.pose().scale(scale, scale, 1);
        g.drawString(font, value, -font.width(value) / 2, -4, color, false);
        g.pose().popPose();
    }

    private static final ResourceLocation MAGNET = Handler.nameID("textures/other/gui/theory_magnet.png");

    private boolean done() { return PageTheory.isCompleted(menu.getSlot(3).getItem()); }

    void render(GuiGraphics g, Font font, int mx, int my) {
        if (menu.restricted()) {
            snapshot = null;
            p = null;
            drawing = false;
            g.blit(ATLAS, 5, 48, 200, 136, 211, 0, 200, 136, 512, 512);
            text(g, font, label("restricted").getString(), 105, 116, 182, 9, INK);
            return;
        }
        CustomData data = menu.getSlot(3).getItem().get(DataComponents.CUSTOM_DATA);
        if (snapshot != data) {
            snapshot = data;
            TheoryPuzzle next = menu.puzzle();
            if (next == null || p == null || next.seed != p.seed) drawing = false;
            p = next;
        }
        boolean locked = done();
        if (p == null && !locked) return;
        g.blit(ATLAS, 5, 48, 200, 136, 211, 0, 200, 136, 512, 512);
        if (locked) text(g, font, label("done").getString(), 105, 55, 165, 8, GREEN);
        if (p == null) return;
        String status = switch (p) {
            case InkBlots ink -> label("mines", ink.mineCount()).getString();
            case MagneticRunes magnets -> p.hard() ? "H " + magnets.horizontal(p.cells) + "/" + magnets.horizontal(p.target) + "  V " + (magnets.used() - magnets.horizontal(p.cells)) + "/" + (p.count - magnets.horizontal(p.target)) : magnets.used() + "/" + p.count;
            case PowerLoop loop -> p.hard() ? label("edits", loop.editLimit() - p.mistakes).getString() : "";
            case NumberRune rune -> p.hard() ? label("errors", p.mistakes).getString() : "";
            default -> "";
        };
        if (!locked) text(g, font, status, 105, 55, 160, 7, INK);
        int rows = p.game == MAGNETS ? 1 : 0;
        if (p instanceof NumberRune rune)
            for (int i = 0; i < p.n; i++) rows = Math.max(rows, rune.clue(p.target, i, true).split(" ").length);
        size = (118 - rows * 6) / p.n;
        x = 105 - size * p.n / 2;
        y = 119 + rows * 3 - size * p.n / 2;
        int hover = locked ? -1 : hit(mx, my);
        if (p instanceof PowerLoop loop) loop(g, font, hover, loop);
        else grid(g, font, hover);
    }

    Component tooltip(int mx, int my) {
        if (p == null || done() || p.paid || menu.ready() || mx < 5 || mx >= 205 || my < 48 || my >= 184) return null;
        return label("missing");
    }

    private void grid(GuiGraphics g, Font font, int hover) {
        for (int i = 0; i < p.cells.length; i++) {
            int a = x + i % p.n * size, b = y + i / p.n * size;
            int cx = a + size / 2, cy = b + size / 2;
            int v = p.cells[i], color = INK;
            String symbol = "";
            g.renderOutline(a, b, size, size, 0x55482a11);
            switch (p) {
                case NumberRune rune -> {
                    if (v == 1) g.fill(a + 1, b + 1, a + size - 1, b + size - 1, INK);
                    if (v == 2) symbol = "×";
                }
                case InkBlots ink -> {
                    if (v != 1) {
                        g.fill(a + 1, b + 1, a + size - 1, b + size - 1, 0xff332844);
                        if (v == 2) symbol = "!";
                        color = 0xffffce62;
                    } else if (p.hard() && i == p.cells.length / 2) {
                        symbol = "*";
                        color = RED;
                    } else if (ink.shown(i) > 0) {
                        symbol = Integer.toString(ink.shown(i));
                        color = COLORS[Math.min(7, ink.shown(i))];
                    }
                }
                case RunePairs pairs -> {
                    color = COLORS[p.marks[i]];
                    if (v != 0) {
                        for (int j = 0; j < p.cells.length; j++)
                            if (p.adjacent(i, j) && p.cells[j] == v + 1)
                                line(g, cx, cy, x + j % p.n * size + size / 2, y + j / p.n * size + size / 2, COLORS[pairs.color(i)]);
                    }
                    if (i == p.active) g.renderOutline(a, b, size, size, COLORS[pairs.color(i)]);
                }
                default -> { }
            }
            if (p.game == MAGNETS) continue;
            if (i == hover) g.fill(a, b, a + size, b + size, 0x50ffffff);
            if (!symbol.isEmpty()) text(g, font, symbol, cx, cy, size - 2, size - 2, color);
        }
        if (p instanceof MagneticRunes magnets) magnets(g, hover, magnets);
        for (int i = 0; i < p.n; i++) {
            if (p.game == RUNE || p.game == MAGNETS) {
                String row = p instanceof NumberRune rune ? rune.clue(p.target, i, false) : ((MagneticRunes) p).sum(p.target, i, false);
                String col = p instanceof NumberRune rune ? rune.clue(p.target, i, true) : ((MagneticRunes) p).sum(p.target, i, true);
                text(g, font, row, x - 14, y + i * size + size / 2, 27, 8, INK);
                String[] parts = col.split(" ");
                for (int j = 0; j < parts.length; j++)
                    text(g, font, parts[j], x + i * size + size / 2, y - 4 - 6 * (parts.length - j - 1), size - 1, 6, INK);
            }
        }
        if (p.game == PAIRS) {
            for (int i = 0; i < p.cells.length; i++) {
                if (p.marks[i] == 0) continue;
                int a = x + i % p.n * size, b = y + i / p.n * size;
                g.fill(a + 2, b + 2, a + size - 2, b + size - 2, COLORS[p.marks[i]]);
                text(g, font, String.valueOf((char)('A' + p.marks[i] - 1)), a + size / 2, b + size / 2, size - 5, size - 5, 0xffffedcb);
            }
        }
    }

    private void magnets(GuiGraphics g, int hover, MagneticRunes magnets) {
        for (int i = 0; i < p.cells.length; i++) {
            int value = p.cells[i];
            int other = Math.abs(value) - 1;
            if (other <= i) continue;
            boolean vertical = other == i + p.n;
            int a = x + i % p.n * size;
            int b = y + i / p.n * size;
            int w = vertical ? size : size * 2;
            int h = vertical ? size * 2 : size;
            g.pose().pushPose();
            g.pose().translate(a + w / 2f, b + h / 2f, 0);
            int turns = (vertical ? 1 : 0) + (value < 0 ? 2 : 0);
            g.pose().mulPose(com.mojang.math.Axis.ZP.rotationDegrees(turns * 90f));
            g.pose().translate(1 - size, 1 - size / 2f, 0);
            g.blit(MAGNET, 0, 0, 2 * size - 2, size - 2, 52, 63, 1670, 756, 1774, 887);
            g.pose().popPose();
            if (vertical) {
                int patch = Math.round((size - 2) * 0.69f);
                int minusY = b + (value > 0 ? size : 0);
                g.blit(MAGNET, a + (size - patch) / 2, minusY + (size - patch) / 2,
                        patch, patch, 1024, 180, 560, 520, 1774, 887);
            }
            if (magnets.conflict(i) || magnets.conflict(other)) g.renderOutline(a, b, w, h, RED);
        }
        if (hover >= 0) {
            int a = x + hover % p.n * size, b = y + hover / p.n * size;
            g.fill(a, b, a + size, b + size, 0x40ffffff);
        }
    }

    private void line(GuiGraphics g, int a, int b, int c, int d, int color) {
        g.fill(Math.min(a, c) - 1, Math.min(b, d) - 1, Math.max(a, c) + 2, Math.max(b, d) + 2, color);
    }

    private void loop(GuiGraphics g, Font font, int hover, PowerLoop loop) {
        for (int r = 0; r <= p.n; r++) {
            for (int c = 0; c <= p.n; c++) {
                int a = x + c * size, b = y + r * size;
                int i = r * p.n + c, j = loop.vertical(c, r);
                if (c < p.n) line(g, a, b, a + size, b, edgeColor(i, hover));
                if (r < p.n) line(g, a, b, a, b + size, edgeColor(j, hover));
                g.fill(a - 1, b - 1, a + 2, b + 2, INK);
                if (c < p.n && r < p.n && p.marks[i] >= 0)
                    text(g, font, Integer.toString(p.marks[i]), a + size / 2, b + size / 2, size - 4, size - 4, INK);
            }
        }
    }

    private int edgeColor(int i, int hover) {
        return i == hover ? RED : p.cells[i] == 1 ? GREEN : 0x181a140e;
    }

    private int hit(int mx, int my) {
        int dx = mx - x, dy = my - y;
        int c = Math.floorDiv(dx, size), r = Math.floorDiv(dy, size);
        if (!(p instanceof PowerLoop loop)) return c < 0 || r < 0 || c >= p.n || r >= p.n ? -1 : r * p.n + c;
        int vx = Math.round((float)dx / size), vy = Math.round((float)dy / size);
        int sx = Math.abs(vx * size - dx), sy = Math.abs(vy * size - dy);
        if (Math.min(sx, sy) > 4) return -1;
        if (sx < sy && vx >= 0 && vx <= p.n && r >= 0 && r < p.n) return loop.vertical(vx, r);
        return c >= 0 && c < p.n && vy >= 0 && vy <= p.n ? vy * p.n + c : -1;
    }

    boolean click(int mx, int my, int button, boolean drag) {
        if (menu.restricted() || p == null || done() || !menu.getCarried().isEmpty() || button > 1) return false;
        if (drag && !drawing) return false;
        if (!drag) {
            drawing = false;
            last = -1;
        }
        if (mx < 5 || mx >= 205 || my < 48 || my >= 184) return drag;
        if (p != null && !done() && (p.paid || menu.ready())) {
            int i = hit(mx, my);
            if (i >= 0 && i != last) {
                drawing = p.game == PAIRS && button == 0;
                if (drag && last >= 0 && drawing && (last / p.n == i / p.n || last % p.n == i % p.n)) {
                    int step = Integer.signum(i - last) * (last / p.n == i / p.n ? 1 : p.n);
                    for (int j = last + step; j != i; j += step) send(j, false);
                }
                send(i, button == 1);
                last = i;
            }
        }
        return true;
    }

    void release() { drawing = false; }

    private void send(int index, boolean right) {
        PacketDistributor.sendToServer(new TheoryMove(menu.containerId, p == null ? 0 : p.seed, index, right));
    }
}
