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
import the_end_game.init.item.etericon.network.editor.EditorEntryActionPayload;
import the_end_game.init.item.theory.PageTheory;
import the_end_game.init.item.theory.research.TheoryResearchRegistry;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

final class EditorSettings {
    private static final String PREFIX = "gui.the_end_game.etericon.editor.";
    private static final String[] TYPES = {"research", "item", "craft", "kill", "study", "theory", "advancement"};
    private static final int WIDTH = 236;
    private static final int HEIGHT = 154;
    private static final int ROWS = 6;
    private static final int INK = 0xFF402C1D;
    private final EtericonScreen screen;
    private ResourceLocation entryId;
    private int x, y, stage, offset, total;
    private String mode = "";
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

    private boolean mapEdit, background;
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
        PacketDistributor.sendToServer(EditorEntryActionPayload.map(screen.chapterId(), action, mapX, mapY, value));
        close();
    }

    void open(ResourceLocation id) {
        entryId = id;
        stage = 0;
        select("");
    }

    void close() {
        texture = null;
        textures = null;
        form = null;
        entryId = null;
        mapEdit = false;
        choices = null;
    }

    private void select(String type) {
        texture = null;
        textureError = false;
        mode = type;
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
        else if (mode.isEmpty() || mapEdit) { close(); }
        else { select(""); }
    }

    void scroll(int delta) {
        if (texture != null) { texture.scroll(delta); return; }
        if (form != null) { form.scroll(delta); return; }
        offset = Math.clamp(offset + delta, 0, Math.max(0, total - ROWS));
    }

    boolean mouseClicked(int button) {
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
        if (mapEdit) { saveMap("item", choice.id); return; }
        send(mode, amount, choice.id);
        select("");
    }

    void draw(GuiGraphics g) {
        BookEntry entry = mapEdit ? null : ClientEtericonData.catalog().entry(entryId);
        if (!mapEdit && entry == null) { close(); return; }
        var map = screen.mapScene();
        x = map.mapViewX() + (map.mapViewWidth() - WIDTH) / 2;
        y = map.mapViewY() + (map.mapViewHeight() - HEIGHT) / 2;
        if (!mapEdit) stage = Math.min(stage, entry.stages().size());
        g.fill(x, y, x + WIDTH, y + HEIGHT, 0xFFEFDCB4);
        screen.drawBorder(g, x, y, WIDTH, HEIGHT, 0xFF795335);
        screen.clearInteraction();
        if (texture != null) { texture.draw(g, x, y); return; }
        if (form != null) { form.draw(g); return; }
        if (mapEdit) {
            label(g, tr(background ? "menu.background" : "menu.object"), 7, 7, 154);
            button(g, 168, 4, 62, tr("back"), this::back);
            if (!mode.equals("icon_source")) { picker(g); return; }
            if (background) button(g, 6, 25, 224, tr("menu.reset"), () -> saveMap("reset", "-"));
            else button(g, 6, 25, 224, tr("icon_item"), () -> select("icon"));
            button(g, 6, 43, 224, tr("icon_texture"), () -> select("texture"));
            button(g, 6, 61, 224, tr("icon_atlas"), () -> select("atlas"));
            return;
        }
        label(g, entry.title(), 7, 7, 154);
        button(g, 168, 4, 62, tr(mode.isEmpty() ? "dep.done" : "back"), this::back);
        if (removalVersion != null && !removalVersion.equals(ClientEtericonData.version())) { select(""); }
        if (mode.equals("icon_source")) { iconSource(g, entry.icon()); }
        else if (mode.equals("stage_fill")) { fillPicker(g, entry); }
        else if (removalVersion != null) { confirmRemoval(g, entry); }
        else if (mode.isEmpty()) { overview(g, entry); }
        else { picker(g); }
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
        if (stage > 0) { button(g, 172, 39, 58, tr("page"), () -> select("page")); }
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
                label(g, screen.unlockLine(goal, ClientEtericonData.progress()), 7, row + 3, editable ? 158 : 202);
                if (editable) button(g, 167, row, 44, tr("details"), () ->
                        details(goal instanceof UnlockCondition.Kill, index, goal instanceof UnlockCondition.Kill k ? k.count() : 1));
            }
            else {
                var id = pages.get(index).id();
                label(g, Component.literal("#" + (index + 1) + "  " + (id == null ? tr("inline").getString() : id)), 7, row + 3, 202);
            }
            button(g, 213, row, 17, Component.literal("-"), () -> send(task ? "remove" : "unpage", index, "remove"));
        }
        if (stage > 0) {
            button(g, 158, 21, 72, tr("remove_stage"), () -> select("remove_stage"));
        }
        button(g, 6, 136, 224, tr("stage_fill").copy().append(" · ").append(tr("fill." + entry.stageFill().id())), () -> select("stage_fill"));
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
        if (mapEdit) { saveMap(background ? "background" : "texture", selection.encode()); return; }
        send("texture", 1, selection.encode());
        select("");
    }

    boolean textureDrag(double mx, double my, boolean release) {
        return texture != null && texture.drag(mx, my, release);
    }

    private void picker(GuiGraphics g) {
        if (mode.equals("task")) {
            for (int i = 0; i < TYPES.length; i++) {
                String type = TYPES[i];
                button(g, 6, 22 + i * 18, 224, tr("type." + type), () -> select(type));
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
            button(g, 77, 137, 153, tr("new_condition"), () -> details(mode.equals("kill"), -1,
                    Math.max(1, Integer.parseInt("0" + quantity))));
        } else label(g, tr(counted() ? "amount_hint" : "select_hint"), 67, 139, 162);
    }

    private List<Choice> search() {
        List<Choice> rows = new ArrayList<>();
        switch (mode) {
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
        return screen.isInside(screen.sceneMouseX(), screen.sceneMouseY(), x + left, y + top, width, height);
    }

    void label(GuiGraphics g, Component value, int left, int top, int width) {
        String text = screen.font().plainSubstrByWidth(value.getString(), (int) (width / 0.62F));
        screen.drawScaledText(g, Component.literal(text), x + left, y + top, 0.62F, INK, false);
    }

    void button(GuiGraphics g, int left, int top, int width, Component text, Runnable action) {
        boolean hover = inside(left, top, width, 13);
        g.fill(x + left, y + top, x + left + width, y + top + 13, hover ? 0xFFD8BC8D : 0xFFFFF6E3);
        screen.drawBorder(g, x + left, y + top, width, 13, 0xFF946E47);
        label(g, text, left + 4, top + 4, width - 7);
        screen.addClickable(x + left, y + top, width, 13, action);
    }
}
