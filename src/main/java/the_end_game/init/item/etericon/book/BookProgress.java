package the_end_game.init.item.etericon.book;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.ResourceLocation;
import org.slf4j.Logger;
import the_end_game.init.item.etericon.book.condition.EntryAccess;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class BookProgress {
    public static final int CURRENT_VERSION = 1;
    private static final Logger LOGGER = LogUtils.getLogger();

    public static final Codec<BookProgress> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.optionalFieldOf("version", CURRENT_VERSION).forGetter(BookProgress::version),
            Codec.unboundedMap(ResourceLocation.CODEC, EntryState.CODEC).optionalFieldOf("states", Map.of()).forGetter(BookProgress::states),
            Codec.INT.optionalFieldOf("points", 0).forGetter(BookProgress::researchPoints),
            Codec.list(ResourceLocation.CODEC).optionalFieldOf("theories", List.of()).forGetter(progress -> new ArrayList<>(progress.theories)),
            Codec.list(ResourceLocation.CODEC).optionalFieldOf("crafted", List.of()).forGetter(progress -> new ArrayList<>(progress.crafted)),
            Codec.list(ResourceLocation.CODEC).optionalFieldOf("studied", List.of()).forGetter(progress -> new ArrayList<>(progress.studied)),
            Codec.unboundedMap(ResourceLocation.CODEC, Codec.INT).optionalFieldOf("kills", Map.of()).forGetter(BookProgress::kills),
            Codec.unboundedMap(ResourceLocation.CODEC, Codec.INT).optionalFieldOf("stages", Map.of()).forGetter(BookProgress::stages),
            Codec.list(ResourceLocation.CODEC).optionalFieldOf("forgotten", List.of()).forGetter(progress -> new ArrayList<>(progress.forgotten)),
            ResourceLocation.CODEC.listOf().optionalFieldOf("granted_advancements", List.of()).forGetter(progress -> List.copyOf(progress.grantedAdvancements))
    ).apply(instance, BookProgress::new));

    private final Set<ResourceLocation> grantedAdvancements;
    private Set<ResourceLocation> earnedAdvancements = Set.of();
    private Map<ResourceLocation, Integer> inventory = Map.of();
    private final int version;
    private final Map<ResourceLocation, EntryState> states;
    private int researchPoints;
    private final Set<ResourceLocation> theories;
    private final Set<ResourceLocation> crafted;
    private final Set<ResourceLocation> studied;
    private final Map<ResourceLocation, Integer> kills;
    private final Map<ResourceLocation, Integer> stages;
    private final Set<ResourceLocation> forgotten;

    public BookProgress() { this(CURRENT_VERSION, Map.of(), 0, List.of(), List.of(), List.of(), Map.of(), Map.of(), List.of()); }

    public BookProgress(
            Map<ResourceLocation, EntryState> states,
            int researchPoints,
            List<ResourceLocation> theories,
            List<ResourceLocation> crafted,
            List<ResourceLocation> studied,
            Map<ResourceLocation, Integer> kills
    ) {
        this(CURRENT_VERSION, states, researchPoints, theories, crafted, studied, kills, Map.of(), List.of());
    }

    public BookProgress(
            int version,
            Map<ResourceLocation, EntryState> states,
            int researchPoints,
            List<ResourceLocation> theories,
            List<ResourceLocation> crafted,
            List<ResourceLocation> studied,
            Map<ResourceLocation, Integer> kills,
            List<ResourceLocation> forgotten
    ) {
        this(version, states, researchPoints, theories, crafted, studied, kills, Map.of(), forgotten);
    }

    public BookProgress(
            int version,
            Map<ResourceLocation, EntryState> states,
            int researchPoints,
            List<ResourceLocation> theories,
            List<ResourceLocation> crafted,
            List<ResourceLocation> studied,
            Map<ResourceLocation, Integer> kills,
            Map<ResourceLocation, Integer> stages,
            List<ResourceLocation> forgotten
    ) {
        this(version, states, researchPoints, theories, crafted, studied, kills, stages, forgotten, List.of());
    }

    private BookProgress(
            int version,
            Map<ResourceLocation, EntryState> states,
            int researchPoints,
            List<ResourceLocation> theories,
            List<ResourceLocation> crafted,
            List<ResourceLocation> studied,
            Map<ResourceLocation, Integer> kills,
            Map<ResourceLocation, Integer> stages,
            List<ResourceLocation> forgotten,
            List<ResourceLocation> grantedAdvancements
    ) {
        this.grantedAdvancements = new LinkedHashSet<>(grantedAdvancements);
        this.version = CURRENT_VERSION;
        if (version > CURRENT_VERSION) { LOGGER.warn("Etericon progress version {} is newer than {}", version, CURRENT_VERSION); }
        this.states = new HashMap<>(states);
        this.researchPoints = Math.max(0, researchPoints);
        this.theories = new LinkedHashSet<>(theories);
        this.crafted = new LinkedHashSet<>(crafted);
        this.studied = new LinkedHashSet<>(studied);
        this.kills = new HashMap<>(kills);
        this.stages = new HashMap<>(stages);
        this.forgotten = new LinkedHashSet<>(forgotten);
    }

    public int version() { return this.version; }

    public Map<ResourceLocation, EntryState> states() { return Collections.unmodifiableMap(this.states); }

    public int researchPoints() { return this.researchPoints; }

    public boolean hasAdvancement(ResourceLocation id) {
        return earnedAdvancements.contains(id) || grantedAdvancements.contains(id);
    }

    public Set<ResourceLocation> advancements() {
        if (grantedAdvancements.isEmpty()) { return earnedAdvancements; }
        Set<ResourceLocation> result = new LinkedHashSet<>(earnedAdvancements);
        result.addAll(grantedAdvancements);
        return Collections.unmodifiableSet(result);
    }

    public int itemCount(ResourceLocation id) { return inventory.getOrDefault(id, 0); }

    public void updateRequirements(Set<ResourceLocation> advancements, Map<ResourceLocation, Integer> inventory) {
        this.earnedAdvancements = Set.copyOf(advancements);
        this.inventory = Map.copyOf(inventory);
    }

    public Set<ResourceLocation> completedTheories() { return Collections.unmodifiableSet(this.theories); }

    public Set<ResourceLocation> craftedItems() { return Collections.unmodifiableSet(this.crafted); }

    public Set<ResourceLocation> studiedTargets() { return Collections.unmodifiableSet(this.studied); }

    public Map<ResourceLocation, Integer> kills() { return Collections.unmodifiableMap(this.kills); }

    public Map<ResourceLocation, Integer> stages() { return Collections.unmodifiableMap(this.stages); }

    public int stageOf(ResourceLocation id) { return Math.max(0, this.stages.getOrDefault(id, 0)); }

    public int stageOf(BookEntry entry) { return stageOf(entry.id()); }

    public void setStage(ResourceLocation id, int stage) { this.stages.put(id, Math.max(0, stage)); }

    public void onStageRemoved(BookEntry updated, int removedStage) {
        if (!started(updated)) { return; }
        int completed = stageOf(updated);
        if (completed >= removedStage) { completed--; }
        if (completed >= updated.stages().size() || stateOf(updated) == EntryState.OPENED) {
            open(updated);
            completed = updated.stages().size();
        }
        if (updated.hasStages()) { setStage(updated.id(), completed); }
        else { stages.remove(updated.id()); }
    }

    public void advanceStage(ResourceLocation id) { this.stages.merge(id, 1, Integer::sum); }

    public boolean spendResearchPoints(int amount) {
        if (amount <= 0) { return true; }
        if (this.researchPoints < amount) { return false; }
        this.researchPoints -= amount;
        return true;
    }

    public Set<ResourceLocation> forgotten() { return Collections.unmodifiableSet(this.forgotten); }

    public boolean isForgotten(ResourceLocation id) { return this.forgotten.contains(id); }

    public EntryState stateOf(BookEntry entry) { return this.states.getOrDefault(entry.id(), EntryState.LOCKED); }

    public EntryState stateOf(ResourceLocation id) { return this.states.getOrDefault(id, EntryState.LOCKED); }

    public void setState(ResourceLocation id, EntryState state) {
        if (state == EntryState.OPENED) { restore(id); }
        else if (state == EntryState.LOCKED) { forget(id); }
        else { this.states.put(id, state); this.forgotten.remove(id); }
    }

    public void restore(ResourceLocation id) {
        this.forgotten.remove(id);
        this.states.put(id, EntryState.OPENED);
    }

    public void grantEntries(BookCatalog catalog, Collection<ResourceLocation> ids) {
        applyPendingResets(catalog);
        ArrayDeque<ResourceLocation> pending = new ArrayDeque<>(ids);
        Set<ResourceLocation> visited = new HashSet<>();
        Set<ResourceLocation> chapters = new HashSet<>();
        while (!pending.isEmpty()) {
            ResourceLocation id = pending.removeFirst();
            if (!visited.add(id)) { continue; }
            BookEntry entry = catalog.entry(id);
            if (entry == null) { continue; }
            pending.addAll(entry.requires());
            chapters.add(entry.chapter());
            updateEntryConditions(entry, true);
            open(entry);
        }
        updateChapterConditions(catalog, chapters, true);
        recalculate(catalog);
    }

    private void applyPendingResets(BookCatalog catalog) {
        if (forgotten.isEmpty()) { return; }
        Map<ResourceLocation, List<ResourceLocation>> children = new HashMap<>();
        for (BookEntry entry : catalog.entries().values()) {
            for (ResourceLocation parent : entry.requires()) {
                children.computeIfAbsent(parent, key -> new ArrayList<>()).add(entry.id());
            }
        }
        ArrayDeque<ResourceLocation> pending = new ArrayDeque<>(forgotten);
        while (!pending.isEmpty()) {
            ResourceLocation id = pending.removeFirst();
            for (ResourceLocation child : children.getOrDefault(id, List.of())) {
                if (forgotten.add(child)) { pending.addLast(child); }
            }
        }
        Set<ResourceLocation> chapters = new HashSet<>();
        for (ResourceLocation id : forgotten) {
            states.remove(id);
            stages.remove(id);
            BookEntry entry = catalog.entry(id);
            if (entry == null) { continue; }
            chapters.add(entry.chapter());
            updateEntryConditions(entry, false);
        }
        for (BookEntry entry : catalog.entries().values()) {
            if (!forgotten.contains(entry.id())) { chapters.remove(entry.chapter()); }
        }
        updateChapterConditions(catalog, chapters, false);
        forgotten.clear();
    }

    private void updateChapterConditions(BookCatalog catalog, Set<ResourceLocation> chapters, boolean grant) {
        for (ResourceLocation id : chapters) {
            BookChapter chapter = catalog.chapter(id);
            if (chapter != null && !chapter.startUnlocked()) { updateConditions(chapter.unlocks(), grant); }
        }
    }

    private void updateEntryConditions(BookEntry entry, boolean grant) {
        if (entry.visibility() == EntryVisibility.HIDDEN_UNTIL) { updateConditions(entry.hiddenUntil(), grant); }
        updateConditions(entry.unlocks(), grant);
        for (List<UnlockCondition> stage : entry.stages()) { updateConditions(stage, grant); }
    }

    private void updateConditions(List<UnlockCondition> conditions, boolean grant) {
        for (UnlockCondition condition : conditions) {
            switch (condition) {
                case UnlockCondition.Theory theory -> updateFlag(theories, theory.theory(), grant);
                case UnlockCondition.Craft craft -> updateFlag(crafted, craft.item(), grant);
                case UnlockCondition.Study study -> updateFlag(studied, study.target(), grant);
                case UnlockCondition.Kill kill -> {
                    if (grant) { kills.merge(kill.entity(), kill.count(), Math::max); }
                    else { kills.remove(kill.entity()); }
                }
                case UnlockCondition.Advancement goal -> updateFlag(grantedAdvancements, goal.advancement(), grant);
                case UnlockCondition.Item item -> {}
                case UnlockCondition.Research research -> {}
            }
        }
    }

    private static void updateFlag(Set<ResourceLocation> flags, ResourceLocation id, boolean grant) {
        if (grant) { flags.add(id); }
        else { flags.remove(id); }
    }

    public void resetEntries(BookCatalog catalog) {
        theories.clear();
        crafted.clear();
        studied.clear();
        kills.clear();
        grantedAdvancements.clear();
        states.clear();
        stages.clear();
        forgotten.clear();
        recalculate(catalog);
    }

    public void forget(ResourceLocation id) {
        this.forgotten.add(id);
        this.states.put(id, EntryState.LOCKED);
        this.stages.remove(id);
    }

    public void addResearchPoints(int amount) { if (amount > 0) { this.researchPoints += amount; } }

    public void setResearchPoints(int amount) { this.researchPoints = Math.max(0, amount); }

    public void completeTheory(ResourceLocation theory) { this.theories.add(theory); }

    public void markCrafted(ResourceLocation item) { this.crafted.add(item); }

    public void markStudied(ResourceLocation target) { this.studied.add(target); }

    public void addKill(ResourceLocation entity, int count) { if (count > 0) { this.kills.merge(entity, count, Integer::sum); } }

    public void open(BookEntry entry) {
        this.forgotten.remove(entry.id());
        this.states.put(entry.id(), EntryState.OPENED);
    }

    public boolean requirementsMet(BookEntry entry) { return EntryAccess.requirementsMet(entry, this); }

    public boolean started(BookEntry entry) { return stages.containsKey(entry.id()) || stateOf(entry) == EntryState.OPENED; }

    public void begin(BookEntry entry) {
        if (stateOf(entry) != EntryState.AVAILABLE || started(entry)) { return; }
        if (entry.hasStages() || entry.hasPreview()) { setStage(entry.id(), 0); }
        else { open(entry); }
    }

    public boolean finishStage(BookEntry entry, int expectedStage) {
        if (!started(entry) || stageOf(entry) != expectedStage || !EntryAccess.canPayStage(entry, this)) { return false; }
        advanceStage(entry.id());
        if (stageOf(entry) >= entry.stages().size()) { open(entry); }
        return true;
    }

    public void recalculate(BookCatalog catalog) {
        applyPendingResets(catalog);
        for (BookEntry entry : catalog.entries().values()) {
            EntryState current = this.states.getOrDefault(entry.id(), EntryState.LOCKED);
            if (current == EntryState.OPENED) {
                this.states.put(entry.id(), EntryState.OPENED);
                if (entry.hasStages()) { this.stages.put(entry.id(), entry.stages().size()); }
                continue;
            }
            if (!EntryAccess.isAvailable(entry, this)) {
                this.states.put(entry.id(), EntryState.LOCKED);
                continue;
            }
            this.states.put(entry.id(), EntryState.AVAILABLE);
            if (entry.hasStages() && stageOf(entry) >= entry.stages().size()) { open(entry); }
        }
    }

    public JsonObject toJson() {
        JsonObject json = new JsonObject();
        json.addProperty("version", this.version);
        JsonObject statesJson = new JsonObject();
        for (Map.Entry<ResourceLocation, EntryState> entry : this.states.entrySet()) { statesJson.addProperty(entry.getKey().toString(), entry.getValue().getSerializedName()); }
        json.add("states", statesJson);
        json.addProperty("points", this.researchPoints);
        json.add("advancements", writeSet(earnedAdvancements));
        json.add("granted_advancements", writeSet(grantedAdvancements));
        JsonObject items = new JsonObject();
        inventory.forEach((id, count) -> items.addProperty(id.toString(), count));
        json.add("inventory", items);
        json.add("theories", writeSet(this.theories));
        json.add("crafted", writeSet(this.crafted));
        json.add("studied", writeSet(this.studied));
        JsonObject killsJson = new JsonObject();
        for (Map.Entry<ResourceLocation, Integer> entry : this.kills.entrySet()) { killsJson.addProperty(entry.getKey().toString(), entry.getValue()); }
        json.add("kills", killsJson);
        JsonObject stagesJson = new JsonObject();
        for (Map.Entry<ResourceLocation, Integer> entry : this.stages.entrySet()) { stagesJson.addProperty(entry.getKey().toString(), entry.getValue()); }
        json.add("stages", stagesJson);
        json.add("forgotten", writeSet(this.forgotten));
        return json;
    }

    private static JsonArray writeSet(Set<ResourceLocation> values) {
        JsonArray array = new JsonArray();
        for (ResourceLocation value : values) { array.add(value.toString()); }
        return array;
    }

    public static BookProgress fromJson(JsonObject json) {
        Map<ResourceLocation, EntryState> states = new HashMap<>();
        if (json.has("states") && json.get("states").isJsonObject()) {
            for (Map.Entry<String, JsonElement> entry : json.getAsJsonObject("states").entrySet()) {
                ResourceLocation id = ResourceLocation.tryParse(entry.getKey());
                if (id != null) { states.put(id, EntryState.byName(entry.getValue().getAsString())); }
            }
        }
        int points = json.has("points") ? json.get("points").getAsInt() : 0;
        List<ResourceLocation> theories = readSet(json, "theories");
        List<ResourceLocation> crafted = readSet(json, "crafted");
        List<ResourceLocation> studied = readSet(json, "studied");
        List<ResourceLocation> forgotten = readSet(json, "forgotten");
        int version = json.has("version") ? json.get("version").getAsInt() : 0;
        Map<ResourceLocation, Integer> kills = new HashMap<>();
        if (json.has("kills") && json.get("kills").isJsonObject()) {
            for (Map.Entry<String, JsonElement> entry : json.getAsJsonObject("kills").entrySet()) {
                ResourceLocation id = ResourceLocation.tryParse(entry.getKey());
                if (id != null) { kills.put(id, entry.getValue().getAsInt()); }
            }
        }
        Map<ResourceLocation, Integer> stages = new HashMap<>();
        if (json.has("stages") && json.get("stages").isJsonObject()) {
            for (Map.Entry<String, JsonElement> entry : json.getAsJsonObject("stages").entrySet()) {
                ResourceLocation id = ResourceLocation.tryParse(entry.getKey());
                if (id != null) { stages.put(id, Math.max(0, entry.getValue().getAsInt())); }
            }
        }
        BookProgress progress = new BookProgress(version, states, points, theories, crafted, studied, kills, stages, forgotten, readSet(json, "granted_advancements"));
        Map<ResourceLocation, Integer> inventory = new HashMap<>();
        if (json.has("inventory") && json.get("inventory").isJsonObject()) {
            json.getAsJsonObject("inventory").entrySet().forEach(pair -> {
                ResourceLocation id = ResourceLocation.tryParse(pair.getKey());
                if (id != null) { inventory.put(id, pair.getValue().getAsInt()); }
            });
        }
        progress.updateRequirements(new LinkedHashSet<>(readSet(json, "advancements")), inventory);
        return progress;
    }

    private static List<ResourceLocation> readSet(JsonObject json, String key) {
        List<ResourceLocation> result = new ArrayList<>();
        if (json.has(key) && json.get(key).isJsonArray()) {
            for (JsonElement element : json.getAsJsonArray(key)) {
                ResourceLocation id = ResourceLocation.tryParse(element.getAsString());
                if (id != null) { result.add(id); }
            }
        }
        return result;
    }
}
