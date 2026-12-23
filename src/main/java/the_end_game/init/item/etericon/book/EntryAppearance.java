package the_end_game.init.item.etericon.book;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public record EntryAppearance(int size, Map<ResourceLocation, Line> lines) {
    public static final EntryAppearance DEFAULT = new EntryAppearance(24, Map.of());

    public EntryAppearance {
        size = Math.clamp(size, 12, 72);
        lines = Map.copyOf(lines);
    }

    public record Curve(int ax, int ay, int bx, int by) {}

    public record Line(boolean hidden, Curve curve) {
        public static final Line DEFAULT = new Line(false, null);

        public void write(JsonObject json) {
            if (hidden) json.addProperty("hide_line", true);
            if (curve != null) {
                var values = new JsonArray();
                values.add(curve.ax());
                values.add(curve.ay());
                values.add(curve.bx());
                values.add(curve.by());
                json.add("curve", values);
            }
        }

        public static Line read(JsonObject json) {
            Curve curve = null;
            if (json.has("curve") && json.get("curve").isJsonArray()) {
                var values = json.getAsJsonArray("curve");
                if (values.size() == 4) curve = new Curve(values.get(0).getAsInt(), values.get(1).getAsInt(),
                        values.get(2).getAsInt(), values.get(3).getAsInt());
            }
            return new Line(json.has("hide_line") && json.get("hide_line").getAsBoolean(), curve);
        }
    }

    public Line line(ResourceLocation id) { return lines.getOrDefault(id, Line.DEFAULT); }

    public EntryAppearance withLine(ResourceLocation parent, Line line) {
        var next = new LinkedHashMap<>(lines);
        if (line.equals(Line.DEFAULT)) next.remove(parent);
        else next.put(parent, line);
        return new EntryAppearance(size, next);
    }

    public EntryAppearance remap(List<ResourceLocation> parents, Map<ResourceLocation, ResourceLocation> copies) {
        if (lines.isEmpty()) return this;
        var next = new LinkedHashMap<ResourceLocation, Line>();
        lines.forEach((id, line) -> {
            var mapped = copies.getOrDefault(id, id);
            if (parents.contains(mapped)) next.put(mapped, line);
        });
        return new EntryAppearance(size, next);
    }
}
