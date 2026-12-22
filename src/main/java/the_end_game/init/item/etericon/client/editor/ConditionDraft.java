package the_end_game.init.item.etericon.client.editor;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;

final class ConditionDraft {
    final JsonObject data;

    ConditionDraft(JsonObject data) { this.data = data; }

    JsonElement get(String path) {
        JsonElement current = data;
        for (String part : path.split(" ")) {
            if (current == null || !current.isJsonObject()) return null;
            current = current.getAsJsonObject().get(part);
        }
        return current;
    }

    String value(String path) {
        JsonElement value = get(path);
        if (value == null) return "";
        if (value.isJsonPrimitive()) return value.getAsString();
        if (value.isJsonArray()) return String.join(", ", value.getAsJsonArray().asList().stream().map(JsonElement::getAsString).toList());
        return "…";
    }

    void text(String path, String value) {
        set(path, value.isBlank() ? null : new JsonPrimitive(value));
    }

    void set(String path, JsonElement value) {
        String[] parts = path.split(" ");
        JsonObject parent = data;
        for (int i = 0; i < parts.length - 1; i++) {
            if (!parent.has(parts[i]) || !parent.get(parts[i]).isJsonObject()) {
                if (value == null) return;
                parent.add(parts[i], new JsonObject());
            }
            parent = parent.getAsJsonObject(parts[i]);
        }
        if (value == null) {
            parent.remove(parts[parts.length - 1]);
            if (parent.size() == 0 && parts.length > 1) {
                String prefix = path.substring(0, path.lastIndexOf(' '));
                if (!prefix.matches("(entity|player) effects [^ ]+")) set(prefix, null);
            }
        } else parent.add(parts[parts.length - 1], value);
    }

    boolean range(String path, boolean minimum, String input, int low, int high) {
        JsonElement current = get(path);
        JsonObject range = new JsonObject();
        if (current != null && current.isJsonPrimitive()) {
            range.add("min", current);
            range.add("max", current);
        } else if (current != null) range = current.getAsJsonObject().deepCopy();
        String key = minimum ? "min" : "max";
        if (input.isBlank()) range.remove(key);
        else {
            int n = Integer.parseInt(input);
            if (n < low || n > high) return false;
            range.addProperty(key, n);
        }
        if (range.has("min") && range.has("max") && range.get("min").getAsDouble() > range.get("max").getAsDouble()) return false;
        set(path, range.size() == 0 ? null : range);
        return true;
    }
}
