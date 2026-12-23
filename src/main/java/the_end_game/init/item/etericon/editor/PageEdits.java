package the_end_game.init.item.etericon.editor;

import com.google.gson.*;
import net.minecraft.core.HolderLookup;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import the_end_game.init.item.etericon.book.*;
import the_end_game.init.item.etericon.network.editor.EditPagesPayload;

import java.util.ArrayList;
import java.util.List;

public final class PageEdits {
    private PageEdits() {}

    public static JsonArray groups(BookEntry entry, HolderLookup.Provider provider) {
        var result = new JsonArray();
        var groups = new ArrayList<>(List.of(entry.pages(), entry.availablePages(), entry.openedPages()));
        groups.addAll(entry.stagePages());
        for (var pages : groups) {
            var group = new JsonArray();
            for (var page : pages) group.add(page.toJson(provider));
            result.add(group);
        }
        return result;
    }

    private static void validate(JsonElement value, int depth) {
        if (depth > 32) throw new IllegalArgumentException();
        if (value.isJsonObject()) {
            var object = value.getAsJsonObject();
            for (var e : object.entrySet()) validate(e.getValue(), depth + 1);
            if (object.has("type") && object.has("scale")) {
                float scale = object.get("scale").getAsFloat();
                if (!Float.isFinite(scale) || scale < 0.05F || scale > 16) throw new IllegalArgumentException();
            }
            if (object.has("children")) checkSide(object.getAsJsonArray("children"));
        } else if (value.isJsonArray()) {
            for (var item : value.getAsJsonArray()) validate(item, depth + 1);
        }
    }

    private static void checkSide(JsonArray side) {
        if (side == null) return;
        if (side.size() > 256) throw new IllegalArgumentException();
        for (var item : side) {
            var obj = item.getAsJsonObject();
            for (String key : List.of("x", "y", "width", "height", "gap", "image_width")) {
                if (!obj.has(key)) continue;
                int n = obj.get(key).getAsInt();
                if (Math.abs((long) n) > 2048 || (key.endsWith("width") || key.equals("height")) && n < 1)
                    throw new IllegalArgumentException();
            }
        }
    }

    public static BookPage parse(JsonObject page, HolderLookup.Provider provider) {
        validate(page, 0);
        checkSide(page.getAsJsonArray("left"));
        checkSide(page.getAsJsonArray("right"));
        var id = page.has("id") ? ResourceLocation.parse(page.get("id").getAsString()) : null;
        var parsed = BookPage.fromJson(page, provider, id);
        verify(page.getAsJsonArray("left"), parsed.left());
        verify(page.getAsJsonArray("right"), parsed.right());
        return parsed;
    }

    private static void verify(JsonArray side, List<BookElement> parsed) {
        if (side == null) return;
        if (side.size() != parsed.size()) throw new IllegalArgumentException();
        for (int i = 0; i < parsed.size(); i++) {
            if (parsed.get(i).content() instanceof BookContent.Container box)
                verify(side.get(i).getAsJsonObject().getAsJsonArray("children"), box.children());
        }
    }

    public static BookEntry apply(BookEntry e, JsonArray data, HolderLookup.Provider provider) {
        if (data.size() != e.stages().size() + 3) throw new IllegalArgumentException();
        var groups = new ArrayList<List<BookPage>>();
        for (var group : data) {
            var pages = new ArrayList<BookPage>();
            if (group.getAsJsonArray().size() > 256) throw new IllegalArgumentException();
            for (var page : group.getAsJsonArray()) pages.add(parse(page.getAsJsonObject(), provider));
            groups.add(pages);
        }
        return new BookEntry(e.id(), e.chapter(), e.title(), e.tooltip(), e.shape(), e.x(), e.y(), e.requires(),
                e.unlocks(), e.startUnlocked(), e.visibility(), e.icon(), groups.get(0), groups.get(1), groups.get(2),
                e.stages(), e.hiddenUntil(), groups.subList(3, groups.size()), e.stageFill(), e.requiredStages(), e.appearance());
    }

    public static String save(ServerPlayer player, EditPagesPayload edit) {
        if (!BookManager.version().equals(edit.version())) return "stale";
        var catalog = BookManager.getOrJavaOnly();
        var entry = catalog.entry(edit.entry());
        if (entry == null) return "stale";
        try {
            var next = apply(entry, JsonParser.parseString(edit.data()).getAsJsonArray(), player.registryAccess());
            return EtericonEditor.replace(player, catalog, next) ? "saved" : "readonly";
        } catch (RuntimeException invalid) {
            return "invalid";
        }
    }
}
