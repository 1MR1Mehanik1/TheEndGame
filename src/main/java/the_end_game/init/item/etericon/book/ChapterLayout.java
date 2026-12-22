package the_end_game.init.item.etericon.book;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public record ChapterLayout(BookIcon background, List<Decoration> objects) {
    public static final ChapterLayout EMPTY = new ChapterLayout(null, List.of());

    public ChapterLayout {
        objects = List.copyOf(objects);
    }

    public record Decoration(UUID id, int x, int y, int size, BookIcon icon) {
        public Decoration {
            size = Math.clamp(size, 4, 256);
        }
    }

    public void write(JsonObject chapter) {
        if (background != null) chapter.add("map_background", background.toJson());
        if (objects.isEmpty()) return;
        var array = new JsonArray();
        for (var object : objects) {
            var json = new JsonObject();
            json.addProperty("id", object.id.toString());
            json.addProperty("x", object.x);
            json.addProperty("y", object.y);
            json.addProperty("size", object.size);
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
                        json.has("size") ? json.get("size").getAsInt() : 24, icon));
            }
        }
        return new ChapterLayout(BookIcon.fromJson(chapter.get("map_background")), objects);
    }
}
