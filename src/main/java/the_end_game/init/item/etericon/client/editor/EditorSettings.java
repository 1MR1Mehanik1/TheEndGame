package the_end_game.init.item.etericon.client.editor;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;
import the_end_game.init.item.etericon.book.BookEntry;
import the_end_game.init.item.etericon.book.EntryVisibility;
import the_end_game.init.item.etericon.book.BookIcon;
import the_end_game.init.item.etericon.book.BookPage;
import the_end_game.init.item.etericon.book.EntryState;
import the_end_game.init.item.etericon.book.UnlockCondition;
import the_end_game.init.item.etericon.book.StageFill;
import the_end_game.init.item.etericon.book.UnlockShape;
import the_end_game.init.item.etericon.client.ClientEtericonData;
import the_end_game.init.item.etericon.client.EtericonScreen;
import the_end_game.init.item.etericon.client.render.EtericonAtlas;
import the_end_game.init.item.etericon.editor.TextureSelection;
import the_end_game.init.item.etericon.network.editor.ConditionCatalogPayload;
import the_end_game.init.item.etericon.network.editor.EditConditionPayload;
import the_end_game.init.item.etericon.network.editor.EditPagesPayload;
import the_end_game.init.item.etericon.network.editor.EditorEntryActionPayload;
import the_end_game.init.item.theory.PageTheory;
import the_end_game.init.item.theory.research.TheoryResearchRegistry;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class EditorSettings {
    private the_end_game.init.item.etericon.client.editor.pages.PageEditor pagesEditor;
    private java.util.function.Consumer<BookIcon> imageChoice;

    private void pages(int index) {
        pagesEditor = new the_end_game.init.item.etericon.client.editor.pages.PageEditor(this, screen,
                ClientEtericonData.catalog().entry(entryId), stage, index);
    }

    public void finishPages() { pagesEditor = null; imageChoice = null; select(""); }

    private BookIcon editingImage;

    public void pageImage(BookIcon icon, java.util.function.Consumer<BookIcon> choice) {
        editingImage = icon;
        imageChoice = choice;
        select("icon_source");
    }

    private boolean editingPages() { return pagesEditor != null && imageChoice == null; }

    void pagesReply(EditPagesPayload payload) { if (pagesEditor != null) pagesEditor.reply(payload); }

    private static final String PREFIX = "gui.the_end_game.etericon.editor.";
    private static final String[] TYPES = {"research", "item", "craft", "kill", "study", "theory", "advancement"};
    private static final int WIDTH = 236;
    private static final int HEIGHT = 154;
    private static final int ROWS = 6;
    private final EtericonScreen screen;
    private ResourceLocation entryId;
    private int x, y, stage, offset, total;
    private String mode = "";
    private int taskIndex = -1;
    private ResourceLocation taskSource;
    private int sourceStage, sourceRow;
    private UnlockCondition copiedTask;

    private void copyTask(int row, UnlockCondition task) {
        taskSource = entryId;
        sourceStage = stage;
        sourceRow = row;
        copiedTask = task;
        Minecraft.getInstance().player.displayClientMessage(tr("menu.copied"), true);
    }

    String taskReference() { return taskSource + " " + sourceStage + " " + sourceRow; }

    boolean canPasteTask() {
        if (taskSource == null) return false;
        var source = ClientEtericonData.catalog().entry(taskSource);
        if (source == null || sourceStage > source.stages().size()) return false;
        var rows = sourceStage == 0 ? source.unlocks() : source.stages().get(sourceStage - 1);
        return sourceRow < rows.size() && rows.get(sourceRow).equals(copiedTask);
    }
    private String removalVersion;
    private String query = "";
    private String quantity = "1";
    private boolean editingAmount;
    private List<Choice> choices;
    private ConditionForm form;
    private TexturePicker texture;
    private List<ResourceLocation> textures;
    private boolean textureError;

    void conditionReply(EditConditionPayload reply) {
        if (form != null) form.reply(reply);
    }

    void finishForm() {
        form = null;
        select("");
    }

    String conditionName(int stage, int index) {
        var entry = ClientEtericonData.catalog().entry(entryId);
        if (entry == null || stage > entry.stages().size()) return "";
        var tasks = stage == 0 ? entry.unlocks() : entry.stages().get(stage - 1);
        if (index < 0 || index >= tasks.size()) return "";
        if (tasks.get(index) instanceof UnlockCondition.Study goal) return screen.targetName(goal.target()).getString();
        if (tasks.get(index) instanceof UnlockCondition.Kill goal) return screen.targetName(goal.entity()).getString();
        return "";
    }

    private void details(boolean kill, int index, int count) {
        form = new ConditionForm(this, entryId, stage, index, kill, count);
    }

    private record Choice(String id, Component label, ItemStack stack) {}

    EditorSettings(EtericonScreen screen) { this.screen = screen; }

    private boolean mapEdit, background, chapterIcon;
    private the_end_game.init.item.etericon.book.ChapterLayout.Decoration editingObject;

    void editObject(String id) {
        openMap(false, 0, 0);
        editingObject = ClientEtericonData.catalog().chapter(screen.chapterId()).layout().objects().stream()
                .filter(o -> o.id().toString().equals(id)).findFirst().orElse(null);
        if (editingObject == null || editingObject.link() != null) close();
    }
    private EntrySelection.Group transfer;

    void chooseChapter(EntrySelection.Group group) {
        openMap(false, 0, 0);
        transfer = group;
        select("transfer");
    }

    void chapterGroup() {
        openMap(false, 0, 0);
        select("chapter_group");
    }

    void chapterIcon() {
        openMap(false, 0, 0);
        chapterIcon = true;
    }
    private int mapX, mapY;

    boolean isOpen() { return entryId != null || mapEdit; }

    void openMap(boolean background, int x, int y) {
        close();
        mapEdit = true;
        this.background = background;
        mapX = x;
        mapY = y;
        select("icon_source");
    }

    private void saveMap(String action, String value) {
        if (chapterIcon) action = "chapter_" + action;
        if (editingObject != null) {
            action = "replace_" + action;
            value = editingObject.id() + " " + value;
        }
        var packet = EditorEntryActionPayload.map(screen.chapterId(), action, mapX, mapY, value);
        if (packet.parentId().length() > 256) {
            Minecraft.getInstance().player.displayClientMessage(tr("icon_error"), true);
            return;
        }
        PacketDistributor.sendToServer(packet);
        close();
    }

    void quick(ResourceLocation id, String type) {
        open(id);
        select(type);
    }

    void open(ResourceLocation id) {
        entryId = id;
        stage = 0;
        select("");
    }

    void close() {
        pagesEditor = null;
        imageChoice = null;
        texture = null;
        textures = null;
        form = null;
        entryId = null;
        mapEdit = false;
        chapterIcon = false;
        editingObject = null;
        transfer = null;
        choices = null;
    }

    private void select(String type) {
        texture = null;
        textureError = false;
        mode = type;
        taskIndex = -1;
        removalVersion = type.equals("remove_stage") ? ClientEtericonData.version() : null;
        query = "";
        quantity = "1";
        editingAmount = type.equals("research");
        offset = 0;
        choices = null;
    }

    private void back() {
        if (texture != null) { texture = null; }
        else if (mode.equals("icon") || textureList()) { select("icon_source"); }
        else if (imageChoice != null) { imageChoice = null; select(""); }
        else if (mode.isEmpty() || mapEdit) { close(); }
        else { select(""); }
    }

    void scroll(int delta) {
        if (editingPages()) { pagesEditor.scroll(delta); return; }
        if (texture != null) { texture.scroll(delta); return; }
        if (form != null) { form.scroll(delta); return; }
        offset = Math.clamp(offset + delta, 0, Math.max(0, total - ROWS));
    }

    boolean mouseClicked(int button) {
        if (editingPages()) {
            if (button == 1) pagesEditor.back();
            return button != 0 || !inside(0, 0, WIDTH, HEIGHT);
        }
        if (imageChoice != null && !inside(0, 0, WIDTH, HEIGHT)) { back(); return true; }
        if (texture != null && button == 0 && texture.press()) return true;
        if (form != null) {
            if (button == 1) form.back();
            return button != 0 || !inside(0, 0, WIDTH, HEIGHT);
        }
        if (button == 1) { back(); return true; }
        if (!inside(0, 0, WIDTH, HEIGHT)) { close(); return true; }
        return button != 0;
    }

    boolean keyPressed(int key) {
        if (editingPages()) { pagesEditor.key(key); return true; }
        if (texture != null && key != GLFW.GLFW_KEY_ESCAPE) { texture.key(key); return true; }
        if (form != null) { form.key(key); return true; }
        if (key == GLFW.GLFW_KEY_ESCAPE) { back(); }
        else if (key == GLFW.GLFW_KEY_DOWN) { scroll(1); }
        else if (key == GLFW.GLFW_KEY_UP) { scroll(-1); }
        else if (key == GLFW.GLFW_KEY_TAB && counted() && !mode.equals("research")) { editingAmount = !editingAmount; }
        else if (key == GLFW.GLFW_KEY_BACKSPACE) {
            if (editingAmount && !quantity.isEmpty()) { quantity = quantity.substring(0, quantity.length() - 1); }
            if (!editingAmount && !query.isEmpty()) { query = query.substring(0, query.length() - 1); choices = null; offset = 0; }
        } else if (Screen.isPaste(key)) {
            String value = Minecraft.getInstance().keyboardHandler.getClipboard();
            for (int i = 0; i < Math.min(value.length(), 192); i++) { charTyped(value.charAt(i)); }
        } else if ((key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) && choices != null && choices.size() == 1) {
            choose(choices.getFirst());
        }
        return true;
    }

    boolean charTyped(char c) {
        if (editingPages()) { pagesEditor.type(c); return true; }
        if (texture != null) { texture.type(c); return true; }
        if (form != null) { form.type(c); return true; }
        if (mode.isEmpty() || Character.isISOControl(c)) { return true; }
        if (editingAmount) {
            if (c >= '0' && c <= '9' && quantity.length() < 7) { quantity += c; }
        } else if (query.length() < 192) {
            query += c;
            choices = null;
            offset = 0;
        }
        return true;
    }

    private boolean counted() { return mode.equals("item") || mode.equals("kill") || mode.equals("research"); }

    private void send(String action, int amount, String value) {
        String request = action + " " + stage + " " + amount + " " + value;
        if (request.length() > 256 || entryId.toString().length() > 128) { return; }
        PacketDistributor.sendToServer(new EditorEntryActionPayload(EditorEntryActionPayload.CONFIGURE, entryId.toString(), request));
    }

    private void choose(Choice choice) {
        if (textureList()) { openTexture(ResourceLocation.parse(choice.id), null); return; }
        int amount = counted() ? Integer.parseInt("0" + quantity) : 1;
        if (amount < 1) { return; }
        if (mode.equals("chapter_group")) { saveMap("chapter_group", choice.id); return; }
        if (transfer != null) {
            transfer.send(the_end_game.init.item.etericon.network.editor.MapEditPayload.Action.TRANSFER,
                    ResourceLocation.parse(choice.id), 0, 0);
            screen.mapScene().selection().clear();
            close();
            return;
        }
        if (imageChoice != null) {
            imageChoice.accept(new BookIcon.ItemIcon(choice.stack.copy(), 16, 16));
            imageChoice = null;
            select("");
            return;
        }
        if (mapEdit) { saveMap("item", choice.id); return; }
        send(taskIndex < 0 ? mode : "edit:" + taskIndex + ":" + mode, amount, choice.id);
        select("");
    }

    private Component hoverHint;

    void draw(GuiGraphics g) {
        hoverHint = null;
        contents(g);
        if (hoverHint == null) return;
        var font = screen.font();
        var lines = font.split(hoverHint, 296);
        int width = Math.min(210, (int) Math.ceil(font.width(hoverHint) * 0.62) + 10);
        int height = lines.size() * 7 + 7;
        int left = Math.clamp(screen.editorMouseX() + 4, x, x + WIDTH - width);
        int top = screen.editorMouseY() + 9;
        if (top + height > y + HEIGHT) top = screen.editorMouseY() - height - 4;
        g.pose().pushPose();
        g.pose().translate(left, top, 180);
        g.fill(0, 0, width, height, EditorTheme.TOOLTIP);
        g.pose().translate(4, 4, 1);
        g.pose().scale(0.62F, 0.62F, 1);
        for (int i = 0; i < lines.size(); i++) g.drawString(font, lines.get(i), 0, i * 11, EditorTheme.TEXT, false);
        g.pose().popPose();
    }

    private void contents(GuiGraphics g) {
        BookEntry entry = mapEdit ? null : ClientEtericonData.catalog().entry(entryId);
        if (!mapEdit && entry == null) { close(); return; }
        var map = screen.mapScene();
        x = map.mapViewX() + (map.mapViewWidth() - WIDTH) / 2;
        y = map.mapViewY() + (map.mapViewHeight() - HEIGHT) / 2;
        if (!mapEdit) stage = Math.min(stage, entry.stages().size());
        EditorTheme.panel(g, x, y, WIDTH, HEIGHT);
        g.fill(x + 2, y + 2, x + WIDTH - 1, y + 19, EditorTheme.FIELD);
        screen.clearInteraction();
        if (editingPages()) { pagesEditor.draw(g, x, y); return; }
        if (texture != null) { texture.draw(g, x, y); return; }
        if (form != null) { form.draw(g); return; }
        if (mapEdit) {
            label(g, tr(editingObject != null ? "menu.replace_icon" : mode.equals("chapter_group") ? "menu.chapter_group" : transfer != null ? "menu.transfer" : chapterIcon ? "menu.chapter_icon" : background ? "menu.background" : "menu.object"), 7, 7, 154);
            button(g, 168, 4, 62, tr("back"), this::back);
            if (!mode.equals("icon_source")) { picker(g); return; }
            if (editingObject != null) { iconSource(g, editingObject.icon()); return; }
            if (chapterIcon) { iconSource(g, ClientEtericonData.catalog().chapter(screen.chapterId()).icon()); return; }
            if (background) button(g, 6, 25, 224, tr("menu.reset"), () -> saveMap("reset", "-"));
            else button(g, 6, 25, 224, tr("icon_item"), () -> select("icon"));
            button(g, 6, 43, 224, tr("icon_texture"), () -> select("texture"));
            button(g, 6, 61, 224, tr("icon_atlas"), () -> select("atlas"));
            return;
        }
        label(g, entry.title(), 7, 7, 154);
        button(g, 168, 4, 62, tr(mode.isEmpty() ? "dep.done" : "back"), this::back);
        if (removalVersion != null && !removalVersion.equals(ClientEtericonData.version())) { select(""); }
        if (mode.equals("icon_source")) { iconSource(g, imageChoice != null ? editingImage : entry.icon()); }
        else if (mode.equals("visibility")) { visibilityPicker(g, entry); }
        else if (mode.equals("stage_fill")) { fillPicker(g, entry); }
        else if (removalVersion != null) { confirmRemoval(g, entry); }
        else if (mode.isEmpty()) { overview(g, entry); }
        else { picker(g); }
    }

    private void visibilityPicker(GuiGraphics g, BookEntry entry) {
        label(g, tr("visibility"), 7, 21, 220);
        int row = 33;
        for (EntryVisibility visibility : EntryVisibility.values()) {
            if (visibility == EntryVisibility.HIDDEN_UNTIL && entry.hiddenUntil().isEmpty() && entry.visibility() != visibility) continue;
            String id = visibility.getSerializedName();
            var title = Component.literal(entry.visibility() == visibility ? "✓ " : "").append(tr("visibility." + id));
            button(g, 6, row, 224, title, () -> {
                send("visibility", 1, id);
                select("");
            });
            row += 17;
        }
        label(g, tr("visibility.hint"), 7, 138, 222);
    }

    private void fillPicker(GuiGraphics g, BookEntry entry) {
        int frame = (int) (net.minecraft.Util.getMillis() / 40 % 100);
        int percent = Math.clamp(frame * 2 - 25, 0, 100);
        if (frame > 75) percent = (100 - frame) * 4;
        for (StageFill fill : StageFill.values()) {
            int left = 6 + (fill.ordinal() % 2) * 113;
            int top = 23 + (fill.ordinal() / 2) * 21;
            int preview = inside(left, top - 3, 110, 19) ? 50 : percent;
            EtericonAtlas.drawStageProgress(g, entry.shape(), fill, x + left, y + top - 3, 19, preview, 100);
            var title = Component.literal(entry.stageFill() == fill ? "✓ " : "").append(tr("fill." + fill.id()));
            button(g, left + 21, top, 89, title, () -> {
                send("stage_fill", 1, fill.id());
                select("");
            });
        }
    }

    private void editTask(UnlockCondition goal, int index) {
        switch (goal) {
            case UnlockCondition.Research points -> { select("research"); quantity = Integer.toString(points.points()); }
            case UnlockCondition.Item item -> { select("item"); quantity = Integer.toString(item.count()); }
            case UnlockCondition.Kill kill -> { select("kill"); quantity = Integer.toString(kill.count()); }
            case UnlockCondition.Study study -> select("study");
            case UnlockCondition.Advancement advancement -> select("advancement");
            case UnlockCondition.Theory theory -> select("theory");
            case UnlockCondition.Craft craft -> select("craft");
            default -> { return; }
        }
        taskIndex = index;
    }

    private void overview(GuiGraphics g, BookEntry entry) {
        button(g, 6, 21, 60, tr("icon"), () -> select("icon_source"));
        button(g, 69, 21, 60, tr("shape"), () -> select("shape"));
        EtericonAtlas.drawNode(g, entry.shape(), EntryState.AVAILABLE, x + 136, y + 19, 17, 17);
        EtericonAtlas.drawFittedIcon(g, entry.icon(), x + 139, y + 22, 11);
        int last = entry.stages().size();
        if (stage > 0) { button(g, 6, 39, 16, Component.literal("<"), () -> { stage--; offset = 0; }); }
        label(g, stage == 0 ? tr("opening") : Component.translatable("gui.the_end_game.etericon.stage", stage, last), 26, 42, 63);
        if (stage < last) { button(g, 91, 39, 16, Component.literal(">"), () -> { stage++; offset = 0; }); }
        else { button(g, 91, 39, 16, Component.literal("+"), () -> send("append", 0, "new")); }
        button(g, 111, 39, 58, tr("task"), () -> select("task"));
        button(g, 172, 39, 58, tr("pages.open"), () -> pages(-1));
        List<UnlockCondition> tasks = stage == 0 ? entry.unlocks() : entry.stages().get(stage - 1);
        List<BookPage> pages = stage == 0 ? List.of() : entry.stagePages().get(stage - 1);
        total = tasks.size() + pages.size();
        scroll(0);
        for (int i = offset; i < Math.min(total, offset + ROWS); i++) {
            int row = 56 + (i - offset) * 13;
            boolean task = i < tasks.size();
            int index = task ? i : i - tasks.size();
            if (task) {
                UnlockCondition goal = tasks.get(index);
                boolean editable = goal instanceof UnlockCondition.Study || goal instanceof UnlockCondition.Kill;
                button(g, 6, row, editable ? 116 : 159, screen.unlockLine(goal, ClientEtericonData.progress()), () -> editTask(goal, index));
                button(g, 167, row, 14, Component.literal("C"), () -> copyTask(index, goal));
                if (editable) button(g, 124, row, 41, tr("details"), () ->
                        details(goal instanceof UnlockCondition.Kill, index, goal instanceof UnlockCondition.Kill k ? k.count() : 1));
            }
            else {
                var id = pages.get(index).id();
                button(g, 6, row, 174, Component.literal("#" + (index + 1) + "  " + (id == null ? tr("inline").getString() : id)), () -> pages(index));
            }
            String prefix = task ? "task_" : "page_";
            if (index > 0) button(g, 182, row, 14, Component.literal("↑"), () -> send(prefix + "up", index, "row"));
            if (index + 1 < (task ? tasks.size() : pages.size()))
                button(g, 197, row, 14, Component.literal("↓"), () -> send(prefix + "down", index, "row"));
            button(g, 213, row, 17, Component.literal("-"), () -> send(task ? "remove" : "unpage", index, "remove"));
        }
        if (stage > 0) {
            button(g, 158, 21, 72, tr("remove_stage"), () -> select("remove_stage"));
        }
        button(g, 119, 136, 111, tr("visibility"), () -> select("visibility"));
        button(g, 6, 136, 110, tr("stage_fill").copy().append(" · ").append(tr("fill." + entry.stageFill().id())), () -> select("stage_fill"));
    }

    private void confirmRemoval(GuiGraphics g, BookEntry entry) {
        int count = entry.stages().size();
        int tasks = entry.stages().get(stage - 1).size();
        int pages = entry.stagePages().get(stage - 1).size();
        label(g, Component.translatable(PREFIX + "confirm_stage", stage), 14, 43, 208);
        label(g, Component.translatable(PREFIX + "stage_contents", tasks, pages), 14, 62, 208);
        button(g, 14, 101, 98, tr("cancel"), this::back);
        button(g, 124, 101, 98, tr("remove_stage"), () -> {
            if (removalVersion == null) { return; }
            send("remove_stage", count, removalVersion);
            select("");
        });
    }

    private boolean textureList() { return mode.equals("texture") || mode.equals("atlas"); }

    private void iconSource(GuiGraphics g, BookIcon icon) {
        button(g, 6, 25, 224, tr("icon_item"), () -> select("icon"));
        button(g, 6, 43, 224, tr("icon_texture"), () -> select("texture"));
        button(g, 6, 61, 224, tr("icon_atlas"), () -> select("atlas"));
        EtericonAtlas.drawFittedIcon(g, icon, x + 10, y + 85, 32);
        if (icon instanceof BookIcon.AtlasIcon atlas)
            button(g, 51, 93, 179, tr("icon_edit"), () -> openTexture(atlas.texture(), atlas));
        if (icon instanceof BookIcon.TextureIcon image)
            button(g, 51, 93, 179, tr("icon_edit"), () -> openTexture(image.texture(), null));
        if (textureError) label(g, tr("icon_error"), 7, 136, 222);
    }

    private void openTexture(ResourceLocation id, BookIcon.AtlasIcon previous) {
        textureError = false;
        try {
            texture = new TexturePicker(this, screen, id, !mode.equals("texture"), previous);
        } catch (java.io.IOException | IllegalArgumentException error) {
            textureError = true;
        }
    }

    void returnFromTexture() { texture = null; }

    void saveTexture(TextureSelection selection) {
        if (!selection.valid()) return;
        if (imageChoice != null) {
            imageChoice.accept(selection.icon());
            imageChoice = null;
            select("");
            return;
        }
        if (mapEdit) { saveMap(background ? "background" : "texture", selection.encode()); return; }
        send("texture", 1, selection.encode());
        select("");
    }

    boolean textureDrag(double mx, double my, boolean release) {
        return texture != null && texture.drag(mx, my, release);
    }

    private void picker(GuiGraphics g) {
        if (mode.equals("task")) {
            if (canPasteTask()) button(g, 6, 134, 224, tr("menu.task_paste").copy().append(" · ")
                    .append(EtericonScreen.unlockText(copiedTask, ClientEtericonData.progress())), () -> {
                if (canPasteTask()) PacketDistributor.sendToServer(new EditorEntryActionPayload(EditorEntryActionPayload.CONFIGURE,
                        entryId.toString(), "paste_task " + stage + " " + taskReference()));
                select("");
            });
            for (int i = 0; i < TYPES.length; i++) {
                String type = TYPES[i];
                button(g, 6, 22 + i * 16, 224, tr("type." + type), () -> select(type));
            }
            return;
        }
        if (!mode.equals("research")) {
            button(g, 6, 22, counted() ? 147 : 224,
                    query.isEmpty() ? tr("dep.search") : Component.literal(query + (editingAmount ? "" : "_")), () -> editingAmount = false);
        }
        if (counted()) {
            button(g, 156, 22, 74, Component.literal("x " + quantity + (editingAmount ? "_" : "")), () -> editingAmount = true);
        }
        if (choices == null) { choices = search(); }
        total = choices.size();
        scroll(0);
        if (total == 0) { label(g, tr("dep.empty"), 8, 48, 205); }
        for (int i = offset; i < Math.min(total, offset + ROWS); i++) {
            Choice choice = choices.get(i);
            int row = 40 + (i - offset) * 16;
            if (textureList()) button(g, 6, row, 224, choice.label, () -> choose(choice));
            else button(g, 22, row, 208, choice.label, () -> choose(choice));
            if (!choice.stack.isEmpty()) { screen.drawStack(g, choice.stack, x + 7, y + row + 1, 11); }
            if (mode.equals("shape")) { EtericonAtlas.drawNode(g, UnlockShape.byName(choice.id), EntryState.AVAILABLE, x + 6, y + row, 13, 13); }
        }
        label(g, Component.literal((total == 0 ? 0 : offset + 1) + " / " + total), 7, 139, 62);
        if (textureList()) {
            label(g, tr(textureError ? "icon_error" : "icon_search"), 67, 139, 162);
        } else if (mode.equals("study") || mode.equals("kill")) {
            button(g, 77, 137, 153, tr("new_condition"), () -> details(mode.equals("kill"), taskIndex,
                    Math.max(1, Integer.parseInt("0" + quantity))));
        } else label(g, tr(counted() ? "amount_hint" : "select_hint"), 67, 139, 162);
    }

    private List<Choice> search() {
        List<Choice> rows = new ArrayList<>();
        switch (mode) {
            case "chapter_group" -> {
                String name = query.strip();
                if (name.length() <= 48 && !name.isEmpty() && !name.equals("-"))
                    rows.add(new Choice(name, Component.literal("+ " + name), ItemStack.EMPTY));
                rows.add(new Choice("-", tr("menu.ungroup"), ItemStack.EMPTY));
                ClientEtericonData.catalog().sortedChapters().stream().map(c -> c.layout().group())
                        .filter(group -> !group.isBlank() && !group.equals(name) && group.toLowerCase(Locale.ROOT).contains(name.toLowerCase(Locale.ROOT)))
                        .distinct().forEach(group -> rows.add(new Choice(group, Component.literal(group), ItemStack.EMPTY)));
            }
            case "transfer" -> {
                for (var chapter : ClientEtericonData.catalog().sortedChapters()) {
                    if (!chapter.id().equals(transfer.chapter())) add(rows, chapter.id(), chapter.title(), ItemStack.EMPTY);
                }
            }
            case "texture", "atlas" -> {
                if (textures == null) textures = Minecraft.getInstance().getResourceManager()
                        .listResources("textures", TextureSelection::validPath).keySet().stream()
                        .sorted(java.util.Comparator.comparing((ResourceLocation id) -> !id.getNamespace().equals("the_end_game"))
                                .thenComparing(ResourceLocation::toString)).toList();
                String filter = query.strip().toLowerCase(Locale.ROOT);
                for (var id : textures) {
                    if (!id.toString().contains(filter)) continue;
                    String path = id.getNamespace() + ":" + id.getPath().substring(9);
                    if (screen.font().width(path) > 343) path = "…" + screen.font().plainSubstrByWidth(path, 332, true);
                    rows.add(new Choice(id.toString(), Component.literal(path), ItemStack.EMPTY));
                }
            }
            case "icon", "item", "craft" -> BuiltInRegistries.ITEM.forEach(item -> {
                if (item != Items.AIR) {
                    ItemStack stack = item.getDefaultInstance();
                    add(rows, BuiltInRegistries.ITEM.getKey(item), stack.getHoverName(), stack);
                }
            });
            case "shape" -> {
                for (UnlockShape shape : UnlockShape.values()) {
                    String name = shape.getSerializedName();
                    if (matches(name, tr("shape." + name))) { rows.add(new Choice(name, tr("shape." + name), ItemStack.EMPTY)); }
                }
            }
            case "research" -> rows.add(new Choice("points", tr("type.research"), ItemStack.EMPTY));
            case "kill", "study" -> {
                boolean kill = mode.equals("kill");
                for (var label : ConditionCatalogPayload.clientEntries()) {
                    if (label.kill() == kill) add(rows, label.id(), label.name(), ItemStack.EMPTY);
                }
                if (!kill) BuiltInRegistries.BLOCK.forEach(block -> add(rows, BuiltInRegistries.BLOCK.getKey(block), block.getName(), ItemStack.EMPTY));
                BuiltInRegistries.ENTITY_TYPE.forEach(type -> {
                    if (kill || type.getCategory() != net.minecraft.world.entity.MobCategory.MISC)
                        add(rows, BuiltInRegistries.ENTITY_TYPE.getKey(type), type.getDescription(), ItemStack.EMPTY);
                });
            }
            case "theory" -> TheoryResearchRegistry.all().forEach(theory -> add(rows, theory.id(), Component.translatableWithFallback(PageTheory.nameKey(theory.id()), theory.id().getPath()), ItemStack.EMPTY));
            case "page" -> ClientEtericonData.catalog().pages().keySet().forEach(id -> add(rows, id, Component.literal(id.toString()), ItemStack.EMPTY));
            case "advancement" -> {
                for (String preset : List.of("high_fall", "projectile_hit")) {
                    ResourceLocation goalId = ResourceLocation.fromNamespaceAndPath("the_end_game", "etericon/" + preset);
                    add(rows, goalId, EtericonScreen.advancementName(goalId), ItemStack.EMPTY);
                }
                var connection = Minecraft.getInstance().getConnection();
                if (connection != null) {
                    for (var node : connection.getAdvancements().getTree().nodes()) {
                        var goal = node.holder();
                        if (goal.value().display().isPresent()) {
                            add(rows, goal.id(), EtericonScreen.advancementName(goal.id()), ItemStack.EMPTY);
                        }
                    }
                }
                ResourceLocation id = ResourceLocation.tryParse(query);
                if (id != null && query.contains(":") && rows.stream().noneMatch(row -> row.id.equals(id.toString()))) {
                    rows.addFirst(new Choice(id.toString(), Component.literal(id.toString()), ItemStack.EMPTY));
                }
            }
        }
        return rows;
    }

    private void add(List<Choice> rows, ResourceLocation id, Component name, ItemStack stack) {
        if (matches(id.toString(), name)) { rows.add(new Choice(id.toString(), name, stack)); }
    }

    private boolean matches(String id, Component name) {
        String filter = query.toLowerCase(Locale.ROOT).trim();
        return filter.isEmpty() || id.contains(filter) || name.getString().toLowerCase(Locale.ROOT).contains(filter);
    }

    private Component tr(String key) { return Component.translatable(PREFIX + key); }

    private boolean inside(int left, int top, int width, int height) {
        return screen.isInside(screen.editorMouseX(), screen.editorMouseY(), x + left, y + top, width, height);
    }

    public void label(GuiGraphics g, Component value, int left, int top, int width) {
        label(g, value, left, top, width, top == 7 ? EditorTheme.ACCENT : EditorTheme.TEXT);
    }

    private void label(GuiGraphics g, Component value, int left, int top, int width, int color) {
        String text = screen.font().plainSubstrByWidth(value.getString(), (int) (width / 0.62F));
        screen.drawScaledText(g, Component.literal(text), x + left, y + top, 0.62F, color, false);
    }

    public void button(GuiGraphics g, int left, int top, int width, Component text, Runnable action) {
        boolean hover = inside(left, top, width, 13);
        if (hover) {
            String label = text.getString();
            if (width <= 14 && label.equals("C")) hoverHint = tr("menu.task_copy");
            else if (width <= 14 && label.equals("↑")) hoverHint = tr("menu.earlier");
            else if (width <= 14 && label.equals("↓")) hoverHint = tr("menu.later");
            else if (screen.font().width(label) * 0.62F > width - 7) hoverHint = text;
        }
        boolean active = text.getString().startsWith("✓ ");
        EditorTheme.button(g, x + left, y + top, width, 13, hover, active);
        label(g, text, left + 4, top + 4, width - 7, hover || active ? EditorTheme.ACCENT : EditorTheme.TEXT);
        screen.addClickable(x + left, y + top, width, 13, action);
    }
}
