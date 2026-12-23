package the_end_game.init.item.etericon.client.editor;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphics;
import static the_end_game.init.item.etericon.client.editor.EditorTheme.*;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;
import the_end_game.handler.util.RuneFont;
import the_end_game.init.item.etericon.book.BookEntry;
import the_end_game.init.item.etericon.book.EntryState;
import the_end_game.init.item.etericon.book.UnlockShape;
import the_end_game.init.item.etericon.client.EtericonScreen;
import the_end_game.init.item.etericon.client.ClientEtericonData;
import the_end_game.init.item.etericon.client.render.EtericonAtlas;
import the_end_game.init.item.etericon.network.editor.EditConditionPayload;
import the_end_game.init.item.etericon.network.editor.EditPagesPayload;
import the_end_game.init.item.etericon.network.editor.EditorCreateEntryPayload;
import the_end_game.init.item.etericon.network.editor.EditorEntryActionPayload;

import the_end_game.init.item.etericon.network.editor.MapEditPayload.Action;

import java.util.List;
import java.util.UUID;
import java.util.Locale;

public final class EditorMenu {


    private static final float ROW_TEXT_SCALE = 0.6F;
    private static final float LABEL_SCALE = 0.6F;
    private static final float VALUE_SCALE = 0.75F;
    private static final float TITLE_SCALE = 0.85F;
    private static final float BUTTON_SCALE = 0.75F;

    private static final int ROW_HEIGHT = 12;
    private static final int DIALOG_WIDTH = 224;
    private static final int DIALOG_HEIGHT = 121;
    private static final int DIALOG_PAD = 8;
    private static final int FIELD_HEIGHT = 18;
    private static final int BUTTON_HEIGHT = 18;
    private static final int BUTTON_WIDTH = 100;
    private static final int ID_LIMIT = 64;
    private static final int TITLE_LIMIT = 48;

    private static final UnlockShape[] SHAPES = UnlockShape.values();

    private final EtericonScreen screen;
    private final EditorDependencies dependencies;
    private final EditorSettings settings;
    private final CurveEditor curves;
    private final TransformEditor transform;
    public TransformEditor transform() { return transform; }
    public boolean textureDrag(double x, double y, boolean release) { return settings.textureDrag(localX(x), localY(y), release); }
    public void pagesReply(EditPagesPayload reply) { settings.pagesReply(reply); }
    public void conditionReply(EditConditionPayload reply) { settings.conditionReply(reply); }
    private boolean open;
    private boolean entryMenu, shapes;
    private static final String[] PROGRESS = {"complete_chapter", "forget_chapter", "complete_all", "forget_all"};
    private static final String[] PROGRESS_CONFIRM = {"confirm_progress", "cancel_delete"};
    private String progressAction;
    private static final String[] FIELD_ACTIONS = {"research", "object", "from_task", "paste", "paste_free", "paste_link", "background", "chapter", "home", "progress", "validate", "export"};
    private static final String[] OBJECT_ACTIONS = {"replace_icon", "copy", "move", "resize", "angle", "larger", "smaller", "front", "back", "transfer", "remove"};
    private String objectId, movingObject;
    private ResourceLocation linkedEntry;
    private EntrySelection.Group clipboard, deleting;
    private String[] groupActions;
    private boolean editingText, fieldSelected;
    private String oldTitle, oldTooltip;
    private static final String[] GROUP = {"copy_group", "larger", "smaller", "align_x", "align_y", "rotate", "reverse", "transfer", "deselect", "delete_group"};
    private static final String[] CHAPTER = {"chapter_new", "chapter_text", "chapter_icon", "chapter_group", "chapter_prev", "chapter_next", "copy_chapter", "chapter_delete"};
    private static final String[] DROP_CHAPTER = {"confirm_chapter", "cancel_delete"};
    private static final String[] OPTIONS = {"quick_icon", "quick_shape", "quick_visibility", "quick_fill", "resize", "larger", "smaller", "focus", "transfer", "complete", "forget"};
    private static final String[] RESET = {"confirm_reset", "cancel_delete"};
    private boolean chapterDialog, fromTask;
    private ResourceLocation chapterTarget;
    private static final float MODAL_SCALE = 0.9F;
    public boolean modal() { return settings.isOpen() || dependencies.isOpen() || dialogOpen; }

    private int centerX() { return screen.mapScene().mapViewX() + screen.mapScene().mapViewWidth() / 2; }
    private int centerY() { return screen.mapScene().mapViewY() + screen.mapScene().mapViewHeight() / 2; }
    public double localX(double x) { return modal() ? centerX() + (x - centerX()) / MODAL_SCALE : x; }
    public double localY(double y) { return modal() ? centerY() + (y - centerY()) / MODAL_SCALE : y; }

    public void beginModal(GuiGraphics g) {
        screen.clearInteraction();
        var map = screen.mapScene();
        g.fill(map.mapViewX(), map.mapViewY(), map.mapViewX() + map.mapViewWidth(), map.mapViewY() + map.mapViewHeight(), 0x66000000);
        g.pose().translate(centerX(), centerY(), 0);
        g.pose().scale(MODAL_SCALE, MODAL_SCALE, 1);
        g.pose().translate(-centerX(), -centerY(), 0);
    }

    public double scaledX(int x) { return centerX() + (x - centerX()) * MODAL_SCALE; }
    public double scaledY(int y) { return centerY() + (y - centerY()) * MODAL_SCALE; }
    private static final String[] LINKS = {"add_parent", "drop_parent", "add_child", "drop_child", "style", "deselect"};
    private static final String[] CONFIRM = {"confirm_delete", "cancel_delete"};
    private int mapX, mapY;
    private boolean dialogOpen;
    private boolean pickingParent;
    private int selectedRow = -1;
    private int selectionMouseX;
    private int selectionMouseY;
    private boolean placing;
    private float createX;
    private float createY;
    private int anchorX;
    private int anchorY;
    private ResourceLocation targetEntry;
    private int panelX;
    private int panelY;
    private int panelWidth;
    private int panelHeight;
    private String idText = "";
    private String titleText = "";
    private int idCursor;
    private int titleCursor;
    private int focused;
    private String shapeName = UnlockShape.CIRCLE.getSerializedName();

    public EditorMenu(EtericonScreen screen) {
        this.screen = screen;
        this.curves = new CurveEditor(screen);
        transform = new TransformEditor(screen);
        this.dependencies = new EditorDependencies(screen, curves);
        this.settings = new EditorSettings(screen);
    }

    public boolean isOpen() { return transform.active() || curves.active() || movingObject != null || this.open || this.dialogOpen || this.pickingParent || this.placing || this.dependencies.isOpen() || this.settings.isOpen(); }

    public void close() {
        this.open = false;
        this.dialogOpen = false;
        this.pickingParent = false;
        this.placing = false;
        this.targetEntry = null;
        movingObject = null;
        groupActions = null;
        deleting = null;
        shapes = false;
        objectId = null;
        curves.close();
        transform.close();
        this.settings.close();
        this.dependencies.close();
    }

    public boolean mouseScrolled(double scrollY) {
        if (curves.active() || transform.active()) return true;
        if (this.open) {
            selectRow(scrollY > 0 ? -1 : 1);
            return true;
        }
        if (this.dialogOpen) { return true; }
        if (settings.isOpen()) { settings.scroll(scrollY > 0 ? -1 : 1); return true; }
        if (!this.dependencies.isOpen()) { return false; }
        this.dependencies.mouseScrolled(scrollY);
        return true;
    }

    // ── ввод мышью ───────────────────────────────────────────────────────────

    public boolean mouseClicked(int button) {
        if (!this.screen.editorModeEnabled()) { close(); return false; }
        int mouseX = this.screen.editorMouseX();
        int mouseY = this.screen.editorMouseY();
        if (transform.active()) { transform.click(button); return true; }
        if (curves.active()) { curves.click(button); return true; }
        if (settings.isOpen()) { return settings.mouseClicked(button); }
        if (this.dependencies.isOpen()) {
            if (button == 1) { this.dependencies.close(); return true; }
            if (button != 0) { return false; }
            if (this.dependencies.insidePanel(mouseX, mouseY)) { return false; }
            this.dependencies.close();
            return true;
        }
        if (!isOpen() && button == 0 && tools(null)) return true;
        if (movingObject != null) {
            if (button == 0 && screen.mapScene().inMapView(mouseX, mouseY)) {
                locate(mouseX, mouseY);
                mapAction("move", movingObject);
            }
            movingObject = null;
            return true;
        }
        if (!isOpen() && button == 0 && Screen.hasAltDown() && !screen.mapScene().overlayHovered()) {
            var under = screen.mapScene().entryAt(mouseX, mouseY);
            if (under != null) { settings.open(under.id()); return true; }
        }
        if (button == 1) {
            if (!isOpen() && screen.hoveredChapter() != null) {
                screen.openChapter(screen.hoveredChapter().id());
                entryMenu = false;
                shapes = false;
                objectId = null;
                anchorX = mouseX;
                anchorY = mouseY;
                submenu(CHAPTER);
                return true;
            }
            if (open && (groupActions != null || shapes)) { backMenu(); return true; }
            if (this.dialogOpen) { this.dialogOpen = false; return true; }
            if (this.placing) { this.placing = false; return true; }
            if (this.screen.mode() != EtericonScreen.Mode.MAP || !this.screen.mapScene().inMapView(mouseX, mouseY)) {
                boolean wasOpen = this.open;
                close();
                return wasOpen;
            }
            if (screen.mapScene().overlayHovered()) return false;
            BookEntry under = this.screen.mapScene().entryAt(mouseX, mouseY);
            locate(mouseX, mouseY);
            shapes = false;
            var object = under == null ? screen.mapScene().objectAt(mouseX, mouseY) : null;
            objectId = object == null ? null : object.id().toString();
            linkedEntry = object == null ? null : object.link();
            this.selectedRow = -1;
            this.anchorX = mouseX;
            this.anchorY = mouseY;
            if (under == null) {
                this.open = true;
                this.entryMenu = false;
                this.targetEntry = null;
            } else {
                this.open = true;
                this.entryMenu = true;
                this.targetEntry = under.id();
            }
            var selection = screen.mapScene().selection();
            groupActions = null;
            boolean selected = under != null && selection.contains(under.id()) || object != null && selection.contains(object.id());
            if (selected && selection.count() > 1) groupActions = GROUP;
            else if (!selected && under != null && selection.hasEntries()) groupActions = LINKS;
            this.pickingParent = false;
            return true;
        }
        if (button != 0) { return false; }
        if (this.placing) {
            if (this.screen.mapScene().inMapView(mouseX, mouseY)) {
                this.createX = placement(this.screen.mapScene().mapCoordX(mouseX));
                this.createY = placement(this.screen.mapScene().mapCoordY(mouseY));
                this.placing = false;
                startDialog(UnlockShape.byName(this.shapeName));
                return true;
            }
            this.placing = false;
            return true;
        }
        if (this.pickingParent) {
            BookEntry under = this.screen.mapScene().entryAt(mouseX, mouseY);
            if (under != null && this.targetEntry != null && !under.id().equals(this.targetEntry)) {
                PacketDistributor.sendToServer(EditorEntryActionPayload.addParent(this.targetEntry.toString(), under.id().toString()));
                close();
                return true;
            }
            close();
            return true;
        }
        if (!this.open && !this.dialogOpen) { return false; }
        if (inside(mouseX, mouseY, this.panelX, this.panelY, this.panelWidth, this.panelHeight)) { return false; }
        close();
        return true;
    }

    // ── ввод с клавиатуры ────────────────────────────────────────────────────

    public boolean keyPressed(int keyCode, int modifiers) {
        if (transform.active()) { if (keyCode == GLFW.GLFW_KEY_ESCAPE) transform.close(); return true; }
        if (curves.active()) { if (keyCode == GLFW.GLFW_KEY_ESCAPE) curves.close(); return true; }
        if (settings.isOpen()) { return settings.keyPressed(keyCode); }
        if (this.dependencies.isOpen()) { return this.dependencies.keyPressed(keyCode); }
        if (this.dialogOpen) {
            if (Screen.isSelectAll(keyCode)) {
                fieldSelected = true;
                return true;
            }
            if (Screen.isCopy(keyCode) || Screen.isCut(keyCode)) {
                if (fieldSelected) {
                    net.minecraft.client.Minecraft.getInstance().keyboardHandler.setClipboard(focused == 0 ? idText : titleText);
                    if (Screen.isCut(keyCode)) clearSelectedField();
                }
                return true;
            }
            if (fieldSelected && (keyCode == GLFW.GLFW_KEY_BACKSPACE || keyCode == GLFW.GLFW_KEY_DELETE)) {
                clearSelectedField();
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_TAB || keyCode == GLFW.GLFW_KEY_LEFT || keyCode == GLFW.GLFW_KEY_RIGHT
                    || keyCode == GLFW.GLFW_KEY_HOME || keyCode == GLFW.GLFW_KEY_END) fieldSelected = false;
            if (Screen.isPaste(keyCode)) {
                String value = net.minecraft.client.Minecraft.getInstance().keyboardHandler.getClipboard();
                for (int i = 0; i < value.length(); i++) { charTyped(value.charAt(i)); }
                return true;
            }
            switch (keyCode) {
                case GLFW.GLFW_KEY_ESCAPE -> { this.dialogOpen = false; return true; }
                case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> { submit(); return true; }
                case GLFW.GLFW_KEY_TAB -> { this.focused = this.focused == 0 ? 1 : 0; return true; }
                case GLFW.GLFW_KEY_BACKSPACE -> { backspace(); return true; }
                case GLFW.GLFW_KEY_DELETE -> { forwardDelete(); return true; }
                case GLFW.GLFW_KEY_LEFT -> { moveCursor(-1); return true; }
                case GLFW.GLFW_KEY_RIGHT -> { moveCursor(1); return true; }
                case GLFW.GLFW_KEY_HOME -> { setCursor(0); return true; }
                case GLFW.GLFW_KEY_END -> { setCursor(this.focused == 0 ? this.idText.length() : this.titleText.length()); return true; }
                default -> { return true; }
            }
        }
        if (movingObject != null) {
            if (keyCode == GLFW.GLFW_KEY_ESCAPE) movingObject = null;
            return true;
        }
        if (!isOpen() && screen.editorModeEnabled() && !screen.mapScene().searchFocused()
                && screen.chapterId() != null && shortcut(keyCode)) return true;
        if (this.placing && keyCode == GLFW.GLFW_KEY_ESCAPE) { this.placing = false; return true; }
        if (this.pickingParent && keyCode == GLFW.GLFW_KEY_ESCAPE) { this.pickingParent = false; return true; }
        if (this.open) {
            switch (keyCode) {
                case GLFW.GLFW_KEY_ESCAPE, GLFW.GLFW_KEY_LEFT -> backMenu();
                case GLFW.GLFW_KEY_UP -> selectRow(-1);
                case GLFW.GLFW_KEY_DOWN -> selectRow(1);
                case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> {
                    if (this.selectedRow >= 0) {
                        runAction(this.selectedRow);
                    }
                }
            }
            return true;
        }
        return false;
    }

    private void selectRow(int delta) {
        this.selectionMouseX = this.screen.editorMouseX();
        this.selectionMouseY = this.screen.editorMouseY();
        int count = groupActions != null ? groupActions.length : entryMenu ? 9 : shapes ? SHAPES.length : objectId == null ? FIELD_ACTIONS.length : OBJECT_ACTIONS.length;
        String[] actions = groupActions != null ? groupActions : entryMenu || shapes ? null : objectId == null ? FIELD_ACTIONS : OBJECT_ACTIONS;
        for (int step = 0; step < count; step++) {
            selectedRow = selectedRow < 0 ? (delta > 0 ? 0 : count - 1) : Math.floorMod(selectedRow + delta, count);
            if (actions == null || !disabled(actions[selectedRow])) return;
        }
        selectedRow = -1;
    }

    private float placement(double value) {
        return screen.mapScene().snap(value);
    }

    public boolean charTyped(char codePoint) {
        if (settings.isOpen()) { return settings.charTyped(codePoint); }
        if (this.dependencies.isOpen()) { return this.dependencies.charTyped(codePoint); }
        if (!this.dialogOpen || Character.isISOControl(codePoint)) { return false; }
        clearSelectedField();
        String text = this.focused == 0 ? this.idText : this.titleText;
        int limit = editingText ? (focused == 0 ? 80 : 170) : this.focused == 0 ? ID_LIMIT : TITLE_LIMIT;
        int cursor = Math.min(this.focused == 0 ? this.idCursor : this.titleCursor, text.length());
        if (this.focused != 0 || editingText) {
            var change = RuneFont.insertion(text, cursor, String.valueOf(codePoint));
            if (change != null) {
                String value = text.substring(0, change.start()) + change.value() + text.substring(cursor);
                if (value.length() <= limit) {
                    if (focused == 0) idText = value;
                    else titleText = value;
                    setCursor(change.start() + change.value().length());
                }
                return true;
            }
        }
        if (text.length() >= limit) { return true; }
        String updated = text.substring(0, cursor) + codePoint + text.substring(cursor);
        if (this.focused == 0) {
            this.idText = updated;
            this.idCursor = cursor + 1;
        } else {
            this.titleText = updated;
            this.titleCursor = cursor + 1;
        }
        return true;
    }

    // ── отрисовка ────────────────────────────────────────────────────────────

    public void draw(GuiGraphics graphics) {
        if (!this.screen.editorModeEnabled() && isOpen()) { close(); }
        if (transform.active()) { drawHint(graphics, Component.literal(transform.label() + " · ").append(menuLabel("transform_hint"))); return; }
        if (curves.active()) { curves.draw(graphics); return; }
        if (modal()) beginModal(graphics);
        if (settings.isOpen()) { settings.draw(graphics); return; }
        if (this.dependencies.isOpen()) { this.dependencies.draw(graphics); return; }
        if (movingObject != null) { drawHint(graphics, menuLabel("move_hint")); return; }
        if (this.placing) { drawGhost(graphics); return; }
        if (this.dialogOpen) {
            drawDialog(graphics);
            return;
        }
        if (this.pickingParent) {
            drawHint(graphics, Component.translatable("gui.the_end_game.etericon.editor.menu.pick_parent"));
            return;
        }
        if (!this.open) {
            var map = this.screen.mapScene();
            int x = this.screen.editorMouseX();
            int y = this.screen.editorMouseY();
            if (this.screen.editorModeEnabled() && map.inMapView(x, y)) {
                tools(graphics);
                BookEntry entry = map.entryAt(x, y);
                drawCoordinates(graphics, entry == null ? map.mapCoordX(x) : entry.x(), entry == null ? map.mapCoordY(y) : entry.y());
            }
            return;
        }
        if (this.screen.editorMouseX() != this.selectionMouseX || this.screen.editorMouseY() != this.selectionMouseY) {
            this.selectedRow = -1;
        }
        screen.clearInteraction();
        if (groupActions != null) drawActions(graphics);
        else if (this.entryMenu) { drawEntryMenu(graphics); }
        else if (shapes) { drawCreateMenu(graphics); }
        else { drawActions(graphics); }
    }

    /** Полупрозрачная проекция узла, привязанная к курсору. */
    private void drawGhost(GuiGraphics graphics) {
        int mouseX = this.screen.editorMouseX();
        int mouseY = this.screen.editorMouseY();
        if (this.screen.mapScene().inMapView(mouseX, mouseY)) {
            int box = this.screen.mapScene().nodeBoxSize();
            var map = this.screen.mapScene();
            float x = placement(map.mapCoordX(mouseX));
            float y = placement(map.mapCoordY(mouseY));
            int left = (int) map.mapX(x) - box / 2;
            int top = (int) map.mapY(y) - box / 2;
            drawCoordinates(graphics, x, y);
            graphics.flush();
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 0.55F);
            EtericonAtlas.drawNode(graphics, UnlockShape.byName(this.shapeName), EntryState.AVAILABLE, left, top, box, box);
            graphics.flush();
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
            this.screen.drawBorder(graphics, left, top, box, box, 0x99FFFFFF);
        }
        drawHint(graphics, Component.translatable("gui.the_end_game.etericon.editor.menu.place_hint"));
    }

    private boolean tools(GuiGraphics graphics) {
        var map = screen.mapScene();
        if (map.overlayHovered() || screen.chapterId() == null || map.selection().dragging()) return false;
        int left = map.mapViewX() + map.mapViewWidth() - 16;
        int bottom = map.mapViewY() + map.mapViewHeight() - 2;
        String[] icons = {"↶", "↷", map.grid() == 0 ? "—" : "" + map.grid(), "?"};
        String[] labels = {"undo", "redo", "grid", "help"};
        for (int i = 0; i < icons.length; i++) {
            int x = left;
            int top = bottom - (icons.length - i) * 15;
            boolean hovered = inside(screen.editorMouseX(), screen.editorMouseY(), x, top, 14, 14);
            if (graphics == null) {
                if (!hovered) continue;
                if (i == 2) map.cycleGrid();
                else if (i < 2) map.selection().group().send(i == 0 ? Action.UNDO : Action.REDO, null, 0, 0);
                return true;
            }
            EditorTheme.button(graphics, x, top, 14, 14, hovered, i == 2 && map.grid() != 0);
            screen.drawCentered(graphics, Component.literal(icons[i]), x + 7, top + 4, 0.65F, hovered ? ACCENT : TEXT);
            if (hovered) {
                if (i == 3) {
                    var lines = List.of(menuLabel("help"), menuLabel("help_select"), menuLabel("help_move"),
                            menuLabel("help_link"), menuLabel("help_copy"), menuLabel("help_paste"), menuLabel("help_alt"), menuLabel("help_zoom"), menuLabel("help_chapter"));
                    int y = top - lines.size() * 10 - 5;
                    int width = Math.min(map.mapViewWidth(), lines.stream().mapToInt(line -> textWidth(line, 0.6F)).max().orElse(0) + 10);
                    int start = map.mapViewX() + map.mapViewWidth() - width;
                    graphics.fill(start, y, start + width, top - 1, TOOLTIP);
                    screen.drawBorder(graphics, start, y, width, top - y - 1, BORDER);
                    for (int line = 0; line < lines.size(); line++)
                        screen.drawScaledText(graphics, lines.get(line), start + 5, y + 4 + line * 10, 0.6F, TEXT, false);
                } else drawHint(graphics, menuLabel(labels[i]));
            }
        }
        return false;
    }

    private void drawCoordinates(GuiGraphics graphics, double x, double y) {
        var map = this.screen.mapScene();
        int left = map.mapViewX() + 2;
        int top = map.mapViewY() + map.mapViewHeight() - 13;
        int count = map.selection().count();
        Component text = Component.literal("X " + Math.round(x) + "   Y " + Math.round(y) + "   " + Math.round(map.zoom() * 100) + "%   ")
                .append(count > 0 ? Component.translatable("gui.the_end_game.etericon.editor.menu.selected", count) : menuLabel("quick_hint"));
        float scale = Math.min(ROW_TEXT_SCALE, (map.mapViewWidth() - 36F) / Math.max(1, screen.font().width(text)));
        graphics.fill(left, top, left + textWidth(text, scale) + 8, top + 11, TOOLTIP);
        this.screen.drawScaledText(graphics, text, left + 4, top + 3, scale, TEXT, false);
    }

    private static Component menuLabel(String key) {
        return Component.translatable("gui.the_end_game.etericon.editor.menu." + key);
    }

    private void locate(int x, int y) {
        mapX = Math.round(placement(screen.mapScene().mapCoordX(x)));
        mapY = Math.round(placement(screen.mapScene().mapCoordY(y)));
    }

    private void mapAction(String action, String value) {
        PacketDistributor.sendToServer(EditorEntryActionPayload.map(screen.chapterId(), action, mapX, mapY, value));
    }

    private EntrySelection.Group single(ResourceLocation entry, String object) {
        return new EntrySelection.Group(screen.chapterId(), entry == null ? List.of() : List.of(entry),
                object == null ? List.of() : List.of(UUID.fromString(object)));
    }

    private void copy(EntrySelection.Group group) {
        clipboard = group;
        net.minecraft.client.Minecraft.getInstance().player.displayClientMessage(menuLabel("copied"), true);
    }

    private void paste() {
        if (clipboard != null) clipboard.send(Screen.hasShiftDown() ? Action.PASTE_FREE : Action.PASTE, screen.chapterId(), mapX, mapY);
    }

    private void confirmDelete(EntrySelection.Group group) {
        deleting = group;
        open = true;
        shapes = false;
        selectedRow = -1;
        anchorX = screen.editorMouseX();
        anchorY = screen.editorMouseY();
        groupActions = CONFIRM;
    }

    private boolean shortcut(int key) {
        var map = screen.mapScene();
        var selection = map.selection();
        if (selection.dragging()) {
            if (key == GLFW.GLFW_KEY_ESCAPE) selection.clear();
            return true;
        }
        if (key == GLFW.GLFW_KEY_MINUS || key == GLFW.GLFW_KEY_EQUAL) {
            map.scrollZoom(centerX(), centerY(), key == GLFW.GLFW_KEY_MINUS ? -1 : 1);
            return true;
        }
        if (key == GLFW.GLFW_KEY_HOME) { screen.openChapter(screen.chapterId()); return true; }
        boolean ctrl = Screen.hasControlDown();
        if (key == GLFW.GLFW_KEY_ESCAPE && selection.count() > 0 || ctrl && key == GLFW.GLFW_KEY_D) {
            selection.clear();
            return true;
        }
        if (ctrl && key == GLFW.GLFW_KEY_A) { selection.all(); return true; }
        if (ctrl && (key == GLFW.GLFW_KEY_Z || key == GLFW.GLFW_KEY_Y)) {
            selection.group().send(key == GLFW.GLFW_KEY_Y || Screen.hasShiftDown() ? Action.REDO : Action.UNDO, null, 0, 0);
            return true;
        }
        if (ctrl && selection.count() == 0 && key >= GLFW.GLFW_KEY_RIGHT && key <= GLFW.GLFW_KEY_UP) return true;
        if (ctrl && selection.count() > 0) {
            int dx = key == GLFW.GLFW_KEY_LEFT ? -1 : key == GLFW.GLFW_KEY_RIGHT ? 1 : 0;
            int dy = key == GLFW.GLFW_KEY_UP ? -1 : key == GLFW.GLFW_KEY_DOWN ? 1 : 0;
            if (dx != 0 || dy != 0) {
                int step = Screen.hasShiftDown() ? 1 : Math.max(1, map.grid());
                selection.group().send(Action.MOVE, null, dx * step, dy * step);
                return true;
            }
        }
        int x = screen.editorMouseX(), y = screen.editorMouseY();
        boolean inside = map.inMapView(x, y) && !map.overlayHovered();
        if (ctrl && key == GLFW.GLFW_KEY_V && inside) {
            locate(x, y);
            paste();
            return true;
        }
        if (key != GLFW.GLFW_KEY_DELETE && !Screen.isCopy(key)) return false;
        var group = selection.group();
        if (selection.count() == 0) {
            if (!inside) return false;
            var entry = map.entryAt(x, y);
            var object = map.objectAt(x, y);
            if (entry == null && object == null) return false;
            group = entry == null ? single(null, object.id().toString()) : single(entry.id(), null);
        }
        if (key == GLFW.GLFW_KEY_DELETE) confirmDelete(group);
        else copy(group);
        return true;
    }

    private void command(String action) {
        var connection = net.minecraft.client.Minecraft.getInstance().getConnection();
        if (connection != null) connection.sendCommand("gc etericon " + action);
    }

    private void export() {
        var mc = net.minecraft.client.Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        try {
            var json = ClientEtericonData.catalog().toJson(mc.level.registryAccess());
            var path = the_end_game.init.item.etericon.editor.CatalogExport.save(mc.gameDirectory.toPath().resolve("exports"), json);
            mc.player.displayClientMessage(menuLabel("exported").copy().append(" exports/" + path.getFileName()), false);
        } catch (java.io.IOException | RuntimeException error) {
            com.mojang.logging.LogUtils.getLogger().error("Etericon export failed", error);
            mc.player.displayClientMessage(menuLabel("export_error"), false);
        }
    }

    private void runGroup(String action) {
        if (groupActions == PROGRESS) {
            progressAction = action;
            chapterTarget = screen.chapterId();
            submenu(PROGRESS_CONFIRM);
            return;
        }
        var selection = screen.mapScene().selection();
        var group = selection.group();
        if (action.startsWith("quick_")) {
            var id = targetEntry;
            close();
            settings.quick(id, switch (action) {
                case "quick_icon" -> "icon_source";
                case "quick_shape" -> "shape";
                case "quick_fill" -> "stage_fill";
                default -> "visibility";
            });
            return;
        }
        if (action.equals("chapter_new") || action.equals("chapter_text")) {
            var c = ClientEtericonData.catalog().chapter(screen.chapterId());
            if (c == null) { close(); return; }
            startDialog(UnlockShape.CIRCLE);
            chapterDialog = true;
            chapterTarget = c.id();
            if (action.equals("chapter_text")) {
                editingText = true;
                idText = oldTitle = c.title().getString();
                titleText = oldTooltip = c.subtitle().getString();
                idCursor = idText.length();
                titleCursor = titleText.length();
            }
            return;
        }
        if (action.equals("chapter_delete")) { chapterTarget = screen.chapterId(); submenu(DROP_CHAPTER); return; }
        if (action.equals("forget")) { submenu(RESET); return; }
        if (action.equals("chapter_group")) { close(); settings.chapterGroup(); return; }
        if (action.equals("chapter_icon")) { close(); settings.chapterIcon(); return; }
        if (groupActions == OPTIONS || groupActions == RESET) group = single(targetEntry, null);
        if (action.equals("resize")) { close(); transform.open(group, false); return; }
        if (action.equals("transfer")) { close(); settings.chooseChapter(group); return; }
        if (action.equals("delete_group")) { confirmDelete(group); return; }
        switch (action) {
            case "confirm_progress" -> {
                if (screen.chapterId().equals(chapterTarget)) command("study " + (progressAction.startsWith("forget") ? "forget " : "get ")
                        + (progressAction.endsWith("all") ? "all" : "category " + chapterTarget));
            }
            case "chapter_prev", "chapter_next" -> mapAction(action, "-");
            case "copy_chapter" -> net.minecraft.client.Minecraft.getInstance().keyboardHandler.setClipboard(screen.chapterId().toString());
            case "confirm_chapter" -> {
                if (screen.chapterId().equals(chapterTarget)) mapAction("chapter_delete", chapterTarget.toString());
            }
            case "larger", "smaller" -> group.send(Action.RESIZE, null, action.equals("larger") ? 4 : -4, 0);
            case "align_x", "align_y" -> group.send(action.equals("align_x") ? Action.ALIGN_X : Action.ALIGN_Y, null, 0, 0);
            case "rotate", "reverse" -> group.send(Action.ROTATE, null, action.equals("rotate") ? 15 : -15, 0);
            case "focus" -> mapAction("focus", targetEntry.toString());
            case "style" -> group.send(Action.STYLE, targetEntry, 0, 0);
            case "complete", "confirm_reset" -> command("study " + (action.equals("complete") ? "get" : "forget") + " entry " + targetEntry);
            case "confirm_delete" -> deleting.send(Action.DELETE, null, 0, 0);
            case "copy_group" -> copy(group);
            case "deselect" -> selection.clear();
            case "add_parent", "drop_parent", "add_child", "drop_child" ->
                    group.send(Action.valueOf(action.toUpperCase(Locale.ROOT)), targetEntry, 0, 0);
        }
        close();
    }

    private void backMenu() {
        if (groupActions == PROGRESS_CONFIRM) submenu(PROGRESS);
        else if (groupActions == DROP_CHAPTER) submenu(CHAPTER);
        else if (groupActions == RESET) submenu(OPTIONS);
        else if (groupActions == OPTIONS || groupActions == CHAPTER || groupActions == PROGRESS || shapes) {
            groupActions = null;
            shapes = false;
            selectedRow = -1;
        } else close();
    }

    private void submenu(String[] actions) {
        groupActions = actions;
        selectedRow = -1;
        open = true;
    }

    private boolean disabled(String action) {
        return switch (action) {
            case "from_task" -> !settings.canPasteTask();
            case "paste", "paste_free" -> clipboard == null;
            case "chapter_prev", "chapter_next" -> {
                var catalog = ClientEtericonData.catalog();
                var current = catalog.chapter(screen.chapterId());
                if (current == null) yield true;
                var group = catalog.sortedChapters().stream().filter(c -> c.layout().group().equals(current.layout().group())).toList();
                yield (action.equals("chapter_prev") ? group.getFirst() : group.getLast()) == current;
            }
            case "replace_icon" -> linkedEntry != null && ClientEtericonData.catalog().entry(linkedEntry) == null;
            case "paste_link" -> clipboard == null || clipboard.entries().size() != 1 || !clipboard.objects().isEmpty();
            case "rotate", "reverse" -> groupActions == GROUP && screen.mapScene().selection().group().objects().isEmpty();
            case "transfer" -> ClientEtericonData.catalog().chapters().size() < 2;
            case "chapter_delete" -> {
                var catalog = ClientEtericonData.catalog();
                var chapter = catalog.chapter(screen.chapterId());
                yield chapter == null || catalog.chapters().size() < 2 || !catalog.entriesFor(chapter.id()).isEmpty()
                        || !chapter.layout().objects().isEmpty();
            }
            default -> false;
        };
    }

    private void drawActions(GuiGraphics graphics) {
        String[] actions = groupActions != null ? groupActions : objectId == null ? FIELD_ACTIONS : OBJECT_ACTIONS;
        int width = groupActions == CONFIRM ? 148 : groupActions == PROGRESS_CONFIRM ? 195 : 100;
        for (String action : actions) width = Math.max(width, textWidth(menuLabel(action), ROW_TEXT_SCALE) + 24);
        width = Math.min(width, screen.mapScene().mapViewWidth() - 4);
        int height = actions.length * ROW_HEIGHT + 4;
        place(width, height);
        graphics.flush();
        drawPanel(graphics, width, height);
        for (int i = 0; i < actions.length; i++) {
            var label = menuLabel(actions[i].equals("replace_icon") && linkedEntry != null ? "linked_edit" : actions[i]);
            if (actions[i].equals("focus")) {
                var current = ClientEtericonData.catalog().chapter(screen.chapterId());
                if (current != null && targetEntry.equals(current.layout().focus())) label = menuLabel("unfocus");
            }
            if (actions[i].equals("confirm_progress")) label = label.copy().append(" · ").append(menuLabel(progressAction));
            if (actions[i].equals("confirm_delete")) label = label.copy().append(" (" + (deleting.entries().size() + deleting.objects().size()) + ")");
            row(graphics, i, actions[i], label, actions[i].contains("delete") && !actions[i].startsWith("cancel") || actions[i].equals("remove") || actions[i].startsWith("confirm_"));
        }
    }

    private void runAction(int index) {
        if (!open) return;
        if (groupActions != null) { if (!disabled(groupActions[index])) runGroup(groupActions[index]); return; }
        if (entryMenu) { runEntryAction(index); return; }
        if (shapes) { startPlacing(SHAPES[index]); return; }
        String action = (objectId == null ? FIELD_ACTIONS : OBJECT_ACTIONS)[index];
        if (disabled(action)) return;
        open = false;
        selectedRow = -1;
        switch (action) {
            case "research" -> { shapes = true; open = true; }
            case "object", "background" -> settings.openMap(action.equals("background"), mapX, mapY);
            case "from_task" -> { startDialog(UnlockShape.CIRCLE); fromTask = true; }
            case "paste" -> paste();
            case "paste_free" -> clipboard.send(Action.PASTE_FREE, screen.chapterId(), mapX, mapY);
            case "paste_link" -> mapAction("link", clipboard.entries().getFirst().toString());
            case "progress" -> submenu(PROGRESS);
            case "export" -> export();
            case "validate" -> command("validate");
            case "chapter" -> submenu(CHAPTER);
            case "home" -> screen.openChapter(screen.chapterId());
            case "transfer" -> settings.chooseChapter(single(null, objectId));
            case "resize", "angle" -> transform.open(single(null, objectId), action.equals("angle"));
            case "replace_icon" -> { if (linkedEntry != null) settings.open(linkedEntry); else settings.editObject(objectId); }
            case "move" -> movingObject = objectId;
            case "copy" -> copy(single(null, objectId));
            case "remove" -> confirmDelete(single(null, objectId));
            default -> mapAction(action, objectId);
        }
    }

    private void drawCreateMenu(GuiGraphics graphics) {
        int width = 106;
        int height = SHAPES.length * ROW_HEIGHT + 4;
        place(width, height);
        graphics.flush();
        drawPanel(graphics, width, height);
        for (int index = 0; index < SHAPES.length; index++) {
            UnlockShape shape = SHAPES[index];
            int rowY = this.panelY + 2 + index * ROW_HEIGHT;
            boolean hovered = inside(this.screen.editorMouseX(), this.screen.editorMouseY(), this.panelX + 1, rowY, width - 2, ROW_HEIGHT);
            if (this.selectedRow < 0 ? hovered : this.selectedRow == index) { EditorTheme.highlight(graphics, panelX + 1, rowY, width - 2, ROW_HEIGHT, false); }
            EtericonAtlas.drawNode(graphics, shape, EntryState.OPENED, this.panelX + 4, rowY + 1, 10, 10);
            this.screen.drawScaledText(graphics, Component.translatable(shapeKey(shape)), this.panelX + 20, rowY + 3, ROW_TEXT_SCALE, TEXT, false);
            this.screen.addClickable(this.panelX + 1, rowY, width - 2, ROW_HEIGHT, () -> startPlacing(shape));
        }
    }

    private void drawEntryMenu(GuiGraphics graphics) {
        Component bind = Component.translatable("gui.the_end_game.etericon.editor.menu.bind_parent");
        Component deps = Component.translatable("gui.the_end_game.etericon.editor.menu.dependencies");
        Component clear = Component.translatable("gui.the_end_game.etericon.editor.menu.clear_parents");
        Component delete = Component.translatable("gui.the_end_game.etericon.editor.menu.delete");
        int width = Math.max(textWidth(bind, ROW_TEXT_SCALE), Math.max(textWidth(deps, ROW_TEXT_SCALE), Math.max(textWidth(clear, ROW_TEXT_SCALE), textWidth(delete, ROW_TEXT_SCALE)))) + 24;
        Component settingsLabel = Component.translatable("gui.the_end_game.etericon.editor.configure");
        width = Math.max(width, textWidth(settingsLabel, ROW_TEXT_SCALE) + 24);
        width = Math.max(width, textWidth(menuLabel("copy"), ROW_TEXT_SCALE) + 24);
        width = Math.max(width, Math.max(textWidth(menuLabel("copy_id"), ROW_TEXT_SCALE), textWidth(menuLabel("text"), ROW_TEXT_SCALE)) + 24);
        width = Math.max(width, textWidth(menuLabel("options"), ROW_TEXT_SCALE) + 24);
        width = Math.min(width, screen.mapScene().mapViewWidth() - 4);
        int height = 9 * ROW_HEIGHT + 4;
        place(width, height);
        graphics.flush();
        drawPanel(graphics, width, height);
        row(graphics, 0, "bind", bind, false);
        row(graphics, 1, "deps", deps, false);
        row(graphics, 2, "settings", settingsLabel, false);
        row(graphics, 3, "clear", clear, true);
        row(graphics, 4, "copy", menuLabel("copy"), false);
        row(graphics, 5, "copy_id", menuLabel("copy_id"), false);
        row(graphics, 6, "text", menuLabel("text"), false);
        row(graphics, 7, "settings", menuLabel("options"), false);
        row(graphics, 8, "delete", delete, true);
    }

    private void runEntryAction(int index) {
        if (!this.open || this.targetEntry == null) { return; }
        this.open = false;
        switch (index) {
            case 0 -> this.pickingParent = true;
            case 1 -> this.dependencies.open(this.targetEntry);
            case 2 -> this.settings.open(this.targetEntry);
            case 3 -> PacketDistributor.sendToServer(EditorEntryActionPayload.clearParents(this.targetEntry.toString()));
            case 4 -> copy(single(targetEntry, null));
            case 5 -> net.minecraft.client.Minecraft.getInstance().keyboardHandler.setClipboard(targetEntry.toString());
            case 6 -> editText();
            case 7 -> submenu(OPTIONS);
            case 8 -> confirmDelete(single(targetEntry, null));
        }
    }

    private void row(GuiGraphics graphics, int index, String action, Component label, boolean danger) {
        int width = this.panelWidth;
        int rowY = this.panelY + 2 + index * ROW_HEIGHT;
        boolean hovered = inside(this.screen.editorMouseX(), this.screen.editorMouseY(), this.panelX + 1, rowY, width - 2, ROW_HEIGHT);
        boolean disabled = disabled(action);
        boolean selected = !disabled && (selectedRow < 0 ? hovered : selectedRow == index);
        if (selected) EditorTheme.highlight(graphics, panelX + 1, rowY, width - 2, ROW_HEIGHT, danger);
        int color = disabled ? TEXT_DIM : danger ? DANGER : selected ? ACCENT : TEXT;
        EditorTheme.icon(graphics, action, panelX + 5, rowY + 2, color);
        float scale = Math.min(ROW_TEXT_SCALE, (width - 21F) / Math.max(1, screen.font().width(label)));
        screen.drawScaledText(graphics, label, panelX + 17, rowY + 3, scale, color, false);
        this.screen.addClickable(this.panelX + 1, rowY, width - 2, ROW_HEIGHT, () -> runAction(index));
    }

    private void drawDialog(GuiGraphics graphics) {
        int viewX = this.screen.mapScene().mapViewX();
        int viewY = this.screen.mapScene().mapViewY();
        int viewWidth = this.screen.mapScene().mapViewWidth();
        int viewHeight = this.screen.mapScene().mapViewHeight();
        this.panelWidth = DIALOG_WIDTH;
        this.panelHeight = DIALOG_HEIGHT;
        this.panelX = viewX + Math.max(0, (viewWidth - DIALOG_WIDTH) / 2);
        this.panelY = viewY + Math.max(0, (viewHeight - DIALOG_HEIGHT) / 2);
        graphics.flush();
        drawPanel(graphics, DIALOG_WIDTH, DIALOG_HEIGHT);
        this.screen.drawCentered(graphics, chapterDialog ? menuLabel(editingText ? "chapter_text" : "chapter_new") : editingText ? menuLabel("text") : menuLabel("create"), this.panelX + DIALOG_WIDTH / 2, this.panelY + 7, TITLE_SCALE, TEXT);

        drawField(graphics, 0, editingText ? menuLabel("title") : Component.translatable("gui.the_end_game.etericon.editor.field.id"),
                editingText ? menuLabel("title") : Component.translatable("gui.the_end_game.etericon.editor.field.id_hint"),
                this.idText, this.idCursor, this.panelY + 26);
        drawField(graphics, 1, editingText ? menuLabel(chapterDialog ? "subtitle" : "tooltip") : Component.translatable("gui.the_end_game.etericon.editor.field.title"),
                editingText ? menuLabel(chapterDialog ? "subtitle" : "tooltip") : Component.translatable("gui.the_end_game.etericon.editor.field.title_hint"),
                this.titleText, this.titleCursor, this.panelY + 60);

        int buttonY = this.panelY + 95;
        int rightX = this.panelX + DIALOG_WIDTH - DIALOG_PAD - BUTTON_WIDTH;
        drawButton(graphics, this.panelX + DIALOG_PAD, buttonY, BUTTON_WIDTH, Component.translatable("gui.the_end_game.etericon.editor.ok"), false, this::submit);
        drawButton(graphics, rightX, buttonY, BUTTON_WIDTH, Component.translatable("gui.the_end_game.etericon.editor.cancel"), false, () -> this.dialogOpen = false);
    }

    private void drawField(GuiGraphics graphics, int index, Component label, Component hint, String text, int cursor, int labelY) {
        int x = this.panelX + DIALOG_PAD;
        int width = DIALOG_WIDTH - DIALOG_PAD * 2;
        this.screen.drawScaledText(graphics, label, x, labelY, LABEL_SCALE, TEXT_DIM, false);
        int boxY = labelY + 9;
        graphics.fill(x, boxY, x + width, boxY + FIELD_HEIGHT, FIELD);
        this.screen.drawBorder(graphics, x, boxY, width, FIELD_HEIGHT, this.focused == index ? ACCENT : BORDER);
        int inner = width - 8;
        int caret = Math.max(0, Math.min(cursor, text.length()));
        int scroll = 0;
        while (scroll < caret && textWidth(text.substring(scroll, caret), VALUE_SCALE) > inner) { scroll++; }
        String visible = text.substring(scroll);
        int innerX = x + 4;
        int textY = boxY + 6;
        if (fieldSelected && focused == index) graphics.fill(innerX, boxY + 2, innerX + textWidth(visible, VALUE_SCALE), boxY + FIELD_HEIGHT - 2, 0x665793BD);
        if (text.isEmpty()) {
            this.screen.drawScaledText(graphics, hint, innerX, textY, VALUE_SCALE, TEXT_DIM, false);
        } else {
            this.screen.drawScaledText(graphics, Component.literal(visible), innerX, textY, VALUE_SCALE, TEXT, false);
        }
        if (this.focused == index) {
            int caretX = innerX + textWidth(visible.substring(0, Math.max(0, caret - scroll)), VALUE_SCALE);
            graphics.fill(caretX, boxY + 3, caretX + 1, boxY + FIELD_HEIGHT - 3, TEXT);
        }
        this.screen.addClickable(x, boxY, width, FIELD_HEIGHT, () -> {
            fieldSelected = false;
            this.focused = index;
            if (index == 0) { this.idCursor = this.idText.length(); }
            else { this.titleCursor = this.titleText.length(); }
        });
    }

    private void drawButton(GuiGraphics graphics, int x, int y, int width, Component label, boolean danger, Runnable action) {
        boolean hovered = inside(this.screen.editorMouseX(), this.screen.editorMouseY(), x, y, width, BUTTON_HEIGHT);
        EditorTheme.button(graphics, x, y, width, BUTTON_HEIGHT, hovered, false);
        this.screen.drawCentered(graphics, label, x + width / 2, y + 5, BUTTON_SCALE, danger ? DANGER : TEXT);
        this.screen.addClickable(x, y, width, BUTTON_HEIGHT, action);
    }

    private void drawHint(GuiGraphics graphics, Component text) {
        int viewX = this.screen.mapScene().mapViewX();
        int viewY = this.screen.mapScene().mapViewY();
        int viewWidth = this.screen.mapScene().mapViewWidth();
        int width = textWidth(text, ROW_TEXT_SCALE) + 12;
        int x = viewX + Math.max(0, (viewWidth - width) / 2);
        int y = viewY + 4;
        graphics.flush();
        graphics.fill(x, y, x + width, y + 14, TOOLTIP);
        this.screen.drawBorder(graphics, x, y, width, 14, BORDER);
        this.screen.drawScaledText(graphics, text, x + 6, y + 4, ROW_TEXT_SCALE, TEXT, false);
    }

    private void drawPanel(GuiGraphics graphics, int width, int height) {
        EditorTheme.panel(graphics, panelX, panelY, width, height);
    }

    private void place(int width, int height) {
        int viewX = this.screen.mapScene().mapViewX();
        int viewY = this.screen.mapScene().mapViewY();
        int viewRight = viewX + this.screen.mapScene().mapViewWidth();
        int viewBottom = viewY + this.screen.mapScene().mapViewHeight();
        this.panelWidth = width;
        this.panelHeight = height;
        int preferredX = this.anchorX + width + 4 < viewRight ? this.anchorX + 4 : this.anchorX - width - 4;
        this.panelX = Math.max(viewX + 1, preferredX);
        this.panelY = Math.min(Math.max(viewY + 1, this.anchorY), Math.max(viewY + 1, viewBottom - height - 1));
    }

    // ── действия ─────────────────────────────────────────────────────────────

    private void startPlacing(UnlockShape shape) {
        this.open = false;
        this.entryMenu = false;
        this.placing = true;
        this.shapeName = shape.getSerializedName();
    }

    private void editText() {
        var entry = the_end_game.init.item.etericon.client.ClientEtericonData.catalog().entry(targetEntry);
        if (entry == null) return;
        startDialog(entry.shape());
        editingText = true;
        idText = oldTitle = entry.title().getString();
        titleText = oldTooltip = entry.tooltip().getString();
        idCursor = idText.length();
        titleCursor = titleText.length();
    }

    private void clearSelectedField() {
        if (!fieldSelected) return;
        fieldSelected = false;
        if (focused == 0) idText = "";
        else titleText = "";
        setCursor(0);
    }

    private void startDialog(UnlockShape shape) {
        fieldSelected = false;
        groupActions = null;
        chapterDialog = false;
        fromTask = false;
        editingText = false;
        this.open = false;
        this.dialogOpen = true;
        this.shapeName = shape.getSerializedName();
        this.idText = "";
        this.titleText = "";
        this.idCursor = 0;
        this.titleCursor = 0;
        this.focused = 0;
    }

    private void submit() {
        if (this.screen.chapterId() == null) { this.dialogOpen = false; return; }
        if (editingText) {
            if (idText.isBlank()) { focused = 0; return; }
            String name = oldTitle.equals(idText) ? "" : idText.strip();
            String hint = oldTooltip.equals(titleText) ? "" : "+" + titleText.strip();
            String request = name + "\n" + hint;
            if (chapterDialog) {
                if (request.length() > 230 || !screen.chapterId().equals(chapterTarget)) return;
                mapAction("chapter_text", request);
                dialogOpen = false;
                return;
            }
            if (request.length() > 256) return;
            if (!name.isEmpty() || !hint.isEmpty()) PacketDistributor.sendToServer(
                    new EditorEntryActionPayload(EditorEntryActionPayload.TEXT, targetEntry.toString(), request));
            dialogOpen = false;
            return;
        }
        String id = this.idText.trim().toLowerCase(Locale.ROOT);
        String title = this.titleText.trim();
        if (id.isEmpty()) { this.focused = 0; return; }
        if (chapterDialog) {
            if (title.isBlank()) { focused = 1; return; }
            if (screen.chapterId().equals(chapterTarget)) mapAction("chapter_new", id + " " + title);
            dialogOpen = false;
            return;
        }
        if (fromTask) {
            if (!settings.canPasteTask()) { close(); return; }
            String value = settings.taskReference() + " " + id + " " + title;
            if (value.length() > 230) { focused = 1; return; }
            mapAction("from_task", value);
            dialogOpen = false;
            return;
        }
        PacketDistributor.sendToServer(new EditorCreateEntryPayload(id, title, this.screen.chapterId().toString(), this.createX, this.createY, this.shapeName));
        this.dialogOpen = false;
    }

    private void backspace() {
        if (this.focused == 0) {
            if (this.idCursor <= 0 || this.idText.isEmpty()) { return; }
            this.idText = this.idText.substring(0, this.idCursor - 1) + this.idText.substring(this.idCursor);
            this.idCursor--;
        } else {
            if (this.titleCursor <= 0 || this.titleText.isEmpty()) { return; }
            this.titleText = this.titleText.substring(0, this.titleCursor - 1) + this.titleText.substring(this.titleCursor);
            this.titleCursor--;
        }
    }

    private void forwardDelete() {
        if (this.focused == 0) {
            if (this.idCursor >= this.idText.length()) { return; }
            this.idText = this.idText.substring(0, this.idCursor) + this.idText.substring(this.idCursor + 1);
        } else {
            if (this.titleCursor >= this.titleText.length()) { return; }
            this.titleText = this.titleText.substring(0, this.titleCursor) + this.titleText.substring(this.titleCursor + 1);
        }
    }

    private void moveCursor(int delta) {
        setCursor((this.focused == 0 ? this.idCursor : this.titleCursor) + delta);
    }

    private void setCursor(int position) {
        if (this.focused == 0) {
            this.idCursor = Math.max(0, Math.min(this.idText.length(), position));
        } else {
            this.titleCursor = Math.max(0, Math.min(this.titleText.length(), position));
        }
    }

    // ── утилиты ──────────────────────────────────────────────────────────────

    private boolean inside(int mouseX, int mouseY, int x, int y, int width, int height) {
        return this.screen.isInside(mouseX, mouseY, x, y, width, height);
    }

    private int textWidth(Component text, float scale) {
        return (int) (this.screen.font().width(text) * scale) + 1;
    }

    private int textWidth(String text, float scale) {
        return (int) (this.screen.font().width(text) * scale) + 1;
    }

    private static String shapeKey(UnlockShape shape) {
        return "gui.the_end_game.etericon.editor.shape." + shape.getSerializedName();
    }
}
