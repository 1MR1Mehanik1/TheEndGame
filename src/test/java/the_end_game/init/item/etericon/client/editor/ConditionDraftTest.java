package the_end_game.init.item.etericon.client.editor;

import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import net.minecraft.core.HolderLookup;
import net.minecraft.resources.ResourceLocation;
import the_end_game.init.item.theory.research.TheoryResearchRegistry;

import java.util.Map;

public final class ConditionDraftTest {
    public static void run(HolderLookup.Provider registries) {
        var draft = new ConditionDraft(new JsonObject());
        draft.text("entity type", "minecraft:zombie");
        draft.text("location biomes", "minecraft:swamp");
        draft.text("location dimension", "minecraft:overworld");
        draft.set("player flags is_sneaking", new JsonPrimitive(true));
        draft.set("entity flags is_on_fire", new JsonPrimitive(false));
        String height = "location position y";
        if (!draft.range(height, true, "-20", -64, 320) || !draft.range(height, false, "90", -64, 320)
                || draft.range(height, false, "-30", -64, 320) || !draft.value(height + " max").equals("90"))
            throw new AssertionError("Height validation");
        String effect = "entity effects minecraft:weakness";
        draft.set(effect, new JsonObject());
        draft.range(effect + " duration", true, "100", 0, 1000);
        draft.range(effect + " duration", true, "", 0, 1000);
        if (!draft.get(effect).getAsJsonObject().isEmpty()) throw new AssertionError("Clearing effect duration");
        draft.range(effect + " amplifier", true, "1", 0, 255);
        draft.set("entity effects minecraft:slowness", new JsonObject());
        var id = ResourceLocation.parse("test:visual");
        var rules = TheoryResearchRegistry.loadRules(Map.of(id, draft.data), registries, "conditions");
        if (!rules.containsKey(id) || rules.get(id).entity().orElseThrow().effects().isEmpty())
            throw new AssertionError("Visual mob condition");
        draft.set("entity", null);
        draft.text("block blocks", "minecraft:oak_log");
        draft.text("block state axis", "y");
        draft.range(height, true, "", -64, 320);
        draft.range(height, false, "", -64, 320);
        if (draft.get("location position") != null || draft.get("location biomes") == null)
            throw new AssertionError("Clearing ranges");
        if (!TheoryResearchRegistry.loadRules(Map.of(id, draft.data), registries, "conditions").containsKey(id))
            throw new AssertionError("Visual block condition");
    }
}
