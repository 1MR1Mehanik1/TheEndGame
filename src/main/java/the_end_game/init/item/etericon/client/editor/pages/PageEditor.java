package the_end_game.init.item.etericon.client.editor.pages;

import com.google.gson.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.MultilineTextField;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;
import the_end_game.init.item.etericon.book.*;
import the_end_game.init.item.etericon.book.data.BookJson;
import the_end_game.init.item.etericon.client.ClientEtericonData;
import the_end_game.init.item.etericon.client.EtericonScreen;
import the_end_game.init.item.etericon.client.editor.EditorSettings;
import the_end_game.init.item.etericon.editor.PageEdits;
import the_end_game.init.item.etericon.network.editor.EditPagesPayload;
import the_end_game.init.multiblock.StructurePayload;

import java.util.*;
import java.util.function.Consumer;

public final class PageEditor {
    private enum View { SPREAD, PAGES, GROUPS, SIDE, TYPES, FIELDS, INPUT, DELETE, DISCARD, LIBRARY, GRID, IMAGE, MOVE }
    private record Row(String name, Runnable click) {}
    private record Parent(JsonArray list, JsonObject element) {}
    private record Snapshot(JsonArray groups, int group, int page) {}
    private final EditorSettings ui;
    private final EtericonScreen screen;
    private final String version = ClientEtericonData.version();
    private final ResourceLocation id;
    private final String original;
    private final Deque<Snapshot> undo = new ArrayDeque<>(), redo = new ArrayDeque<>();
    private final Deque<Parent> parents = new ArrayDeque<>();
    private final List<Row> rows = new ArrayList<>();
    private JsonArray groups, list;
    private JsonObject element, copied, copiedPage;
    private int group, page, offset, x, y;
    private boolean right, waiting;
    private BookPage cachedPage;
    private JsonObject cachedSource;
    private String error = "";
    private View view = View.PAGES, previous;
    private MultilineTextField input;
    private String key;
    private Consumer<String> commit;
    private List<String> options = List.of();
    private int firstLine;
    private Runnable deletion;
    private String filter = "";
    private List<String> results = List.of();

    public PageEditor(EditorSettings ui, EtericonScreen screen, BookEntry entry, int stage, int index) {
        this.ui = ui;
        this.screen = screen;
        id = entry.id();
        groups = PageEdits.groups(entry, Minecraft.getInstance().level.registryAccess());
        original = groups.toString();
        group = stage > 0 ? stage + 2 : 0;
        if (index >= 0 && index < pages().size()) { page = index; side(); }
    }

    private String tr(String name) { return Component.translatable("gui.the_end_game.etericon.pages." + name).getString(); }
    private JsonArray pages() { return groups.get(group).getAsJsonArray(); }
    private JsonObject spread() { return pages().get(page).getAsJsonObject(); }
    private String sideName() { return right ? "right" : "left"; }
    private String groupName(int n) { return n < 3 ? tr("group" + n) : tr("stage") + " " + (n - 2); }
    private void button(GuiGraphics g, int l, int t, int width, String text, Runnable click) {
        ui.button(g, l, t, width, Component.literal(text), click);
    }
    private void label(GuiGraphics g, int l, int t, int w, String text) { ui.label(g, Component.literal(text), l, t, w); }
    private void row(String name, Runnable action) { rows.add(new Row(name, action)); }
    private void show(View next) { offset = 0; error = ""; view = next; }
    private void side() {
        parents.clear();
        list = spread().getAsJsonArray(sideName());
        if (list == null) list = new JsonArray();
        show(View.SIDE);
    }
    private void change() {
        cachedSource = null;
        snapshot(undo);
        redo.clear();
    }
    private void snapshot(Deque<Snapshot> history) {
        if (history.size() >= 24) history.removeFirst();
        history.addLast(new Snapshot(groups.deepCopy(), group, page));
    }
    private void restore(Deque<Snapshot> history, Deque<Snapshot> reverse) {
        if (history.isEmpty()) return;
        snapshot(reverse);
        var s = history.removeLast();
        groups = s.groups();
        group = s.group();
        page = s.page();
        parents.clear();
        show(View.PAGES);
    }
    private void mutate() {
        change();
        spread().remove("id");
        if (parents.isEmpty()) spread().add(sideName(), list);
    }
    private void confirm(Runnable action) { previous = view; deletion = action; show(View.DELETE); }
    public void back() {
        if (waiting) return;
        switch (view) {
            case PAGES -> {
                if (original.equals(groups.toString())) ui.finishPages();
                else show(View.DISCARD);
            }
            case INPUT, DELETE -> show(previous);
            case FIELDS, TYPES -> show(View.SIDE);
            case GRID, IMAGE -> show(View.FIELDS);
            case SIDE -> {
                if (parents.isEmpty()) show(View.PAGES);
                else {
                    var p = parents.pop();
                    list = p.list();
                    element = p.element();
                    show(View.FIELDS);
                }
            }
            default -> show(View.PAGES);
        }
    }

    private void save() {
        String data = groups.toString();
        if (data.equals(original)) { ui.finishPages(); return; }
        if (!version.equals(ClientEtericonData.version())) { error = "stale"; return; }
        if (data.length() > EditPagesPayload.LIMIT) { error = "large"; return; }
        waiting = true;
        PacketDistributor.sendToServer(new EditPagesPayload(id, version, data));
    }

    public void reply(EditPagesPayload payload) {
        if (!waiting || !payload.entry().equals(id) || !payload.version().equals(version)) return;
        waiting = false;
        if (payload.data().equals("saved")) ui.finishPages();
        else error = payload.data();
    }

    public void scroll(int delta) {
        if (view == View.INPUT && options.isEmpty()) firstLine = Math.clamp(firstLine + delta, 0, Math.max(0, input.getLineCount() - 13));
        else offset = Math.max(0, offset + delta);
    }

    public void key(int code) {
        if (waiting) return;
        if (code == GLFW.GLFW_KEY_ESCAPE) { back(); return; }
        if (view == View.INPUT) {
            if (code == GLFW.GLFW_KEY_ENTER && (Screen.hasControlDown() || !multiline())) accept();
            else input.keyPressed(code);
            keepCursor();
            return;
        }
        if (view == View.SPREAD && code == GLFW.GLFW_KEY_RIGHT && page + 1 < pages().size()) page++;
        else if (view == View.SPREAD && code == GLFW.GLFW_KEY_LEFT && page > 0) page--;
        else if (Screen.hasControlDown() && code == GLFW.GLFW_KEY_Z) restore(undo, redo);
        else if (Screen.hasControlDown() && code == GLFW.GLFW_KEY_Y) restore(redo, undo);
        else if (code == GLFW.GLFW_KEY_DOWN || code == GLFW.GLFW_KEY_UP) scroll(code == GLFW.GLFW_KEY_UP ? -1 : 1);
    }
    private boolean multiline() { return List.of("text", "caption", "title").contains(key); }
    public void type(char c) {
        if (view == View.INPUT && !Character.isISOControl(c)) { input.insertText(String.valueOf(c)); keepCursor(); }
    }
    private int visibleLines() { return options.isEmpty() ? 13 : 2; }
    private void keepCursor() {
        int current = Math.max(0, input.getLineAtCursor());
        firstLine = Math.clamp(firstLine, Math.max(0, current - visibleLines() + 1), current);
    }

    public void draw(GuiGraphics g, int x, int y) {
        this.x = x;
        this.y = y;
        rows.clear();
        if (waiting) { label(g, 9, 7, 210, tr("saving")); return; }
        if (view == View.INPUT) { drawInput(g); return; }
        if (view == View.SPREAD) {
            var parsed = parsed();
            if (parsed == null) { show(View.PAGES); error = "invalid"; return; }
            renderSide(g, parsed.left(), 1, false);
            renderSide(g, parsed.right(), 119, false);
            screen.clearInteraction();
            screen.addClickable(x, y, 118, 154, () -> { right = false; side(); });
            screen.addClickable(x + 118, y, 118, 154, () -> { right = true; side(); });
            return;
        }
        if (view == View.DELETE || view == View.DISCARD) {
            label(g, 8, 40, 220, tr(view == View.DELETE ? "delete" : "discard"));
            button(g, 8, 70, 104, tr("yes"), view == View.DELETE ? deletion : ui::finishPages);
            button(g, 120, 70, 104, tr("back"), this::back);
            return;
        }
        if (view == View.GROUPS || view == View.MOVE || view == View.LIBRARY || view == View.TYPES) {
            button(g, 177, 4, 53, tr("back"), this::back);
            label(g, 7, 7, 162, tr(view.name().toLowerCase(Locale.ROOT)));
            choices();
            drawRows(g, 6, 22, 224, 8);
            return;
        }
        preview(g);
        button(g, 123, 4, 51, tr("back"), this::back);
        button(g, 176, 4, 55, tr("save"), this::save);
        if (view == View.PAGES) {
            button(g, 123, 20, 108, groupName(group) + " ▾", () -> show(View.GROUPS));
            if (page > 0) button(g, 123, 35, 18, "<", () -> page--);
            label(g, 148, 39, 62, (pages().isEmpty() ? 0 : page + 1) + " / " + pages().size());
            if (page + 1 < pages().size()) button(g, 213, 35, 18, ">", () -> page++);
            button(g, 123, 50, 53, tr("new"), () -> addPage(new JsonObject()));
            button(g, 178, 50, 53, tr("library"), () -> show(View.LIBRARY));
            if (!pages().isEmpty()) {
                button(g, 123, 65, 53, tr("left"), () -> { right = false; side(); });
                button(g, 178, 65, 53, tr("right"), () -> { right = true; side(); });
                button(g, 123, 80, 53, tr("copy"), () -> copiedPage = spread().deepCopy());
                button(g, 123, 95, 53, tr("move"), () -> show(View.MOVE));
                button(g, 178, 95, 53, tr("remove"), () -> confirm(() -> {
                    change(); pages().remove(page); page = Math.max(0, page - 1); show(View.PAGES);
                }));
                if (page > 0) button(g, 123, 110, 53, tr("up"), () -> swapPage(-1));
                if (page + 1 < pages().size()) button(g, 178, 110, 53, tr("down"), () -> swapPage(1));
            }
            if (copiedPage != null) button(g, 178, 80, 53, tr("paste"), () -> addPage(copiedPage.deepCopy()));
            if (!undo.isEmpty()) button(g, 123, 125, 53, "↶ Ctrl+Z", () -> restore(undo, redo));
            if (!redo.isEmpty()) button(g, 178, 125, 53, "↷ Ctrl+Y", () -> restore(redo, undo));
        } else {
            if (view == View.SIDE) {
                button(g, 123, 20, 53, tr("add"), () -> show(View.TYPES));
                if (copied != null) button(g, 178, 20, 53, tr("paste"), () -> { mutate(); list.add(copied.deepCopy()); });
                for (int i = 0; i < list.size(); i++) {
                    var e = list.get(i).getAsJsonObject();
                    row((i + 1) + " · " + tr(PageType.of(e).name), () -> { element = e; show(View.FIELDS); });
                }
                drawRows(g, 123, 35, 108, 7);
            } else {
                fields();
                drawRows(g, 123, 20, 108, 8);
            }
        }
        if (view == View.PAGES && !pages().isEmpty() && error.isEmpty())
            button(g, 123, 139, 108, tr("preview"), () -> show(View.SPREAD));
        else label(g, 123, 142, 108, error.isEmpty() ? tr(parents.isEmpty() ? sideName() : "children") : tr(error));
    }

    private void drawRows(GuiGraphics g, int left, int top, int width, int count) {
        offset = Math.clamp(offset, 0, Math.max(0, rows.size() - count));
        for (int i = offset; i < Math.min(rows.size(), offset + count); i++) {
            var r = rows.get(i);
            button(g, left, top + (i - offset) * 15, width - 3, r.name(), r.click());
        }
        if (rows.size() > count) {
            int h = count * 15;
            int pos = y + top + offset * h / rows.size();
            g.fill(x + left + width - 2, pos, x + left + width, pos + count * h / rows.size() + 1, 0xFFFFDF75);
        }
    }

    private void addPage(JsonObject value) {
        change();
        page = pages().size();
        pages().add(value);
        right = false;
        side();
    }

    private void swapPage(int delta) {
        change();
        Collections.swap(pages().asList(), page, page + delta);
        page += delta;
    }

    private void choices() {
        if (view == View.TYPES) {
            for (var type : PageType.ALL) row(tr(type.name), () -> {
                mutate();
                element = type.create();
                list.add(element);
                show(View.FIELDS);
            });
        } else if (view == View.LIBRARY) {
            ClientEtericonData.catalog().pages().forEach((key, value) -> row(key.toString(),
                    () -> addPage(value.toJson(Minecraft.getInstance().level.registryAccess()))));
            if (rows.isEmpty()) row(tr("none"), this::back);
        } else {
            for (int i = 0; i < groups.size(); i++) {
                int n = i;
                if (n == group && view == View.MOVE) continue;
                row(groupName(i) + "  ·  " + groups.get(i).getAsJsonArray().size(), () -> {
                    if (view == View.MOVE) {
                        change();
                        var moving = pages().remove(page);
                        group = n;
                        page = pages().size();
                        pages().add(moving);
                    } else { group = n; page = 0; }
                    show(View.PAGES);
                });
            }
        }
    }

    private BookPage parsed() {
        if (cachedSource == spread()) return cachedPage;
        try {
            cachedPage = PageEdits.parse(spread(), Minecraft.getInstance().level.registryAccess());
            cachedSource = spread();
            return cachedPage;
        } catch (RuntimeException invalid) { return null; }
    }

    private void preview(GuiGraphics g) {
        if (pages().isEmpty()) { label(g, 9, 70, 100, tr("none")); return; }
        var parsed = parsed();
        if (parsed == null) { error = "invalid"; return; }
        if (error.equals("invalid")) error = "";
        renderSide(g, right ? parsed.right() : parsed.left(), 3, true);
        screen.clearInteraction();
        if (view == View.PAGES) screen.addClickable(x + 3, y + 1, 116, 152, this::side);
        if (view == View.FIELDS && parents.isEmpty()) {
            screen.addClickable(x + 3, y + 1, 116, 152, () -> {
                mutate();
                element.addProperty("x", Math.clamp(screen.editorMouseX() - x - 3, 0, 115));
                element.addProperty("y", Math.clamp(screen.editorMouseY() - y - 1, 0, 151));
            });
        }
    }

    private void renderSide(GuiGraphics g, List<BookElement> entries, int left, boolean selectable) {
        g.fill(x + left, y + 1, x + left + 116, y + 153, 0xFFEDE5D9);
        screen.editorScissor(g, x + left, y + 1, 116, 152);
        int cursor = 0;
        for (int i = 0; i < entries.size(); i++) {
            var e = entries.get(i);
            int px = e.x() == null ? 0 : e.x();
            int py = e.y() == null ? cursor : e.y();
            int h = screen.drawContent(g, e.content(), x + left + px, y + 1 + py, Math.max(1, 116 - px), e.width(), e.height());
            if (selectable && view == View.FIELDS && parents.isEmpty() && list.get(i) == element)
                screen.drawBorder(g, x + left + px, y + 1 + py, e.width() == null ? 116 - px : e.width(), Math.max(2, h), 0xAA4180AC);
            cursor = Math.max(cursor, py + h + e.gap());
        }
        screen.disableScissor(g);
        if (cursor > 152) g.fill(x + left, y + 151, x + left + 116, y + 153, 0xFFC44A36);
    }

    private void fields() {
        if (view == View.GRID) {
            var grid = element.getAsJsonArray("grid");
            for (int i = 0; i < 9; i++) {
                int n = i;
                stack((i / 3 + 1) + " × " + (i % 3 + 1), n < grid.size() ? grid.get(n) : null, item -> {
                    while (grid.size() <= n) grid.add("");
                    grid.set(n, item);
                });
            }
            return;
        }
        if (view == View.IMAGE) {
            var image = element.getAsJsonObject("image");
            row(tr("choose_image"), () -> ui.pageImage(BookIcon.fromJson(image), icon -> { mutate(); element.add("image", icon.toJson()); }));
            for (String name : image.keySet()) property(image, name);
            return;
        }
        var type = PageType.of(element);
        for (String name : type.fields) {
            switch (name) {
                case "children" -> row(tr(name), () -> {
                    parents.push(new Parent(list, element));
                    list = element.getAsJsonArray("children");
                    show(View.SIDE);
                });
                case "grid" -> row(tr(name), () -> show(View.GRID));
                case "image" -> row(tr(name), () -> show(View.IMAGE));
                case "result" -> stack(tr("result"), element.get(name), value -> element.add(name, value));
                default -> property(element, name);
            }
        }
        for (String field : List.of("x", "y", "width", "height", "gap")) property(element, field);
        if (element.has("x") || element.has("y")) row(tr("auto"), () -> {
            mutate();
            element.remove("x");
            element.remove("y");
        });
        int index = 0;
        while (index < list.size() && list.get(index) != element) index++;
        int n = index;
        if (n > 0) row(tr("up"), () -> { mutate(); Collections.swap(list.asList(), n, n - 1); });
        if (n + 1 < list.size()) row(tr("down"), () -> { mutate(); Collections.swap(list.asList(), n, n + 1); });
        row(tr("copy"), () -> { copied = element.deepCopy(); back(); });
        if (parents.isEmpty()) row(tr("flip"), () -> {
            mutate();
            list.remove(n);
            right = !right;
            side();
            spread().add(sideName(), list);
            list.add(element);
        });
        row(tr("remove"), () -> confirm(() -> { mutate(); list.remove(n); show(View.SIDE); }));
    }

    private void stack(String label, JsonElement value, Consumer<JsonElement> save) {
        String text = value == null ? "" : value.isJsonObject() ? value.getAsJsonObject().get("item").getAsString() : value.getAsString();
        int count = value != null && value.isJsonObject() ? value.getAsJsonObject().get("count").getAsInt() : 1;
        row(label + " · " + text, () -> edit("slot", text, v -> {
            if (!v.isEmpty()) validateId("item", v);
            save.accept(new JsonPrimitive(v));
        }));
        if (!text.isEmpty()) row(label + " × " + count, () -> edit("count", "" + count, v -> {
            int amount = Integer.parseInt(v);
            if (amount < 1 || amount > 99) throw new IllegalArgumentException();
            var obj = new JsonObject();
            obj.addProperty("item", text);
            obj.addProperty("count", amount);
            save.accept(obj);
        }));
    }

    private void property(JsonObject obj, String name) {
        var old = obj.get(name);
        boolean component = List.of("text", "caption", "title").contains(name);
        String value = old == null ? "" : component ? BookJson.parseComponent(old, Minecraft.getInstance().level.registryAccess()).getString() : old.getAsString();
        if (old != null && old.isJsonPrimitive() && old.getAsJsonPrimitive().isBoolean()) {
            row(tr(name) + " · " + tr(old.getAsBoolean() ? "yes" : "no"), () -> { mutate(); obj.addProperty(name, !old.getAsBoolean()); });
            return;
        }
        row(tr(name) + " · " + (value.isBlank() ? "—" : value.replace('\n', ' ')), () -> edit(name, value, v -> {
            if (component) {
                if (!v.equals(value)) obj.addProperty(name, v);
            } else if (v.isEmpty() && obj == element && List.of("x","y","width","height","gap").contains(name)) obj.remove(name);
            else if (name.equals("color")) {
                if (!v.matches("#[0-9a-fA-F]{6}([0-9a-fA-F]{2})?")) throw new IllegalArgumentException();
                obj.addProperty(name, v);
            } else if (name.equals("scale")) {
                float scale = Float.parseFloat(v.replace(',', '.'));
                if (!Float.isFinite(scale) || scale < 0.05F || scale > 16) throw new IllegalArgumentException();
                obj.addProperty(name, scale);
            } else if (List.of("item","entity","target","id","recipe","texture","atlas").contains(name)) {
                validateId(name, v);
                if (name.equals("id") && !v.equals(value)) {
                    obj.remove("layers"); obj.remove("symbols"); obj.remove("anchor");
                }
                obj.addProperty(name, v);
            } else {
                int number = Integer.parseInt(v);
                int min = switch (name) { case "x","y","gap" -> -1024; case "u","v" -> 0; default -> 1; };
                int max = name.equals("count") ? 99 : obj == element ? 1024 : 32768;
                if (number < min || number > max) throw new IllegalArgumentException();
                obj.addProperty(name, number);
            }
        }));
    }

    private void validateId(String name, String value) {
        var id = ResourceLocation.parse(value);
        if (name.equals("item") && (!BuiltInRegistries.ITEM.containsKey(id) || id.toString().equals("minecraft:air"))
                || name.equals("entity") && !BuiltInRegistries.ENTITY_TYPE.containsKey(id)
                || name.equals("target") && ClientEtericonData.catalog().page(id) == null)
            throw new IllegalArgumentException();
    }

    private void edit(String name, String text, Consumer<String> callback) {
        previous = view;
        key = name;
        commit = callback;
        input = new MultilineTextField(screen.font(), 330);
        input.setCharacterLimit(8192);
        input.setValue(text);
        firstLine = 0;
        options = switch (name) {
            case "item", "slot" -> BuiltInRegistries.ITEM.keySet().stream().map(Object::toString).sorted().toList();
            case "entity" -> BuiltInRegistries.ENTITY_TYPE.keySet().stream().map(Object::toString).sorted().toList();
            case "id" -> StructurePayload.models().keySet().stream().map(Object::toString).sorted().toList();
            case "target" -> ClientEtericonData.catalog().pages().keySet().stream().map(Object::toString).sorted().toList();
            case "recipe" -> Minecraft.getInstance().level.getRecipeManager().getRecipes().stream().map(r -> r.id().toString()).sorted().toList();
            default -> List.of();
        };
        filter = null;
        show(View.INPUT);
        keepCursor();
    }

    private void accept() {
        try {
            String value = multiline() ? input.value() : input.value().strip();
            var before = new Snapshot(groups.deepCopy(), group, page);
            commit.accept(value);
            if (undo.size() >= 24) undo.removeFirst();
            undo.addLast(before);
            redo.clear();
            cachedSource = null;
            spread().remove("id");
            show(previous);
        } catch (IllegalArgumentException invalid) { error = "invalid"; }
    }

    private void drawInput(GuiGraphics g) {
        label(g, 6, 7, 120, tr(key));
        button(g, 130, 4, 48, tr("back"), this::back);
        button(g, 180, 4, 50, tr("apply"), this::accept);
        int lines = visibleLines();
        g.fill(x + 6, y + 22, x + 230, y + 28 + lines * 8, 0xFF121419);
        var ranges = new ArrayList<int[]>();
        screen.font().getSplitter().splitLines(input.value(), 330, net.minecraft.network.chat.Style.EMPTY, false,
                (style, start, end) -> ranges.add(new int[]{start, end}));
        if (ranges.size() < input.getLineCount()) ranges.add(new int[]{input.value().length(), input.value().length()});
        String selection = input.getSelectedText();
        int anchor = input.cursor() - selection.length();
        if (anchor < 0 || !input.value().startsWith(selection, anchor)) anchor = input.cursor();
        for (int i = firstLine; i < Math.min(input.getLineCount(), firstLine + lines); i++) {
            var line = ranges.get(i);
            int top = y + 25 + (i - firstLine) * 8;
            int start = line[0], end = line[1];
            int from = Math.max(start, anchor), to = Math.min(end, anchor + selection.length());
            if (from < to) g.fill(caret(start, from), top, caret(start, to), top + 7, 0xFF34518A);
            screen.drawScaledText(g, Component.literal(input.value().substring(start, end)), x + 9, top, 0.65F, 0xFFFFFFFF, false);
            if (input.getLineAtCursor() == i) {
                int cx = caret(start, Math.clamp(input.cursor(), start, end));
                g.fill(cx, top, cx + 1, top + 7, 0xFFFFDF75);
            }
        }
        screen.addClickable(x + 6, y + 22, 224, 6 + lines * 8, () -> {
            input.setSelecting(Screen.hasShiftDown());
            input.seekCursorToPoint((screen.editorMouseX() - x - 9) / 0.65,
                    (firstLine + (screen.editorMouseY() - y - 25) / 8.0) * 9);
        });
        if (!options.isEmpty()) {
            if (!input.value().equals(filter)) {
                filter = input.value();
                String q = filter.toLowerCase(Locale.ROOT);
                results = options.stream().filter(s -> s.contains(q)).toList();
                offset = 0;
            }
            for (String value : results) row(value, () -> { input.setValue(value); accept(); });
            drawRows(g, 6, 47, 224, 6);
        }
        label(g, 7, 141, 222, tr(error.isEmpty() ? multiline() ? "text_hint" : "field_hint" : error));
    }

    private int caret(int begin, int end) {
        return x + 9 + Math.round(screen.font().width(input.value().substring(begin, end)) * 0.65F);
    }
}
