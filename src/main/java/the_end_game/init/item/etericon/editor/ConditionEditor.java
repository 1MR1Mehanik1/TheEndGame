package the_end_game.init.item.etericon.editor;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import the_end_game.Main;
import the_end_game.init.item.etericon.book.BookManager;
import the_end_game.init.item.etericon.book.UnlockCondition;
import the_end_game.init.item.etericon.book.condition.ResearchConditions;
import the_end_game.init.item.etericon.network.editor.EditConditionPayload;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.UUID;

public final class ConditionEditor {
    private ConditionEditor() {}

    public static String handle(ServerPlayer player, EditConditionPayload message) {
        if (!BookManager.version().equals(message.version())) return "stale";
        var catalog = BookManager.getOrJavaOnly();
        var entry = catalog.entry(message.entry());
        if (entry == null || !entry.id().equals(EtericonEditor.parseId(entry.id().toString()))
                || !EtericonEditor.isEditable(player, entry.id())) return "readonly";
        int stage = message.stage();
        if (stage < 0 || stage > entry.stages().size()) return "stale";
        var tasks = stage == 0 ? entry.unlocks() : entry.stages().get(stage - 1);
        int index = message.index();
        if (index < -1 || index >= tasks.size()) return "stale";
        ResourceLocation previous = null;
        if (index >= 0) {
            if (message.kill() && tasks.get(index) instanceof UnlockCondition.Kill kill) previous = kill.entity();
            else if (!message.kill() && tasks.get(index) instanceof UnlockCondition.Study study) previous = study.target();
            else return "stale";
        }
        if (message.data().isEmpty()) {
            if (previous == null) return "invalid";
            var source = ResearchConditions.definition(previous);
            if (source != null) return source.toString().length() <= EditConditionPayload.LIMIT ? source.toString() : "large";
            boolean block = !message.kill() && BuiltInRegistries.BLOCK.containsKey(previous);
            if (!block && !BuiltInRegistries.ENTITY_TYPE.containsKey(previous)) return "invalid";
            JsonObject target = new JsonObject();
            target.addProperty(block ? "blocks" : "type", previous.toString());
            JsonObject root = new JsonObject();
            root.add(block ? "block" : "entity", target);
            return root.toString();
        }
        if (message.count() < 1 || message.count() > 9999999) return "invalid";
        if (message.data().equals("same")) {
            if (previous == null) return "invalid";
            if (!message.kill()) return "saved";
            var updated = EntrySettings.withCondition(entry, stage, index, new UnlockCondition.Kill(previous, message.count()));
            return updated != null && EtericonEditor.replace(player, catalog, updated) ? "saved" : "write";
        }
        var created = new ArrayList<Path>();
        boolean committed = false;
        try {
            JsonObject data = JsonParser.parseString(message.data()).getAsJsonObject();
            data.addProperty("action", message.kill() ? "kill" : "study");
            String title = data.get("title").getAsString().strip();
            if (title.isBlank() || title.length() > 128 || data.toString().length() > EditConditionPayload.LIMIT) return "invalid";
            data.addProperty("title", title);
            boolean unchanged = previous != null && data.equals(ResearchConditions.definition(previous));
            var id = unchanged ? previous : ResourceLocation.fromNamespaceAndPath(Main.MOD_ID, "editor/" + UUID.randomUUID());
            UnlockCondition task = message.kill() ? new UnlockCondition.Kill(id, message.count()) : new UnlockCondition.Study(id);
            var updated = EntrySettings.withCondition(entry, stage, index, task);
            if (updated == null) return "stale";
            Runnable publish = unchanged ? null : ResearchConditions.prepareAddition(player, id, data);
            if (!unchanged) {
                if (publish == null) return "invalid";
                String json = new GsonBuilder().setPrettyPrinting().create().toJson(data);
                for (Path dir : EtericonEditor.entryDirectories(player)) {
                    var path = dir.resolveSibling("conditions").resolve(id.getPath() + ".json");
                    Files.createDirectories(path.getParent());
                    Files.writeString(path, json, StandardOpenOption.CREATE_NEW);
                    created.add(path);
                }
            }
            if (!EtericonEditor.replace(player, catalog, updated)) return "write";
            committed = true;
            if (publish != null) publish.run();
            return "saved";
        } catch (IOException | RuntimeException error) {
            LogUtils.getLogger().warn("Cannot save Etericon condition for {}", entry.id(), error);
            return error instanceof IOException ? "write" : "invalid";
        } finally {
            if (!committed) for (Path path : created) {
                try { Files.deleteIfExists(path); }
                catch (IOException error) { LogUtils.getLogger().warn("Cannot remove incomplete condition {}", path, error); }
            }
        }
    }
}
