package the_end_game.init.item.etericon.client.render;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import the_end_game.init.item.etericon.book.BookEntry;
import the_end_game.init.item.etericon.book.EntryState;
import the_end_game.init.item.etericon.book.condition.EntryAccess;
import the_end_game.init.item.etericon.client.ClientEtericonData;
import the_end_game.init.item.etericon.client.EtericonScreen;

import java.util.ArrayList;
import java.util.List;

public final class EntryTooltip {
    private static final String KEY = "gui.the_end_game.etericon.";
    private static final int GOLD = 0xFFFFD17A;
    private static final int GREEN = 0xFF91D969;
    private static final int WIDTH = 154;
    private final List<Line> lines = new ArrayList<>();
    private final Font font;
    private int y = 3;

    private record Line(FormattedCharSequence text, int x, int y, float scale, int color) {}

    private EntryTooltip(Font font, BookEntry entry) {
        this.font = font;
        var catalog = ClientEtericonData.catalog();
        var progress = ClientEtericonData.progress();
        var state = progress.stateOf(entry);
        var status = Component.translatable(KEY + "state." + state.getSerializedName());
        int right = WIDTH - 3 - (int) Math.ceil(font.width(status) * 0.6F);
        lines.add(new Line(status.getVisualOrderText(), right, y + 1, 0.6F,
                state == EntryState.LOCKED ? 0xFFBAB4AA : 0xFF83ACFF));
        text(entry.title(), 3, right - 9, 0.8F, 0xFFFFE8B0);
        if (!entry.tooltip().getString().isBlank()) {
            y += 2;
            text(entry.tooltip(), 3, WIDTH - 6, 0.6F, 0xFFE8DCC0);
        }

        boolean hold = EntryAccess.needsHold(entry, progress);
        if (state == EntryState.LOCKED && !EntryAccess.requirementsMet(entry, progress)) {
            heading(Component.translatable(KEY + "requires"));
            for (var id : entry.requires()) {
                var parent = catalog.entry(id);
                if (parent == null || !parent.isVisible(progress, catalog)) {
                    task(Component.literal("???"), false);
                    continue;
                }
                var name = parent.title().copy();
                int stage = entry.requiredStage(id);
                if (stage > 0) name.append(" — ").append(Component.translatable(KEY + "editor.dep.stage", stage));
                task(name, EntryAccess.dependencyMet(entry, id, progress));
            }
        }
        if (state != EntryState.OPENED && (hold || state == EntryState.AVAILABLE && entry.hasStages())) {
            int stage = hold ? 0 : EntryAccess.stageIndex(entry, progress) + 1;
            var tasks = hold ? entry.unlocks() : EntryAccess.currentStage(entry, progress);
            if (!tasks.isEmpty()) {
                heading(Component.translatable(KEY + "tooltip.stage", stage, entry.stages().size()));
                for (var task : tasks) task(EtericonScreen.unlockText(task, progress), task.isSatisfied(progress));
            }
        }
        if (state != EntryState.LOCKED) {
            y += 5;
            text(Component.translatable(KEY + (hold ? "stage.hold" : "click_read")), 3, WIDTH - 6, 0.6F, GREEN);
        }
        y += 2;
    }

    private void heading(Component title) {
        y += 4;
        text(title, 3, WIDTH - 6, 0.6F, GOLD);
        y += 1;
    }

    private void task(Component name, boolean done) {
        int color = done ? GREEN : 0xFFE9AC56;
        lines.add(new Line(Component.literal(done ? "✓" : "•").getVisualOrderText(), 5, y, 0.6F, color));
        text(name, 11, WIDTH - 14, 0.6F, color);
    }

    private void text(Component value, int x, int width, float scale, int color) {
        for (var part : font.split(value, Math.max(1, (int) (width / scale)))) {
            lines.add(new Line(part, x, y, scale, color));
            y += (int) Math.ceil(font.lineHeight * scale) + 1;
        }
    }

    public static void draw(GuiGraphics g, Font font, int mouseX, int mouseY, BookEntry entry, int width, int height) {
        var card = new EntryTooltip(font, entry);
        float scale = Math.min(0.9F, Math.min((width - 4F) / WIDTH, (height - 4F) / card.y));
        int w = (int) Math.ceil(WIDTH * scale);
        int h = (int) Math.ceil(card.y * scale);
        int x = mouseX + 6 + w <= width - 2 ? mouseX + 6 : mouseX - w - 6;
        int y = mouseY + 6 + h <= height - 2 ? mouseY + 6 : mouseY - h - 6;
        var pose = g.pose();
        pose.pushPose();
        pose.translate(Math.clamp(x, 2, width - w - 2), Math.clamp(y, 2, height - h - 2), 400);
        pose.scale(scale, scale, 1);
        g.fill(0, 0, WIDTH, card.y, 0xE6100A08);
        g.fill(0, 0, WIDTH, 1, 0xCC8A6A3A);
        for (Line line : card.lines) {
            pose.pushPose();
            pose.translate(line.x, line.y, 1);
            pose.scale(line.scale, line.scale, 1);
            g.drawString(font, line.text, 0, 0, line.color, false);
            pose.popPose();
        }
        pose.popPose();
    }
}
