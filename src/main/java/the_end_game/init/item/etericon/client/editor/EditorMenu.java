package the_end_game.init.item.etericon.client.editor;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphics;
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
import the_end_game.init.item.etericon.client.render.EtericonAtlas;
import the_end_game.init.item.etericon.network.editor.EditConditionPayload;
import the_end_game.init.item.etericon.network.editor.EditorCreateEntryPayload;
import the_end_game.init.item.etericon.network.editor.EditorEntryActionPayload;

import java.util.Locale;

public final class EditorMenu {
    private static final int PAPER = 0xFFEFDCB4;
    private static final int PAPER_DARK = 0xFFD8BF94;
    private static final int BORDER = 0xFF7B5733;
    private static final int TEXT = 0xFF3B2A1A;
    private static final int TEXT_DIM = 0xFF8A6A45;
    private static final int DANGER = 0xFF8C2B1E;
    private static final int HOVER = 0x22000000;
    private static final int FIELD = 0xFFFFF7E6;

    private static final float ROW_TEXT_SCALE = 0.68F;
    private static final float LABEL_SCALE = 0.6F;
    private static final float VALUE_SCALE = 0.75F;
    private static final float TITLE_SCALE = 0.85F;
    private static final float BUTTON_SCALE = 0.75F;

    private static final int ROW_HEIGHT = 16;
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
    public boolean textureDrag(double x, double y, boolean release) { return settings.textureDrag(x, y, release); }
    public void conditionReply(EditConditionPayload reply) { settings.conditionReply(reply); }
    private boolean open;
    private boolean entryMenu, shapes;
    private static final String[] FIELD_ACTIONS = {"research", "object", "paste", "background"};
    private static final String[] OBJECT_ACTIONS = {"copy", "move", "larger", "smaller", "remove"};
    private String objectId, movingObject, copiedValue, copiedAction;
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
        this.dependencies = new EditorDependencies(screen);
        this.settings = new EditorSettings(screen);
    }

    public boolean isOpen() { return movingObject != null || this.open || this.dialogOpen || this.pickingParent || this.placing || this.dependencies.isOpen() || this.settings.isOpen(); }

    public void close() {
        this.open = false;
        this.dialogOpen = false;
        this.pickingParent = false;
        this.placing = false;
        this.targetEntry = null;
        movingObject = null;
        shapes = false;
        objectId = null;
        this.settings.close();
        this.dependencies.close();
    }

    public boolean mouseScrolled(double scrollY) {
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
        int mouseX = this.screen.sceneMouseX();
        int mouseY = this.screen.sceneMouseY();
        if (settings.isOpen()) { return settings.mouseClicked(button); }
        if (this.dependencies.isOpen()) {
            if (button == 1) { this.dependencies.close(); return true; }
            if (button != 0) { return false; }
            if (this.dependencies.insidePanel(mouseX, mouseY)) { return false; }
            this.dependencies.close();
            return true;
        }
        if (movingObject != null) {
            if (button == 0 && screen.mapScene().inMapView(mouseX, mouseY)) {
                locate(mouseX, mouseY);
                mapAction("move", movingObject);
            }
            movingObject = null;
            return true;
        }
        if (button == 1) {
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
        if (settings.isOpen()) { return settings.keyPressed(keyCode); }
        if (this.dependencies.isOpen()) { return this.dependencies.keyPressed(keyCode); }
        if (this.dialogOpen) {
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
        if (!isOpen() && screen.editorModeEnabled() && screen.mapScene().inMapView(screen.sceneMouseX(), screen.sceneMouseY())
                && !screen.mapScene().overlayHovered()) {
            if (Screen.isCopy(keyCode)) {
                var under = screen.mapScene().entryAt(screen.sceneMouseX(), screen.sceneMouseY());
                var object = screen.mapScene().objectAt(screen.sceneMouseX(), screen.sceneMouseY());
                if (under != null) copy("paste", under.id().toString());
                else if (object != null) copy("duplicate", screen.chapterId() + " " + object.id());
                return true;
            }
            if (Screen.isPaste(keyCode)) {
                locate(screen.sceneMouseX(), screen.sceneMouseY());
                paste();
                return true;
            }
        }
        if (this.placing && keyCode == GLFW.GLFW_KEY_ESCAPE) { this.placing = false; return true; }
        if (this.pickingParent && keyCode == GLFW.GLFW_KEY_ESCAPE) { this.pickingParent = false; return true; }
        if (this.open) {
            switch (keyCode) {
                case GLFW.GLFW_KEY_ESCAPE -> close();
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
        this.selectionMouseX = this.screen.sceneMouseX();
        this.selectionMouseY = this.screen.sceneMouseY();
        int count = entryMenu ? 6 : shapes ? SHAPES.length : objectId == null ? FIELD_ACTIONS.length : OBJECT_ACTIONS.length;
        this.selectedRow = this.selectedRow < 0 ? (delta > 0 ? 0 : count - 1) : Math.floorMod(this.selectedRow + delta, count);
    }

    private float placement(double value) {
        return Screen.hasShiftDown() ? Math.round(value / 16.0) * 16 : (float) value;
    }

    public boolean charTyped(char codePoint) {
        if (settings.isOpen()) { return settings.charTyped(codePoint); }
        if (this.dependencies.isOpen()) { return this.dependencies.charTyped(codePoint); }
        if (!this.dialogOpen || Character.isISOControl(codePoint)) { return false; }
        String text = this.focused == 0 ? this.idText : this.titleText;
        int limit = this.focused == 0 ? ID_LIMIT : TITLE_LIMIT;
        int cursor = Math.min(this.focused == 0 ? this.idCursor : this.titleCursor, text.length());
        if (this.focused != 0) {
            var change = RuneFont.insertion(text, cursor, String.valueOf(codePoint));
            if (change != null) {
                this.titleText = text.substring(0, change.start()) + change.value() + text.substring(cursor);
                this.titleCursor = change.start() + change.value().length();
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
            int x = this.screen.sceneMouseX();
            int y = this.screen.sceneMouseY();
            if (this.screen.editorModeEnabled() && map.inMapView(x, y)) {
                BookEntry entry = map.entryAt(x, y);
                drawCoordinates(graphics, entry == null ? map.mapCoordX(x) : entry.x(), entry == null ? map.mapCoordY(y) : entry.y());
            }
            return;
        }
        if (this.screen.sceneMouseX() != this.selectionMouseX || this.screen.sceneMouseY() != this.selectionMouseY) {
            this.selectedRow = -1;
        }
        if (this.entryMenu) { drawEntryMenu(graphics); }
        else if (shapes) { drawCreateMenu(graphics); }
        else { drawActions(graphics); }
    }

    /** Полупрозрачная проекция узла, привязанная к курсору. */
    private void drawGhost(GuiGraphics graphics) {
        int mouseX = this.screen.sceneMouseX();
        int mouseY = this.screen.sceneMouseY();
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

    private void drawCoordinates(GuiGraphics graphics, double x, double y) {
        var map = this.screen.mapScene();
        int left = map.mapViewX() + 2;
        int top = map.mapViewY() + map.mapViewHeight() - 13;
        Component text = Component.literal("X " + Math.round(x) + "   Y " + Math.round(y));
        graphics.fill(left, top, left + textWidth(text, ROW_TEXT_SCALE) + 8, top + 11, 0xEAEFDCB4);
        this.screen.drawScaledText(graphics, text, left + 4, top + 3, ROW_TEXT_SCALE, TEXT, false);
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

    private void copy(String action, String value) {
        copiedAction = action;
        copiedValue = value;
        net.minecraft.client.Minecraft.getInstance().player.displayClientMessage(menuLabel("copied"), true);
    }

    private void paste() {
        if (copiedValue != null) mapAction(copiedAction, copiedValue);
    }

    private void drawActions(GuiGraphics graphics) {
        String[] actions = objectId == null ? FIELD_ACTIONS : OBJECT_ACTIONS;
        int width = 110;
        for (String action : actions) width = Math.max(width, textWidth(menuLabel(action), ROW_TEXT_SCALE) + 14);
        int height = actions.length * ROW_HEIGHT + 4;
        place(width, height);
        graphics.flush();
        drawPanel(graphics, width, height);
        for (int i = 0; i < actions.length; i++) row(graphics, i, menuLabel(actions[i]), actions[i].equals("remove"));
    }

    private void runAction(int index) {
        if (!open) return;
        if (entryMenu) { runEntryAction(index); return; }
        if (shapes) { startPlacing(SHAPES[index]); return; }
        String action = (objectId == null ? FIELD_ACTIONS : OBJECT_ACTIONS)[index];
        if (action.equals("paste") && copiedValue == null) return;
        open = false;
        selectedRow = -1;
        switch (action) {
            case "research" -> { shapes = true; open = true; }
            case "object", "background" -> settings.openMap(action.equals("background"), mapX, mapY);
            case "paste" -> paste();
            case "move" -> movingObject = objectId;
            case "copy" -> copy("duplicate", screen.chapterId() + " " + objectId);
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
            boolean hovered = inside(this.screen.sceneMouseX(), this.screen.sceneMouseY(), this.panelX + 1, rowY, width - 2, ROW_HEIGHT);
            if (this.selectedRow < 0 ? hovered : this.selectedRow == index) { graphics.fill(this.panelX + 1, rowY, this.panelX + width - 1, rowY + ROW_HEIGHT, HOVER); }
            EtericonAtlas.drawNode(graphics, shape, EntryState.OPENED, this.panelX + 4, rowY + 2, 12, 12);
            this.screen.drawScaledText(graphics, Component.translatable(shapeKey(shape)), this.panelX + 20, rowY + 5, ROW_TEXT_SCALE, TEXT, false);
            this.screen.addClickable(this.panelX + 1, rowY, width - 2, ROW_HEIGHT, () -> startPlacing(shape));
        }
    }

    private void drawEntryMenu(GuiGraphics graphics) {
        Component bind = Component.translatable("gui.the_end_game.etericon.editor.menu.bind_parent");
        Component deps = Component.translatable("gui.the_end_game.etericon.editor.menu.dependencies");
        Component clear = Component.translatable("gui.the_end_game.etericon.editor.menu.clear_parents");
        Component delete = Component.translatable("gui.the_end_game.etericon.editor.menu.delete");
        int width = Math.max(textWidth(bind, ROW_TEXT_SCALE), Math.max(textWidth(deps, ROW_TEXT_SCALE), Math.max(textWidth(clear, ROW_TEXT_SCALE), textWidth(delete, ROW_TEXT_SCALE)))) + 14;
        Component settingsLabel = Component.translatable("gui.the_end_game.etericon.editor.configure");
        width = Math.max(width, textWidth(settingsLabel, ROW_TEXT_SCALE) + 14);
        width = Math.max(width, textWidth(menuLabel("copy"), ROW_TEXT_SCALE) + 14);
        int height = 6 * ROW_HEIGHT + 4;
        place(width, height);
        graphics.flush();
        drawPanel(graphics, width, height);
        row(graphics, 0, bind, false);
        row(graphics, 1, deps, false);
        row(graphics, 2, settingsLabel, false);
        row(graphics, 3, clear, true);
        row(graphics, 4, menuLabel("copy"), false);
        row(graphics, 5, delete, true);
    }

    private void runEntryAction(int index) {
        if (!this.open || this.targetEntry == null) { return; }
        this.open = false;
        switch (index) {
            case 0 -> this.pickingParent = true;
            case 1 -> this.dependencies.open(this.targetEntry);
            case 2 -> this.settings.open(this.targetEntry);
            case 3 -> PacketDistributor.sendToServer(EditorEntryActionPayload.clearParents(this.targetEntry.toString()));
            case 4 -> copy("paste", targetEntry.toString());
            case 5 -> PacketDistributor.sendToServer(EditorEntryActionPayload.delete(this.targetEntry.toString()));
        }
    }

    private void row(GuiGraphics graphics, int index, Component label, boolean danger) {
        int width = this.panelWidth;
        int rowY = this.panelY + 2 + index * ROW_HEIGHT;
        boolean hovered = inside(this.screen.sceneMouseX(), this.screen.sceneMouseY(), this.panelX + 1, rowY, width - 2, ROW_HEIGHT);
        if (this.selectedRow < 0 ? hovered : this.selectedRow == index) { graphics.fill(this.panelX + 1, rowY, this.panelX + width - 1, rowY + ROW_HEIGHT, HOVER); }
        boolean disabled = !entryMenu && objectId == null && index == 2 && copiedValue == null;
        this.screen.drawScaledText(graphics, label, this.panelX + 6, rowY + 5, ROW_TEXT_SCALE, disabled ? TEXT_DIM : danger ? DANGER : TEXT, false);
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
        this.screen.drawCentered(graphics, Component.translatable("gui.the_end_game.etericon.editor.menu.create"), this.panelX + DIALOG_WIDTH / 2, this.panelY + 7, TITLE_SCALE, TEXT);

        drawField(graphics, 0, Component.translatable("gui.the_end_game.etericon.editor.field.id"),
                Component.translatable("gui.the_end_game.etericon.editor.field.id_hint"),
                this.idText, this.idCursor, this.panelY + 26);
        drawField(graphics, 1, Component.translatable("gui.the_end_game.etericon.editor.field.title"),
                Component.translatable("gui.the_end_game.etericon.editor.field.title_hint"),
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
        this.screen.drawBorder(graphics, x, boxY, width, FIELD_HEIGHT, this.focused == index ? BORDER : PAPER_DARK);
        int inner = width - 8;
        int caret = Math.max(0, Math.min(cursor, text.length()));
        int scroll = 0;
        while (scroll < caret && textWidth(text.substring(scroll, caret), VALUE_SCALE) > inner) { scroll++; }
        String visible = text.substring(scroll);
        int innerX = x + 4;
        int textY = boxY + 6;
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
            this.focused = index;
            if (index == 0) { this.idCursor = this.idText.length(); }
            else { this.titleCursor = this.titleText.length(); }
        });
    }

    private void drawButton(GuiGraphics graphics, int x, int y, int width, Component label, boolean danger, Runnable action) {
        boolean hovered = inside(this.screen.sceneMouseX(), this.screen.sceneMouseY(), x, y, width, BUTTON_HEIGHT);
        graphics.fill(x, y, x + width, y + BUTTON_HEIGHT, hovered ? PAPER_DARK : FIELD);
        this.screen.drawBorder(graphics, x, y, width, BUTTON_HEIGHT, BORDER);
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
        graphics.fill(x, y, x + width, y + 14, 0xF0EFDCB4);
        this.screen.drawBorder(graphics, x, y, width, 14, BORDER);
        this.screen.drawScaledText(graphics, text, x + 6, y + 4, ROW_TEXT_SCALE, TEXT, false);
    }

    private void drawPanel(GuiGraphics graphics, int width, int height) {
        graphics.fill(this.panelX, this.panelY, this.panelX + width, this.panelY + height, PAPER);
        graphics.fill(this.panelX, this.panelY, this.panelX + width, this.panelY + 1, PAPER_DARK);
        this.screen.drawBorder(graphics, this.panelX, this.panelY, width, height, BORDER);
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

    private void startDialog(UnlockShape shape) {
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
        String id = this.idText.trim().toLowerCase(Locale.ROOT);
        String title = this.titleText.trim();
        if (id.isEmpty()) { this.focused = 0; return; }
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
