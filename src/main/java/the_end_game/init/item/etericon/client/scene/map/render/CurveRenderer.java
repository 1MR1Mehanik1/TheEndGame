package the_end_game.init.item.etericon.client.scene.map.render;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import org.joml.Matrix4f;
import the_end_game.init.item.etericon.book.EntryState;

import java.util.SplittableRandom;

public final class CurveRenderer {
    private enum Style {
        DORMANT(0x53686669, 0.0, 0.0, 0.0, 0.36),
        PARTIAL(0xAD944854, 1.1, 0.0016, 0.0, 0.40),
        ACTIVE(0xD49F173C, 3.2, 0.0034, 4.0 * Math.PI, 0.44);

        final int color;
        final double amplitude, speed, phaseSpan, radius;

        Style(int color, double amplitude, double speed, double phaseSpan, double radius) {
            this.color = color;
            this.amplitude = amplitude;
            this.speed = speed;
            this.phaseSpan = phaseSpan;
            this.radius = radius;
        }
    }

    private CurveRenderer() {}

    public static void draw(GuiGraphics graphics, double x1, double y1, double x2, double y2,
                            int nodeSize, double zoom, long seed, EntryState first, EntryState second, boolean highlighted) {
        double dx = x2 - x1;
        double dy = y2 - y1;
        double length = Math.hypot(dx, dy);
        double inset = nodeSize * 0.34;
        if (length <= 2 * inset) { return; }
        double start = inset / length;
        double span = 1.0 - 2.0 * start;
        boolean a = first != EntryState.LOCKED;
        boolean b = second != EntryState.LOCKED;
        Style style = a && b ? Style.ACTIVE : a || b ? Style.PARTIAL : Style.DORMANT;
        int color = highlighted ? 0xFFFFB740 : style.color;
        int clear = color & 0xFFFFFF;
        double radius = style.radius + (highlighted ? 0.20 : 0);
        double outer = radius + 0.44;
        double nx = -dy / length;
        double ny = dx / length;
        double arc = Math.min(7, length * 0.06);
        SplittableRandom random = new SplittableRandom(seed);
        double initialPhase = random.nextDouble(2 * Math.PI);
        double speed = style.speed * random.nextDouble(0.78, 1.22);
        double phaseSpan = style.phaseSpan * random.nextDouble(0.8, 1.2);
        double amplitude = style.amplitude * Math.min(1.0, zoom * zoom) * random.nextDouble(0.75, 1.0);
        double phase = initialPhase + Util.getMillis() * speed;
        int steps = Math.clamp((int) Math.ceil(length * span / 1.5), 16, 256);
        Matrix4f pose = graphics.pose().last().pose();
        VertexConsumer vertices = graphics.bufferSource().getBuffer(RenderType.gui());
        double px = 0;
        double py = 0;
        for (int i = 0; i <= steps; i++) {
            double t = (double) i / steps;
            double offset = Math.sin(Math.PI * t) * (arc + amplitude * Math.sin(phaseSpan * t - phase));
            double along = start + t * span;
            double x = Math.round((x1 + dx * along + nx * offset) * 2) * 0.5;
            double y = Math.round((y1 + dy * along + ny * offset) * 2) * 0.5;
            if (i == 0) {
                px = x;
                py = y;
                continue;
            }
            band(vertices, pose, px, py, x, y, nx, ny, -outer, -radius, clear, color);
            band(vertices, pose, px, py, x, y, nx, ny, -radius, radius, color, color);
            band(vertices, pose, px, py, x, y, nx, ny, radius, outer, color, clear);
            px = x;
            py = y;
        }
    }

    private static void band(VertexConsumer vertices, Matrix4f pose, double px, double py, double x, double y,
                             double nx, double ny, double from, double to, int inner, int outer) {
        vertices.addVertex(pose, (float) (px + nx * from), (float) (py + ny * from), 0).setColor(inner);
        vertices.addVertex(pose, (float) (px + nx * to), (float) (py + ny * to), 0).setColor(outer);
        vertices.addVertex(pose, (float) (x + nx * to), (float) (y + ny * to), 0).setColor(outer);
        vertices.addVertex(pose, (float) (x + nx * from), (float) (y + ny * from), 0).setColor(inner);
    }
}
