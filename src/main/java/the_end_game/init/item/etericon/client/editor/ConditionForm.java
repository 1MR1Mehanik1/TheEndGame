package the_end_game.init.item.etericon.client.editor;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.block.state.properties.Property;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;
import the_end_game.handler.util.RuneFont;
import the_end_game.init.item.etericon.client.ClientEtericonData;
import the_end_game.init.item.etericon.network.editor.EditConditionPayload;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Predicate;

final class ConditionForm {
    private static final String PREFIX = "gui.the_end_game.etericon.editor.form.";
    private static int sequence;
    private final EditorSettings ui;
    private final ResourceLocation entry;
    private final String version = ClientEtericonData.version();
    private final int stage, index;
    private final boolean kill;
    private int count, tab, offset, request, effectOffset, propertyOffset;
    private boolean block, waiting, loaded, selectingAll, numbers, playerEffects;
    private ConditionDraft draft = new ConditionDraft(new JsonObject());
    private String message = "", caption = "", input = "", effect = "";
    private JsonObject initial;
    private List<Option> options, filtered;
    private Consumer<String> pick;
    private Predicate<String> accept;

    private record Option(String id, String label) {}

    ConditionForm(EditorSettings ui, ResourceLocation entry, int stage, int index, boolean kill, int count) {
        this.ui = ui;
        this.entry = entry;
        this.stage = stage;
        this.index = index;
        this.kill = kill;
        this.count = count;
        this.block = !kill;
        loaded = index < 0;
        if (!loaded) send("");
    }

    private void send(String data) {
        waiting = true;
        request = ++sequence;
        PacketDistributor.sendToServer(new EditConditionPayload(entry, version, stage, index, count, kill, data, request));
    }

    void reply(EditConditionPayload reply) {
        if (!waiting || reply.request() != request || !entry.equals(reply.entry())) return;
        waiting = false;
        String data = reply.data();
        if (data.equals("saved")) { ui.finishForm(); return; }
        if (!data.startsWith("{")) { message = data; return; }
        draft = new ConditionDraft(JsonParser.parseString(data).getAsJsonObject());
        block = draft.data.has("block");
        if (draft.value("title").isBlank()) draft.text("title", ui.conditionName(stage, index));
        initial = draft.data.deepCopy();
        loaded = true;
    }

    private static String tr(String key) { return Component.translatable(PREFIX + key).getString(); }

    private void save() {
        if (draft.get(targetPath()) == null) { message = "need_target"; return; }
        if (draft.value("title").isBlank()) { message = "need_title"; return; }
        String json = draft.data.equals(initial) ? "same" : draft.data.toString();
        if (json.length() > EditConditionPayload.LIMIT) { message = "large"; return; }
        send(json);
    }

    private void endInput() {
        options = filtered = null;
        accept = null;
        pick = null;
        input = "";
        selectingAll = false;
        message = "";
    }

    void back() {
        if (waiting && loaded) return;
        if (options != null || accept != null) endInput();
        else if (!effect.isEmpty()) effect = "";
        else ui.finishForm();
    }

    void scroll(int delta) {
        if (filtered != null) offset = Math.clamp(offset + delta, 0, Math.max(0, filtered.size() - 6));
        else if (tab == 3 && effect.isEmpty()) effectOffset = Math.max(0, effectOffset + delta);
        else if (tab == 2 && block) propertyOffset = Math.max(0, propertyOffset + delta);
    }

    void type(char c) {
        if (waiting || (options == null && accept == null) || Character.isISOControl(c)) return;
        if (numbers && !(c >= '0' && c <= '9') && !(c == '-' && (input.isEmpty() || selectingAll))) return;
        if (selectingAll) input = "";
        selectingAll = false;
        var change = !numbers && accept != null ? RuneFont.insertion(input, input.length(), String.valueOf(c)) : null;
        if (change != null) input = input.substring(0, change.start()) + change.value();
        else if (input.length() < (numbers ? 10 : 128)) input += c;
        filter();
    }

    void key(int key) {
        if (key == GLFW.GLFW_KEY_ESCAPE) { back(); return; }
        if (waiting) return;
        if (key == GLFW.GLFW_KEY_DOWN || key == GLFW.GLFW_KEY_UP) { scroll(key == GLFW.GLFW_KEY_DOWN ? 1 : -1); return; }
        if (accept == null && options == null) return;
        if (Screen.isSelectAll(key)) selectingAll = true;
        else if (Screen.isPaste(key)) {
            String paste = Minecraft.getInstance().keyboardHandler.getClipboard();
            for (int i = 0; i < Math.min(paste.length(), 128); i++) type(paste.charAt(i));
        } else if (key == GLFW.GLFW_KEY_BACKSPACE || key == GLFW.GLFW_KEY_DELETE) {
            input = selectingAll || input.isEmpty() ? "" : input.substring(0, input.length() - 1);
            selectingAll = false;
            filter();
        } else if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
            if (accept != null) commit();
            else if (!filtered.isEmpty()) choose(filtered.get(offset).id);
        }
    }

    private void commit() {
        try {
            if (accept.test(input.strip())) { endInput(); return; }
        } catch (NumberFormatException ignored) {}
        message = "number_error";
    }

    private void filter() {
        message = "";
        if (options == null) return;
        String q = input.toLowerCase(Locale.ROOT).strip();
        filtered = options.stream().filter(o -> o.id.contains(q) || o.label.toLowerCase(Locale.ROOT).contains(q)).toList();
        offset = 0;
    }

    private void choose(String id) {
        Consumer<String> callback = pick;
        endInput();
        callback.accept(id);
    }

    private void list(String title, List<Option> items, Consumer<String> callback) {
        endInput();
        caption = title;
        numbers = false;
        options = items;
        pick = callback;
        filter();
    }

    private void edit(String name, String old, boolean numeric, Predicate<String> callback) {
        endInput();
        caption = name;
        input = old;
        selectingAll = true;
        numbers = numeric;
        accept = callback;
    }

    private void button(GuiGraphics g, int x, int y, int width, String text, Runnable click) {
        ui.button(g, x, y, width, Component.literal(text), click);
    }

    private void label(GuiGraphics g, int x, int y, int width, String text) {
        ui.label(g, Component.literal(text), x, y, width);
    }

    void draw(GuiGraphics g) {
        boolean modal = options != null || accept != null;
        label(g, 7, 7, 167, modal ? caption : tr(kill ? "kill" : "study"));
        if (!waiting || !loaded) button(g, 179, 4, 51, tr(modal || !effect.isEmpty() ? "back" : "cancel"), this::back);
        if (waiting || !loaded) { label(g, 8, 52, 220, tr(waiting ? "wait" : message)); return; }
        if (modal) { drawInput(g); return; }
        String[] tabs = {"target", "place", block ? "properties" : "flags", "effects"};
        for (int i = 0; i < tabs.length; i++) {
            int n = i;
            String name = tr(tabs[i]);
            if (tab == i) label(g, 8 + 56 * i, 25, 54, "• " + name);
            else button(g, 6 + 56 * i, 21, 54, name, () -> { tab = n; message = effect = ""; });
        }
        switch (tab) {
            case 0 -> target(g);
            case 1 -> place(g);
            case 2 -> { if (block) properties(g); else flags(g); }
            case 3 -> effects(g);
        }
        label(g, 7, 140, 155, tr(message.isEmpty() ? (index < 0 ? "new" : "copy") : message));
        button(g, 165, 136, 65, tr("save"), this::save);
    }

    private void drawInput(GuiGraphics g) {
        String shown = input.length() > 45 ? "…" + input.substring(input.length() - 45) : input;
        button(g, 6, 22, 224, selectingAll ? "[" + shown + "]" : shown + "_", () -> selectingAll = true);
        if (options != null) {
            for (int i = offset; i < Math.min(filtered.size(), offset + 6); i++) {
                Option item = filtered.get(i);
                button(g, 6, 39 + (i - offset) * 16, 224, item.label.equals(item.id) ? item.id : item.label + " · " + item.id, () -> choose(item.id));
            }
            label(g, 7, 139, 218, tr("search") + "   " + (filtered.isEmpty() ? 0 : offset + 1) + " / " + filtered.size());
        } else {
            label(g, 7, 47, 219, tr(message.isEmpty() ? "input" : message));
            button(g, 6, 69, 108, tr("clear"), () -> { input = ""; selectingAll = false; });
            button(g, 120, 69, 110, tr("apply"), this::commit);
        }
    }

    private String targetPath() { return block ? "block blocks" : "entity type"; }

    private void target(GuiGraphics g) {
        if (!kill) button(g, 6, 39, 70, tr(block ? "block" : "mob") + " ↔", () -> {
            draft.set(block ? "block" : "entity", null);
            block = !block;
            propertyOffset = 0;
            effect = "";
        });
        button(g, kill ? 6 : 79, 39, kill ? 224 : 151, shown(targetPath(), "choose"), this::pickTarget);
        button(g, 6, 55, 224, tr("title") + " · " + draft.value("title"), () ->
                edit(tr("title"), draft.value("title"), false, v -> { draft.text("title", v); return true; }));
        button(g, 6, 71, 110, tr("priority") + " · " + shown("priority", "zero"), () ->
                edit(tr("priority"), draft.value("priority"), true, v -> {
                    draft.set("priority", v.isEmpty() ? null : new JsonPrimitive(Integer.parseInt(v))); return true;
                }));
        if (kill) button(g, 119, 71, 111, tr("count") + " · " + count, () ->
                edit(tr("count"), String.valueOf(count), true, v -> {
                    int n = Integer.parseInt(v);
                    if (n < 1 || n > 9999999) return false;
                    count = n;
                    return true;
                }));
        label(g, 7, 91, 220, tr("observer"));
        toggle(g, 6, 103, 110, "sneak", "player flags is_sneaking");
        toggle(g, 119, 103, 111, "sprint", "player flags is_sprinting");
        toggle(g, 6, 119, 110, "water", "player flags is_swimming");
        toggle(g, 119, 119, 111, "fire", "player flags is_on_fire");
    }

    private void pickTarget() {
        var items = new ArrayList<Option>();
        if (block) BuiltInRegistries.BLOCK.forEach(b -> items.add(new Option(BuiltInRegistries.BLOCK.getKey(b).toString(), b.getName().getString())));
        else BuiltInRegistries.ENTITY_TYPE.forEach(t -> {
            if (t.getCategory() != MobCategory.MISC || BuiltInRegistries.ENTITY_TYPE.getKey(t).getPath().equals("villager"))
                items.add(new Option(BuiltInRegistries.ENTITY_TYPE.getKey(t).toString(), t.getDescription().getString()));
        });
        list(tr("choose"), items, id -> {
            if (!id.equals(draft.value(targetPath())) && block) draft.set("block state", null);
            draft.text(targetPath(), id);
            if (draft.value("title").isBlank()) items.stream().filter(o -> o.id.equals(id)).findFirst().ifPresent(o -> draft.text("title", o.label));
        });
    }

    private String shown(String path, String fallback) {
        String value = draft.value(path);
        return value.isEmpty() ? tr(fallback) : value.replace("minecraft:", "");
    }

    private void toggle(GuiGraphics g, int x, int y, int width, String key, String path) {
        String value = draft.value(path);
        button(g, x, y, width, tr(key) + " · " + tr(value.isEmpty() ? "any" : value), () ->
                draft.set(path, value.isEmpty() ? new JsonPrimitive(true) : value.equals("true") ? new JsonPrimitive(false) : null));
    }

    private void place(GuiGraphics g) {
        button(g, 6, 39, 224, tr("biome") + " · " + shown("location biomes", "any"), () -> {
            var values = new ArrayList<Option>();
            values.add(new Option("", tr("any")));
            Minecraft.getInstance().level.registryAccess().registryOrThrow(Registries.BIOME).keySet().stream().sorted()
                    .forEach(id -> values.add(new Option(id.toString(), Component.translatable(id.toLanguageKey("biome")).getString())));
            list(tr("biome"), values, id -> draft.text("location biomes", id));
        });
        button(g, 6, 55, 224, tr("dimension") + " · " + shown("location dimension", "any"), () -> {
            var values = new ArrayList<Option>();
            values.add(new Option("", tr("any")));
            Minecraft.getInstance().getConnection().levels().forEach(key ->
                    values.add(new Option(key.location().toString(), key.location().getPath())));
            list(tr("dimension"), values, id -> draft.text("location dimension", id));
        });
        range(g, 71, "height", "location position y", -30000000, 30000000);
        range(g, 87, "light", "location light light", 0, 15);
        toggle(g, 6, 103, 110, "sky", "location can_see_sky");
        toggle(g, 119, 103, 111, "smoke", "location smokey");
        if (!block) range(g, 119, "distance", "entity distance absolute", 0, 30000000);
    }

    private void range(GuiGraphics g, int y, String name, String path, int low, int high) {
        label(g, 7, y + 3, 74, tr(name));
        for (int i = 0; i < 2; i++) {
            boolean min = i == 0;
            String field = min ? "min" : "max";
            var element = draft.get(path);
            String current = element != null && element.isJsonPrimitive() ? element.getAsString() : draft.value(path + " " + field);
            if (current.endsWith(".0")) current = current.substring(0, current.length() - 2);
            String old = current;
            button(g, 82 + 75 * i, y, 73, tr(field) + " " + (old.isEmpty() ? "—" : old), () ->
                    edit(tr(name) + " · " + tr(field), old, true, v -> draft.range(path, min, v, low, high)));
        }
    }

    private void flags(GuiGraphics g) {
        String[] names = {"fire", "baby", "ground", "water", "sneak", "sprint", "flying"};
        String[] keys = {"on_fire", "baby", "on_ground", "swimming", "sneaking", "sprinting", "flying"};
        for (int i = 0; i < keys.length; i++) {
            toggle(g, 6 + 113 * (i % 2), 39 + 16 * (i / 2), 110, names[i], "entity flags is_" + keys[i]);
        }
        label(g, 7, 111, 219, tr("toggle_hint"));
    }

    private void properties(GuiGraphics g) {
        var id = ResourceLocation.tryParse(draft.value(targetPath()));
        var target = id == null ? null : BuiltInRegistries.BLOCK.getOptional(id).orElse(null);
        if (target == null) { label(g, 7, 45, 217, tr("need_target")); return; }
        var properties = List.copyOf(target.getStateDefinition().getProperties());
        if (properties.isEmpty()) { label(g, 7, 45, 217, tr("no_properties")); return; }
        propertyOffset = Math.min(propertyOffset, Math.max(0, properties.size() - 5));
        for (int i = propertyOffset; i < Math.min(properties.size(), propertyOffset + 5); i++) {
            Property<?> property = properties.get(i);
            String path = "block state " + property.getName();
            button(g, 6, 39 + (i - propertyOffset) * 16, 224, property.getName() + " · " + shown(path, "any"),
                    () -> propertyValues(property, path));
        }
        label(g, 7, 121, 218, (propertyOffset + 1) + " / " + properties.size());
    }

    private <T extends Comparable<T>> void propertyValues(Property<T> property, String path) {
        var values = new ArrayList<Option>();
        values.add(new Option("", tr("any")));
        for (T value : property.getPossibleValues()) values.add(new Option(property.getName(value), property.getName(value)));
        list(property.getName(), values, id -> draft.text(path, id));
    }

    private void effects(GuiGraphics g) {
        String path = block || playerEffects ? "player effects" : "entity effects";
        String actor = tr(block || playerEffects ? "observer" : "mob");
        if (!effect.isEmpty()) {
            String prefix = path + " " + effect;
            label(g, 7, 41, 219, actor + " · " + effectName(effect));
            range(g, 55, "power", prefix + " amplifier", 0, 255);
            range(g, 71, "ticks", prefix + " duration", 0, Integer.MAX_VALUE);
            toggle(g, 6, 87, 110, "visible", prefix + " visible");
            toggle(g, 119, 87, 111, "ambient", prefix + " ambient");
            button(g, 6, 103, 110, tr("remove"), () -> { draft.set(prefix, null); effect = ""; });
            button(g, 119, 103, 111, tr("apply"), () -> effect = "");
            label(g, 7, 121, 220, tr("ticks_hint"));
            return;
        }
        if (block) label(g, 7, 42, 105, actor);
        else button(g, 6, 39, 110, actor + " ↔", () -> { playerEffects = !playerEffects; effectOffset = 0; });
        button(g, 119, 39, 111, tr("add_effect"), () -> {
            var values = new ArrayList<Option>();
            BuiltInRegistries.MOB_EFFECT.keySet().stream().sorted().forEach(id -> values.add(new Option(id.toString(), effectName(id.toString()))));
            list(tr("effects"), values, id -> {
                effect = id;
                if (draft.get(path + " " + id) == null) draft.set(path + " " + id, new JsonObject());
            });
        });
        var effects = draft.get(path);
        if (effects == null) { label(g, 7, 59, 219, tr("any")); return; }
        var keys = List.copyOf(effects.getAsJsonObject().keySet());
        effectOffset = Math.min(effectOffset, Math.max(0, keys.size() - 4));
        for (int i = effectOffset; i < Math.min(keys.size(), effectOffset + 4); i++) {
            String id = keys.get(i);
            button(g, 6, 55 + (i - effectOffset) * 16, 224, effectName(id) + "  ›", () -> effect = id);
        }
        label(g, 7, 121, 219, (effectOffset + 1) + " / " + keys.size());
    }

    private static String effectName(String id) {
        return BuiltInRegistries.MOB_EFFECT.getOptional(ResourceLocation.parse(id))
                .map(e -> e.getDisplayName().getString()).orElse(id);
    }
}
