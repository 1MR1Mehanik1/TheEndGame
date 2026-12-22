package the_end_game.init.item.theory.research;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.JsonOps;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class TheoryResearchRegistry extends SimpleJsonResourceReloadListener {
    private static volatile Map<ResourceLocation, TheoryResearch> rules = Map.of();
    private static volatile List<Research> clientEntries = List.of();
    private final HolderLookup.Provider registries;

    private TheoryResearchRegistry(HolderLookup.Provider registries) {
        super(new Gson(), "theories");
        this.registries = registries;
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent event) ->
                event.addListener(new TheoryResearchRegistry(event.getRegistryAccess())));
        NeoForge.EVENT_BUS.addListener((OnDatapackSyncEvent event) -> {
            var payload = new TheoryCatalogPayload(rules.entrySet().stream()
                    .map(entry -> Research.preview(entry.getKey(), entry.getValue())).toList());
            event.getRelevantPlayers().forEach(player -> PacketDistributor.sendToPlayer(player, payload));
        });
    }

    @Override protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
        rules = loadRules(files, registries, "theories");
    }

    public static Map<ResourceLocation, TheoryResearch> loadRules(Map<ResourceLocation, JsonElement> files,
                                                                 HolderLookup.Provider registries, String directory) {
        var ops = registries.createSerializationContext(JsonOps.INSTANCE);
        var loaded = new java.util.ArrayList<RankedTheory>();
        files.forEach((id, json) -> {
            var result = TheoryResearch.CODEC.parse(ops, json);
            result.error().ifPresent(error -> LogUtils.getLogger().error("Invalid {} entry {}: {}", directory, id, error.message()));
            result.result().ifPresent(rule -> {
                var normalized = TheoryResearch.CODEC.encodeStart(ops, rule);
                normalized.error().ifPresent(error -> LogUtils.getLogger().error("Cannot rank theory {}: {}", id, error.message()));
                normalized.result().ifPresent(data -> loaded.add(new RankedTheory(id, rule, conditionCount(data.getAsJsonObject()))));
            });
        });
        Map<ResourceLocation, TheoryResearch> sorted = new LinkedHashMap<>();
        loaded.sort(RankedTheory.ORDER);
        loaded.forEach(entry -> sorted.put(entry.id(), entry.rule()));
        return java.util.Collections.unmodifiableMap(sorted);
    }

    record RankedTheory(ResourceLocation id, TheoryResearch rule, int conditions) {
        static final Comparator<RankedTheory> ORDER = Comparator.comparingInt(RankedTheory::conditions)
                .thenComparingInt(entry -> entry.rule().priority()).reversed().thenComparing(RankedTheory::id);
    }

    static int conditionCount(JsonObject definition) {
        int count = 0;
        for (String section : List.of("block", "entity", "location", "player")) {
            if (!definition.has(section)) continue;
            for (var field : definition.getAsJsonObject(section).entrySet()) {
                if (section.equals("block") && field.getKey().equals("blocks")) continue;
                if (section.equals("entity") && field.getKey().equals("type")) continue;
                count += countPredicate(field.getKey(), field.getValue());
            }
        }
        return count;
    }

    private static int countPredicate(String key, JsonElement value) {
        if (value.isJsonArray()) return value.getAsJsonArray().isEmpty() ? 0 : 1;
        if (!value.isJsonObject()) return 1;
        JsonObject fields = value.getAsJsonObject();
        if (fields.has("min") || fields.has("max")) return 1;
        int count = switch (key) {
            case "effects" -> fields.size();
            case "vehicle", "passenger", "targeted_entity", "stepping_on", "movement_affected_by" -> 1;
            default -> 0;
        };
        for (var field : fields.entrySet()) count += countPredicate(field.getKey(), field.getValue());
        return count;
    }

    static Map<ResourceLocation, TheoryResearch> rules() { return rules; }
    public static Set<ResourceLocation> ids() { return rules.keySet(); }
    public static TheoryResearch get(ResourceLocation id) { return id == null ? null : rules.get(id); }
    static void updateClient(List<Research> entries) { clientEntries = List.copyOf(entries); }
    public static List<Research> all() { return clientEntries; }

    public record Research(ResourceLocation id, float chance, int minDifficulty, int maxDifficulty,
                           boolean block, ResourceLocation icon) {
        static Research preview(ResourceLocation id, TheoryResearch rule) {
            var icon = rule.block().isPresent()
                    ? rule.block().get().blocks().orElseThrow().stream().findFirst().map(h -> BuiltInRegistries.BLOCK.getKey(h.value()))
                    : rule.entity().orElseThrow().entityType().orElseThrow().types().stream().findFirst().map(h -> BuiltInRegistries.ENTITY_TYPE.getKey(h.value()));
            return new Research(id, rule.chance(), rule.minDifficulty(), rule.maxDifficulty(), rule.block().isPresent(), icon.orElse(null));
        }

        public Block blockIcon() { return block && icon != null ? BuiltInRegistries.BLOCK.get(icon) : null; }
        public EntityType<?> entityIcon() { return !block && icon != null ? BuiltInRegistries.ENTITY_TYPE.get(icon) : null; }
    }
}
