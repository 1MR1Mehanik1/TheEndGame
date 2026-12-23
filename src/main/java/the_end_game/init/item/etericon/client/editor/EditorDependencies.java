package the_end_game.init.item.etericon.client.editor;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import static the_end_game.init.item.etericon.client.editor.EditorTheme.*;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Quaternionf;
import org.lwjgl.glfw.GLFW;
import the_end_game.init.item.etericon.book.BookEntry;
import the_end_game.init.item.etericon.book.UnlockCondition;
import the_end_game.init.item.etericon.client.ClientEtericonData;
import the_end_game.init.item.etericon.client.EtericonScreen;
import the_end_game.init.item.etericon.network.editor.EditorEntryActionPayload;
import the_end_game.init.item.theory.PageTheory;
import the_end_game.init.item.theory.research.TheoryResearchRegistry;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public final class EditorDependencies {


    private static final int PANEL_WIDTH = 226;
    private static final int PANEL_HEIGHT = 148;
    private static final int PAD = 8;
    private static final int TITLE_Y = 6;
    private static final int TAB_Y = 19;
    private static final int TAB_HEIGHT = 13;
    private static final int SEARCH_Y = 36;
    private static final int SEARCH_HEIGHT = 14;
    private static final int LIST_Y = 54;
    private static final int ROW_HEIGHT = 12;
    private static final int VISIBLE_ROWS = 6;
    private static final int FOOTER_Y = 129;
    private static final int FOOTER_HEIGHT = 14;
    private static final int BUTTON_WIDTH = 56;
    private static final int SEARCH_LIMIT = 32;
    private static final int MODEL_SIZE = 22;

    private static final float TITLE_SCALE = 0.8F;
    private static final float TAB_SCALE = 0.62F;
    private static final float ROW_SCALE = 0.6F;
    private static final float HINT_SCALE = 0.55F;

    private final EtericonScreen screen;
    private boolean open;
    private ResourceLocation entryId;
    private int tab;
    private String search = "";
    private int searchCursor;
    private int scroll;
    private int panelX;
    private int panelY;
    private TheoryResearchRegistry.Research hoveredTheory;
    private int hoveredRowY;

    private final CurveEditor curves;
    private String lineHint;

    EditorDependencies(EtericonScreen screen, CurveEditor curves) {
        this.curves = curves;
        this.screen = screen;
    }

    public boolean isOpen() { return this.open; }

    public void open(ResourceLocation entryId) {
        this.open = true;
        this.entryId = entryId;
        this.tab = 0;
        this.search = "";
        this.searchCursor = 0;
        this.scroll = 0;
    }

    public void close() {
        this.open = false;
        this.entryId = null;
        this.hoveredTheory = null;
        this.scroll = 0;
    }

    public boolean insidePanel(int mouseX, int mouseY) {
        return this.screen.isInside(mouseX, mouseY, this.panelX, this.panelY, PANEL_WIDTH, PANEL_HEIGHT);
    }

    public boolean keyPressed(int keyCode) {
        if (!this.open) { return false; }
        if (Minecraft.getInstance().options.keyInventory.matches(keyCode, 0)) { return false; }
        switch (keyCode) {
            case GLFW.GLFW_KEY_ESCAPE -> { close(); return true; }
            case GLFW.GLFW_KEY_TAB -> { this.tab = this.tab == 0 ? 1 : 0; this.scroll = 0; return true; }
            case GLFW.GLFW_KEY_BACKSPACE -> { deleteSearch(false); return true; }
            case GLFW.GLFW_KEY_DELETE -> { deleteSearch(true); return true; }
            case GLFW.GLFW_KEY_LEFT -> { this.searchCursor = Math.max(0, this.searchCursor - 1); return true; }
            case GLFW.GLFW_KEY_RIGHT -> { this.searchCursor = Math.min(this.search.length(), this.searchCursor + 1); return true; }
            case GLFW.GLFW_KEY_HOME -> { this.searchCursor = 0; return true; }
            case GLFW.GLFW_KEY_END -> { this.searchCursor = this.search.length(); return true; }
            case GLFW.GLFW_KEY_UP -> { scrollBy(-1); return true; }
            case GLFW.GLFW_KEY_DOWN -> { scrollBy(1); return true; }
            default -> { return true; }
        }
    }

    public boolean charTyped(char codePoint) {
        if (!this.open || Character.isISOControl(codePoint)) { return false; }
        if (this.search.length() >= SEARCH_LIMIT) { return true; }
        int cursor = Math.min(this.searchCursor, this.search.length());
        this.search = this.search.substring(0, cursor) + codePoint + this.search.substring(cursor);
        this.searchCursor = cursor + 1;
        this.scroll = 0;
        return true;
    }

    public boolean mouseScrolled(double scrollY) {
        if (!this.open || scrollY == 0.0) { return false; }
        int mouseX = this.screen.editorMouseX();
        int mouseY = this.screen.editorMouseY();
        if (!this.screen.isInside(mouseX, mouseY, this.panelX, this.panelY, PANEL_WIDTH, PANEL_HEIGHT)) { return false; }
        scrollBy(scrollY > 0.0 ? -1 : 1);
        return true;
    }

    private void scrollBy(int delta) {
        int total = this.tab == 0 ? parents().size() : theories().size();
        int limit = Math.max(0, total - VISIBLE_ROWS);
        this.scroll = Math.max(0, Math.min(limit, this.scroll + delta));
    }

    // ── отрисовка ────────────────────────────────────────────────────────────

    public void draw(GuiGraphics graphics) {
        if (!this.open) { return; }
        BookEntry entry = this.entryId == null ? null : ClientEtericonData.catalog().entry(this.entryId);
        if (entry == null) { close(); return; }
        place();
        graphics.flush();
        drawPanel(graphics);
        this.screen.drawCentered(graphics, fit(entry.title().getString(), 145), this.panelX + PANEL_WIDTH / 2, this.panelY + TITLE_Y, TITLE_SCALE, TEXT);
        drawTabs(graphics);
        drawSearch(graphics);
        lineHint = null;
        drawList(graphics, entry);
        drawFooter(graphics);
        if (this.hoveredTheory != null) { drawTheoryTooltip(graphics, this.hoveredTheory, this.hoveredRowY); }
    }

    private void place() {
        int viewX = this.screen.mapScene().mapViewX();
        int viewY = this.screen.mapScene().mapViewY();
        int viewWidth = this.screen.mapScene().mapViewWidth();
        int viewHeight = this.screen.mapScene().mapViewHeight();
        this.panelX = viewX + Math.max(0, (viewWidth - PANEL_WIDTH) / 2);
        this.panelY = viewY + Math.max(0, (viewHeight - PANEL_HEIGHT) / 2);
    }

    private void drawPanel(GuiGraphics graphics) {
        EditorTheme.panel(graphics, panelX, panelY, PANEL_WIDTH, PANEL_HEIGHT);
        this.screen.addClickable(this.panelX, this.panelY, PANEL_WIDTH, PANEL_HEIGHT, () -> {});
    }

    private void drawTabs(GuiGraphics graphics) {
        int width = (PANEL_WIDTH - PAD * 2 - 4) / 2;
        tabButton(graphics, this.panelX + PAD, this.tab == 0, width,
                Component.translatable("gui.the_end_game.etericon.editor.dep.parents"), () -> { this.tab = 0; this.scroll = 0; });
        tabButton(graphics, this.panelX + PAD + width + 4, this.tab == 1, width,
                Component.translatable("gui.the_end_game.etericon.editor.dep.theory"), () -> { this.tab = 1; this.scroll = 0; });
    }

    private void tabButton(GuiGraphics graphics, int x, boolean active, int width, Component label, Runnable action) {
        int y = this.panelY + TAB_Y;
        boolean hovered = this.screen.isInside(this.screen.editorMouseX(), this.screen.editorMouseY(), x, y, width, TAB_HEIGHT);
        EditorTheme.button(graphics, x, y, width, TAB_HEIGHT, hovered, active);
        this.screen.drawCentered(graphics, label, x + width / 2, y + 4, TAB_SCALE, active || hovered ? ACCENT : TEXT);
        this.screen.addClickable(x, y, width, TAB_HEIGHT, action);
    }

    private void drawSearch(GuiGraphics graphics) {
        int x = this.panelX + PAD;
        int y = this.panelY + SEARCH_Y;
        int width = PANEL_WIDTH - PAD * 2;
        graphics.fill(x, y, x + width, y + SEARCH_HEIGHT, FIELD);
        this.screen.drawBorder(graphics, x, y, width, SEARCH_HEIGHT, BORDER);
        int inner = width - 8;
        int caret = Math.max(0, Math.min(this.searchCursor, this.search.length()));
        int shift = 0;
        while (shift < caret && textWidth(this.search.substring(shift, caret), ROW_SCALE) > inner) { shift++; }
        String visible = this.search.substring(shift);
        int textX = x + 4;
        int textY = y + 4;
        if (visible.isEmpty()) {
            this.screen.drawScaledText(graphics, Component.translatable("gui.the_end_game.etericon.editor.dep.search"), textX, textY, ROW_SCALE, TEXT_DIM, false);
        } else {
            this.screen.drawScaledText(graphics, Component.literal(visible), textX, textY, ROW_SCALE, TEXT, false);
        }
        int caretX = textX + textWidth(visible.substring(0, Math.max(0, caret - shift)), ROW_SCALE);
        graphics.fill(caretX, y + 3, caretX + 1, y + SEARCH_HEIGHT - 3, TEXT);
        this.screen.addClickable(x, y, width, SEARCH_HEIGHT, () -> this.searchCursor = this.search.length());
    }

    private void drawList(GuiGraphics graphics, BookEntry entry) {
        int x = this.panelX + PAD;
        int y = this.panelY + LIST_Y;
        int width = PANEL_WIDTH - PAD * 2;
        int height = ROW_HEIGHT * VISIBLE_ROWS;
        this.hoveredTheory = null;
        this.screen.editorScissor(graphics, x, y, width, height);
        graphics.flush();
        if (this.tab == 0) { drawParents(graphics, entry, x, y, width); }
        else { drawTheories(graphics, entry, x, y, width); }
        this.screen.disableScissor(graphics);
    }

    private void drawParents(GuiGraphics graphics, BookEntry entry, int x, int y, int width) {
        List<BookEntry> rows = parents();
        if (rows.isEmpty()) {
            emptyLabel(graphics, x, y, width);
            return;
        }
        int end = Math.min(rows.size(), this.scroll + VISIBLE_ROWS);
        for (int index = this.scroll; index < end; index++) {
            BookEntry parent = rows.get(index);
            int rowY = y + (index - this.scroll) * ROW_HEIGHT;
            boolean checked = entry.requires().contains(parent.id());
            hoverFill(graphics, x, rowY, width);
            drawCheckbox(graphics, x + 2, rowY + 2, checked);
            boolean staged = checked && parent.hasStages();
            boolean local = checked && entry.chapter().equals(parent.chapter());
            int checkWidth = width - (staged ? 76 : 0) - (local ? 42 : 0);
            if (local) {
                var line = entry.appearance().line(parent.id());
                var group = new EntrySelection.Group(entry.chapter(), List.of(entry.id()), List.of());
                int right = x + width;
                lineButton(graphics, right - 42, rowY, line.hidden() ? "–" : "+", line.hidden() ? "show_line" : "hide_line",
                        () -> group.send(the_end_game.init.item.etericon.network.editor.MapEditPayload.Action.TOGGLE_LINE, parent.id(), 0, 0));
                lineButton(graphics, right - 28, rowY, "~", "edit_curve", () -> { close(); curves.open(entry, parent); });
                if (line.curve() != null) lineButton(graphics, right - 14, rowY, "×", "reset_curve",
                        () -> group.send(the_end_game.init.item.etericon.network.editor.MapEditPayload.Action.CLEAR_CURVE, parent.id(), 0, 0));
            }
            Component label = fit(parent.title().getString(), checkWidth - 16);
            this.screen.drawScaledText(graphics, label, x + 13, rowY + 3, ROW_SCALE, checked ? TEXT : TEXT_DIM, false);
            String parentId = parent.id().toString();
            String entryId = entry.id().toString();
            if (staged) {
                int limit = parent.stages().size();
                int current = entry.requiredStage(parent.id());
                if (current > limit) current = 0;
                int left = x + checkWidth;
                Component text = current == 0 ? Component.translatable("gui.the_end_game.etericon.editor.dep.full")
                        : Component.translatable("gui.the_end_game.etericon.editor.dep.stage", current);
                screen.drawCentered(graphics, text, left + 38, rowY + 3, ROW_SCALE, TEXT);
                for (int direction : new int[]{-1, 1}) {
                    int arrow = left + (direction == 1 ? 64 : 0);
                    int next = Math.floorMod(current + direction, limit + 1);
                    screen.drawBorder(graphics, arrow, rowY, 12, 11, BORDER);
                    screen.drawCentered(graphics, Component.literal(direction < 0 ? "<" : ">"), arrow + 6, rowY + 3, ROW_SCALE, TEXT);
                    screen.addClickable(arrow, rowY, 12, 11, () -> PacketDistributor.sendToServer(
                            new EditorEntryActionPayload(EditorEntryActionPayload.CONFIGURE, entryId, "parent_stage 0 " + next + " " + parentId)));
                }
            }
            this.screen.addClickable(x, rowY, checkWidth, ROW_HEIGHT, () -> {
                PacketDistributor.sendToServer(checked
                        ? EditorEntryActionPayload.removeParent(entryId, parentId)
                        : EditorEntryActionPayload.addParent(entryId, parentId));
            });
        }
    }

    private void drawTheories(GuiGraphics graphics, BookEntry entry, int x, int y, int width) {
        List<TheoryResearchRegistry.Research> rows = theories();
        if (rows.isEmpty()) {
            emptyLabel(graphics, x, y, width);
            return;
        }
        int end = Math.min(rows.size(), this.scroll + VISIBLE_ROWS);
        for (int index = this.scroll; index < end; index++) {
            TheoryResearchRegistry.Research research = rows.get(index);
            int rowY = y + (index - this.scroll) * ROW_HEIGHT;
            boolean checked = entry.unlocks().contains(new UnlockCondition.Theory(research.id()));
            hoverFill(graphics, x, rowY, width);
            drawCheckbox(graphics, x + 2, rowY + 2, checked);
            Component label = fit(theoryName(research.id()).getString(), width - 20);
            this.screen.drawScaledText(graphics, label, x + 13, rowY + 3, ROW_SCALE, checked ? TEXT : TEXT_DIM, false);
            if (this.screen.isInside(this.screen.editorMouseX(), this.screen.editorMouseY(), x, rowY, width, ROW_HEIGHT)) {
                this.hoveredTheory = research;
                this.hoveredRowY = rowY;
            }
            String theoryId = research.id().toString();
            String entryId = entry.id().toString();
            this.screen.addClickable(x, rowY, width, ROW_HEIGHT, () -> {
                PacketDistributor.sendToServer(EditorEntryActionPayload.setTheory(entryId, theoryId));
            });
        }
    }

    private void lineButton(GuiGraphics g, int x, int y, String symbol, String hint, Runnable action) {
        boolean hover = screen.isInside(screen.editorMouseX(), screen.editorMouseY(), x, y, 13, 11);
        if (hover) lineHint = hint;
        EditorTheme.button(g, x, y, 13, 11, hover, false);
        screen.drawCentered(g, Component.literal(symbol), x + 6, y + 3, 0.6F, hover ? ACCENT : TEXT);
        screen.addClickable(x, y, 13, 11, action);
    }

    private void drawFooter(GuiGraphics graphics) {
        int y = this.panelY + FOOTER_Y;
        this.screen.drawScaledText(graphics, Component.translatable("gui.the_end_game.etericon.editor." + (lineHint == null ? "dep.hint" : "menu." + lineHint)),
                this.panelX + PAD, y + 4, HINT_SCALE, TEXT_DIM, false);
        int x = this.panelX + PANEL_WIDTH - PAD - BUTTON_WIDTH;
        boolean hovered = this.screen.isInside(this.screen.editorMouseX(), this.screen.editorMouseY(), x, y, BUTTON_WIDTH, FOOTER_HEIGHT);
        EditorTheme.button(graphics, x, y, BUTTON_WIDTH, FOOTER_HEIGHT, hovered, false);
        this.screen.drawCentered(graphics, Component.translatable("gui.the_end_game.etericon.editor.dep.done"), x + BUTTON_WIDTH / 2, y + 4, TAB_SCALE, TEXT);
        this.screen.addClickable(x, y, BUTTON_WIDTH, FOOTER_HEIGHT, this::close);
    }

    private void drawTheoryTooltip(GuiGraphics graphics, TheoryResearchRegistry.Research research, int rowY) {
        Component name = theoryName(research.id());
        Component meta = Component.literal(research.id() + "  " + Math.round(research.chance() * 100.0F) + "%  " + research.minDifficulty() + "–" + research.maxDifficulty());
        int width = Math.max(textWidth(name.getString(), ROW_SCALE) + MODEL_SIZE + 14, textWidth(meta.getString(), HINT_SCALE) + MODEL_SIZE + 14);
        int height = 30;
        int viewX = this.screen.mapScene().mapViewX();
        int viewY = this.screen.mapScene().mapViewY();
        int viewRight = viewX + this.screen.mapScene().mapViewWidth();
        int viewBottom = viewY + this.screen.mapScene().mapViewHeight();
        int x = this.panelX + PANEL_WIDTH + 4;
        if (x + width > viewRight) { x = Math.max(viewX, this.panelX - width - 4); }
        int y = Math.max(viewY, Math.min(rowY - 8, viewBottom - height));
        graphics.flush();
        graphics.fill(x, y, x + width, y + height, TOOLTIP);
        this.screen.drawBorder(graphics, x, y, width, height, BORDER);
        drawTheoryModel(graphics, research, x + 4, y + 4, MODEL_SIZE);
        this.screen.drawScaledText(graphics, name, x + MODEL_SIZE + 8, y + 5, ROW_SCALE, TEXT, false);
        this.screen.drawScaledText(graphics, meta, x + MODEL_SIZE + 8, y + 17, HINT_SCALE, TEXT_DIM, false);
    }

    private void drawTheoryModel(GuiGraphics graphics, TheoryResearchRegistry.Research research, int x, int y, int size) {
        Block block = research.blockIcon();
        if (block != null) {
            ItemStack stack = new ItemStack(block.asItem());
            if (!stack.isEmpty()) { this.screen.drawStack(graphics, stack, x, y, size); }
            return;
        }
        EntityType<?> type = research.entityIcon();
        Minecraft minecraft = Minecraft.getInstance();
        if (type == null || minecraft.level == null) { return; }
        Entity entity = type.create(minecraft.level);
        if (entity == null) { return; }
        entity.setYRot(210.0F);
        if (entity instanceof LivingEntity living) {
            living.yBodyRot = 210.0F;
            living.yBodyRotO = 210.0F;
            living.yHeadRot = 210.0F;
            living.yHeadRotO = 210.0F;
        }
        float height = Math.max(0.5F, entity.getBbHeight());
        float width = Math.max(0.5F, entity.getBbWidth());
        float scale = size / Math.max(height, width * 1.4F);
        EntityRenderDispatcher dispatcher = minecraft.getEntityRenderDispatcher();
        Entity target = entity;
        graphics.pose().pushPose();
        graphics.pose().translate(x + size / 2.0F, y + size / 2.0F, 50.0F);
        graphics.pose().scale(scale, scale, -scale);
        graphics.pose().translate(0.0F, height / 2.0F, 0.0F);
        graphics.pose().mulPose(new Quaternionf().rotateZ((float) Math.PI));
        graphics.pose().mulPose(new Quaternionf().rotateX((float) Math.toRadians(-30.0)));
        Lighting.setupForEntityInInventory();
        dispatcher.setRenderShadow(false);
        try {
            RenderSystem.runAsFancy(() -> dispatcher.render(target, 0.0, 0.0, 0.0, 0.0F, 1.0F,
                    graphics.pose(), graphics.bufferSource(), 15728880));
            graphics.flush();
        } finally {
            dispatcher.setRenderShadow(true);
            graphics.pose().popPose();
            Lighting.setupFor3DItems();
        }
    }

    // ── данные ───────────────────────────────────────────────────────────────

    private List<BookEntry> parents() {
        String query = this.search.trim().toLowerCase(Locale.ROOT);
        List<BookEntry> rows = new ArrayList<>();
        for (BookEntry entry : ClientEtericonData.catalog().entries().values()) {
            if (entry.id().equals(this.entryId)) { continue; }
            if (!query.isEmpty() && !matches(entry.title().getString(), entry.id(), query)) { continue; }
            rows.add(entry);
        }
        rows.sort(Comparator.comparing((BookEntry entry) -> entry.title().getString().toLowerCase(Locale.ROOT)));
        return rows;
    }

    private List<TheoryResearchRegistry.Research> theories() {
        String query = this.search.trim().toLowerCase(Locale.ROOT);
        List<TheoryResearchRegistry.Research> rows = new ArrayList<>();
        for (TheoryResearchRegistry.Research research : TheoryResearchRegistry.all()) {
            if (!query.isEmpty() && !matches(theoryName(research.id()).getString(), research.id(), query)) { continue; }
            rows.add(research);
        }
        rows.sort(Comparator.comparing((TheoryResearchRegistry.Research research) -> theoryName(research.id()).getString().toLowerCase(Locale.ROOT)));
        return rows;
    }

    private static boolean matches(String name, ResourceLocation id, String query) {
        return name.toLowerCase(Locale.ROOT).contains(query) || id.toString().toLowerCase(Locale.ROOT).contains(query);
    }

    private static Component theoryName(ResourceLocation id) {
        return Component.translatableWithFallback(PageTheory.nameKey(id), id.getPath());
    }

    // ── утилиты ──────────────────────────────────────────────────────────────

    private void deleteSearch(boolean forward) {
        if (this.search.isEmpty()) { return; }
        int cursor = Math.max(0, Math.min(this.searchCursor, this.search.length()));
        if (forward) {
            if (cursor >= this.search.length()) { return; }
            this.search = this.search.substring(0, cursor) + this.search.substring(cursor + 1);
        } else {
            if (cursor <= 0) { return; }
            this.search = this.search.substring(0, cursor - 1) + this.search.substring(cursor);
            this.searchCursor = cursor - 1;
        }
        this.scroll = 0;
    }

    private void hoverFill(GuiGraphics graphics, int x, int rowY, int width) {
        if (this.screen.isInside(this.screen.editorMouseX(), this.screen.editorMouseY(), x, rowY, width, ROW_HEIGHT)) {
            EditorTheme.highlight(graphics, x, rowY, width, ROW_HEIGHT, false);
        }
    }

    private void drawCheckbox(GuiGraphics graphics, int x, int y, boolean checked) {
        graphics.fill(x, y, x + 8, y + 8, FIELD);
        this.screen.drawBorder(graphics, x, y, 8, 8, BORDER);
        if (checked) { graphics.fill(x + 2, y + 2, x + 6, y + 6, CHECK); }
    }

    private void emptyLabel(GuiGraphics graphics, int x, int y, int width) {
        this.screen.drawCentered(graphics, Component.translatable("gui.the_end_game.etericon.editor.dep.empty"), x + width / 2, y + 4, ROW_SCALE, TEXT_DIM);
    }

    private Component fit(String text, int width) {
        String result = text;
        while (result.length() > 1 && textWidth(result, ROW_SCALE) > width) { result = result.substring(0, result.length() - 1); }
        return Component.literal(result);
    }

    private int textWidth(String text, float scale) {
        return (int) (this.screen.font().width(text) * scale) + 1;
    }
}
