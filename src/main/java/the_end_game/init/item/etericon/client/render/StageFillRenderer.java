package the_end_game.init.item.etericon.client.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import the_end_game.init.item.etericon.book.StageFill;

import java.util.Arrays;
import java.util.Random;

final class StageFillRenderer {
    private static final int SIZE = EtericonAtlas.NODE_WIDTH;
    private static final float[][] MASKS = Arrays.stream(StageFill.values()).map(StageFillRenderer::mask).toArray(float[][]::new);

    private static float[] mask(StageFill fill) {
        var random = new Random(5821);
        double[] seeds = random.doubles(80, 0, SIZE).toArray();
        float[] scores = new float[SIZE * SIZE];
        for (int i = 0; i < scores.length; i++) {
            int x = i % SIZE, y = i / SIZE;
            double dx = x + .5 - SIZE / 2.0, dy = y + .5 - SIZE / 2.0;
            double angle = (Math.atan2(dx, -dy) / (Math.PI * 2) + 1) % 1;
            scores[i] = (float) switch (fill) {
                case BOTTOM_UP -> -y;
                case TOP_DOWN -> y;
                case LEFT_RIGHT -> x;
                case RIGHT_LEFT -> -x;
                case SHARDS -> shard(x, y, seeds);
                case LINES -> y % 6;
                case DIAGONAL -> x - y;
                case CLOCKWISE -> angle;
                case SPIRAL -> (angle + Math.hypot(dx, dy) / 15) % 1;
                case CHECKERBOARD -> ((x / 5 + y / 5) % 2) * SIZE + y;
                case SPARKS -> random.nextDouble();
            };
        }
        float[] sorted = scores.clone();
        Arrays.sort(sorted);
        for (int i = 0; i < scores.length; i++) {
            int rank = Arrays.binarySearch(sorted, scores[i]);
            int low = rank, high = rank;
            while (low > 0 && sorted[low - 1] == scores[i]) low--;
            while (high + 1 < sorted.length && sorted[high + 1] == scores[i]) high++;
            scores[i] = (low + high + 1) / (2f * sorted.length);
        }
        return scores;
    }

    private static int shard(int x, int y, double[] seeds) {
        double nearest = Double.MAX_VALUE;
        int cell = 0;
        for (int i = 0; i < seeds.length; i += 2) {
            double dx = x - seeds[i], dy = y - seeds[i + 1];
            double distance = dx * dx + dy * dy;
            if (distance < nearest) {
                nearest = distance;
                cell = i;
            }
        }
        return cell;
    }

    static void draw(GuiGraphics graphics, StageFill fill, int x, int y, int size, float progress, int blue, int purple, int v) {
        var matrix = graphics.pose().last().pose();
        var mask = MASKS[fill.ordinal()];
        RenderSystem.setShaderTexture(0, EtericonAtlas.TEXTURE);
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        var buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        float scale = size / (float) SIZE;
        for (int row = 0; row < SIZE; row++) {
            float top = y + row * scale, bottom = y + (row + 1) * scale;
            float v0 = (v + row) / (float) EtericonAtlas.TEXTURE_HEIGHT;
            float v1 = (v + row + 1) / (float) EtericonAtlas.TEXTURE_HEIGHT;
            for (int start = 0; start < SIZE;) {
                int end = start + 1;
                boolean done = mask[row * SIZE + start] <= progress;
                while (end < SIZE && (mask[row * SIZE + end] <= progress) == done) end++;
                int u = done ? purple : blue;
                float u0 = (u + start) / (float) EtericonAtlas.TEXTURE_WIDTH;
                float u1 = (u + end) / (float) EtericonAtlas.TEXTURE_WIDTH;
                float left = x + start * scale, right = x + end * scale;
                buffer.addVertex(matrix, left, top, 0).setUv(u0, v0);
                buffer.addVertex(matrix, left, bottom, 0).setUv(u0, v1);
                buffer.addVertex(matrix, right, bottom, 0).setUv(u1, v1);
                buffer.addVertex(matrix, right, top, 0).setUv(u1, v0);
                start = end;
            }
        }
        BufferUploader.drawWithShader(buffer.buildOrThrow());
    }
}
