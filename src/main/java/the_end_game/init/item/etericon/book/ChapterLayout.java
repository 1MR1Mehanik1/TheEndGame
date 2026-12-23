package the_end_game.init.item.etericon.book;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public record ChapterLayout(BookIcon background, List<Decoration> objects, ResourceLocation focus, String group) {
    public ChapterLayout(BookIcon background, List<Decoration> objects, ResourceLocation focus) {
        this(background, objects, focus, "");
    }

    public ChapterLayout withGroup(String name) { return new ChapterLayout(background, objects, focus, name); }

    public ChapterLayout(BookIcon background, List<Decoration> objects) { this(background, objects, null); }

    public ChapterLayout withObjects(List<Decoration> values) { return new ChapterLayout(background, values, focus, group); }

    public static final ChapterLayout EMPTY = new ChapterLayout(null, List.of());

    public ChapterLayout {
        objects = List.copyOf(objects);
    }

    public record Decoration(UUID id, int x, int y, int size, BookIcon icon, int rotation, ResourceLocation link) {
        public Decoration(UUID id, int x, int y, int size, BookIcon icon) {
            this(id, x, y, size, icon, 0, null);
        }

        public Decoration at(UUID key, int left, int top) {
            return new Decoration(key, left, top, size, icon, rotation, link);
        }

        public Decoration transform(int grow, int turn) {
            return new Decoration(id, x, y, size + grow, icon, rotation + turn, link);
        }

        public Decoration {
            rotation = Math.floorMod(rotation, 360);
            size = Math.clamp(size, 4, 256);
        }
    }

    public void write(JsonObject chapter) {
        if (!group.isBlank()) chapter.addProperty("chapter_group", group);
        if (focus != null) chapter.addProperty("map_focus", focus.toString());
        if (background != null) chapter.add("map_background", background.toJson());
        if (objects.isEmpty()) return;
        var array = new JsonArray();
        for (var object : objects) {
            var json = new JsonObject();
            json.addProperty("id", object.id.toString());
            json.addProperty("x", object.x);
            json.addProperty("y", object.y);
            json.addProperty("size", object.size);
            if (object.rotation != 0) json.addProperty("rotation", object.rotation);
            if (object.link != null) json.addProperty("link", object.link.toString());
            json.add("icon", object.icon.toJson());
            array.add(json);
        }
        chapter.add("map_objects", array);
    }

    public static ChapterLayout read(JsonObject chapter) {
        var objects = new ArrayList<Decoration>();
        if (chapter.has("map_objects")) {
            for (var element : chapter.getAsJsonArray("map_objects")) {
                var json = element.getAsJsonObject();
                var icon = BookIcon.fromJson(json.get("icon"));
                if (icon == null) continue;
                var id = json.has("id") ? UUID.fromString(json.get("id").getAsString()) : new UUID(0, objects.size());
                objects.add(new Decoration(id, json.get("x").getAsInt(), json.get("y").getAsInt(),
                        json.has("size") ? json.get("size").getAsInt() : 24, icon,
                        json.has("rotation") ? json.get("rotation").getAsInt() : 0,
                        json.has("link") ? ResourceLocation.tryParse(json.get("link").getAsString()) : null));
            }
        }
        return new ChapterLayout(BookIcon.fromJson(chapter.get("map_background")), objects,
                chapter.has("map_focus") ? ResourceLocation.tryParse(chapter.get("map_focus").getAsString()) : null,
                chapter.has("chapter_group") ? chapter.get("chapter_group").getAsString().strip() : "");
    }
}
