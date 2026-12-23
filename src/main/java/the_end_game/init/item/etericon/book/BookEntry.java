package the_end_game.init.item.etericon.book;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import the_end_game.init.item.etericon.book.condition.EntryAccess;
import the_end_game.init.item.etericon.book.data.BookJson;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

public final class BookEntry {
    public static final int MAP_LIMIT = 640;
    private final ResourceLocation id;
    private final ResourceLocation chapter;
    private final Component title;
    private final Component tooltip;
    private final UnlockShape shape;
    private final StageFill stageFill;
    private final Map<ResourceLocation, Integer> requiredStages;
    private final float x;
    private final float y;
    private final List<ResourceLocation> requires;
    private final List<UnlockCondition> unlocks;
    private final boolean startUnlocked;
    private final EntryVisibility visibility;
    private final BookIcon icon;
    private final List<BookPage> pages;
    private final List<BookPage> availablePages;
    private final List<BookPage> openedPages;
    private final List<List<UnlockCondition>> stages;
    private final List<List<BookPage>> stagePages;
    private final List<UnlockCondition> hiddenUntil;

    public BookEntry(ResourceLocation id, ResourceLocation chapter, Component title, Component tooltip, UnlockShape shape, float x, float y,
            List<ResourceLocation> requires, List<UnlockCondition> unlocks,
            boolean startUnlocked, EntryVisibility visibility, BookIcon icon,
            List<BookPage> pages, List<BookPage> availablePages, List<BookPage> openedPages) {
        this(id, chapter, title, tooltip, shape, x, y, requires, unlocks, startUnlocked, visibility, icon, pages, availablePages, openedPages, List.of(), List.of());
    }

    public BookEntry(ResourceLocation id, ResourceLocation chapter, Component title, Component tooltip, UnlockShape shape, float x, float y,
            List<ResourceLocation> requires, List<UnlockCondition> unlocks,
            boolean startUnlocked, EntryVisibility visibility, BookIcon icon,
            List<BookPage> pages, List<BookPage> availablePages, List<BookPage> openedPages,
            List<List<UnlockCondition>> stages, List<UnlockCondition> hiddenUntil) {
        this(id, chapter, title, tooltip, shape, x, y, requires, unlocks, startUnlocked, visibility, icon,
                pages, availablePages, openedPages, stages, hiddenUntil, List.of());
    }

    public BookEntry(ResourceLocation id, ResourceLocation chapter, Component title, Component tooltip, UnlockShape shape, float x, float y,
            List<ResourceLocation> requires, List<UnlockCondition> unlocks,
            boolean startUnlocked, EntryVisibility visibility, BookIcon icon,
            List<BookPage> pages, List<BookPage> availablePages, List<BookPage> openedPages,
            List<List<UnlockCondition>> stages, List<UnlockCondition> hiddenUntil, List<List<BookPage>> stagePages) {
        this(id, chapter, title, tooltip, shape, x, y, requires, unlocks, startUnlocked, visibility, icon,
                pages, availablePages, openedPages, stages, hiddenUntil, stagePages, StageFill.BOTTOM_UP);
    }

    public BookEntry(ResourceLocation id, ResourceLocation chapter, Component title, Component tooltip, UnlockShape shape, float x, float y,
            List<ResourceLocation> requires, List<UnlockCondition> unlocks,
            boolean startUnlocked, EntryVisibility visibility, BookIcon icon,
            List<BookPage> pages, List<BookPage> availablePages, List<BookPage> openedPages,
            List<List<UnlockCondition>> stages, List<UnlockCondition> hiddenUntil, List<List<BookPage>> stagePages, StageFill stageFill) {
        this(id, chapter, title, tooltip, shape, x, y, requires, unlocks, startUnlocked, visibility, icon,
                pages, availablePages, openedPages, stages, hiddenUntil, stagePages, stageFill, Map.of());
    }

    public BookEntry(ResourceLocation id, ResourceLocation chapter, Component title, Component tooltip, UnlockShape shape, float x, float y,
            List<ResourceLocation> requires, List<UnlockCondition> unlocks,
            boolean startUnlocked, EntryVisibility visibility, BookIcon icon,
            List<BookPage> pages, List<BookPage> availablePages, List<BookPage> openedPages,
            List<List<UnlockCondition>> stages, List<UnlockCondition> hiddenUntil, List<List<BookPage>> stagePages, StageFill stageFill,
            Map<ResourceLocation, Integer> requiredStages) {
        this(id, chapter, title, tooltip, shape, x, y, requires, unlocks, startUnlocked, visibility, icon,
                pages, availablePages, openedPages, stages, hiddenUntil, stagePages, stageFill, requiredStages, EntryAppearance.DEFAULT);
    }

    private final EntryAppearance appearance;

    public EntryAppearance appearance() { return appearance; }

    public BookEntry withAppearance(EntryAppearance value) {
        return new BookEntry(id, chapter, title, tooltip, shape, x, y, requires, unlocks, startUnlocked, visibility,
                icon, pages, availablePages, openedPages, stages, hiddenUntil, stagePages, stageFill, requiredStages, value);
    }

    public BookEntry(ResourceLocation id, ResourceLocation chapter, Component title, Component tooltip, UnlockShape shape, float x, float y,
            List<ResourceLocation> requires, List<UnlockCondition> unlocks,
            boolean startUnlocked, EntryVisibility visibility, BookIcon icon,
            List<BookPage> pages, List<BookPage> availablePages, List<BookPage> openedPages,
            List<List<UnlockCondition>> stages, List<UnlockCondition> hiddenUntil, List<List<BookPage>> stagePages, StageFill stageFill,
            Map<ResourceLocation, Integer> requiredStages, EntryAppearance appearance) {
        this.appearance = appearance.remap(requires, Map.of());
        var thresholds = new java.util.LinkedHashMap<ResourceLocation, Integer>();
        for (var parent : requires) {
            int stage = requiredStages.getOrDefault(parent, 0);
            if (stage > 0) thresholds.put(parent, stage);
        }
        this.requiredStages = Map.copyOf(thresholds);
        this.stageFill = stageFill == null ? StageFill.BOTTOM_UP : stageFill;
        this.id = id;
        this.chapter = chapter;
        this.title = title == null ? Component.literal(id.toString()) : title;
        this.tooltip = tooltip == null ? Component.empty() : tooltip;
        this.shape = shape == null ? UnlockShape.CIRCLE : shape;
        this.x = x;
        this.y = y;
        this.requires = List.copyOf(requires);
        this.unlocks = List.copyOf(unlocks);
        this.startUnlocked = startUnlocked;
        this.visibility = visibility == null ? EntryVisibility.ALWAYS : visibility;
        this.icon = icon == null ? new BookIcon.ItemIcon(new ItemStack(Items.BOOK), 16, 16) : icon;
        this.pages = List.copyOf(pages);
        this.availablePages = List.copyOf(availablePages);
        this.openedPages = List.copyOf(openedPages);
        this.stages = copyStages(stages);
        List<List<BookPage>> grouped = new ArrayList<>();
        for (int i = 0; i < stages.size(); i++) {
            grouped.add(i < stagePages.size() ? List.copyOf(stagePages.get(i)) : List.of());
        }
        this.stagePages = List.copyOf(grouped);
        this.hiddenUntil = List.copyOf(hiddenUntil);
    }

    private static List<List<UnlockCondition>> copyStages(List<List<UnlockCondition>> stages) {
        List<List<UnlockCondition>> copy = new ArrayList<>();
        for (List<UnlockCondition> stage : stages) { copy.add(List.copyOf(stage)); }
        return List.copyOf(copy);
    }

    public ResourceLocation id() { return this.id; }
    public ResourceLocation chapter() { return this.chapter; }
    public Component title() { return this.title; }
    public Component tooltip() { return this.tooltip; }
    public int requiredStage(ResourceLocation parent) { return requiredStages.getOrDefault(parent, 0); }
    public Map<ResourceLocation, Integer> requiredStages() { return requiredStages; }

    public BookEntry moved(float dx, float dy) {
        return new BookEntry(id, chapter, title, tooltip, shape, x + dx, y + dy, requires, unlocks, startUnlocked,
                visibility, icon, pages, availablePages, openedPages, stages, hiddenUntil, stagePages, stageFill, requiredStages, appearance);
    }

    public StageFill stageFill() { return stageFill; }
    public UnlockShape shape() { return this.shape; }
    public float x() { return this.x; }
    public float y() { return this.y; }
    public List<ResourceLocation> requires() { return this.requires; }
    public List<UnlockCondition> unlocks() { return this.unlocks; }
    public boolean startUnlocked() { return this.startUnlocked; }
    public EntryVisibility visibility() { return this.visibility; }

    public boolean isVisible(BookProgress progress) { return isVisible(progress, null); }
    public boolean isVisible(BookProgress progress, BookCatalog catalog) { return EntryAccess.isVisible(this, progress, catalog); }

    public BookIcon icon() { return this.icon; }
    public List<BookPage> pages() { return this.pages; }
    public List<BookPage> availablePages() { return this.availablePages; }
    public List<BookPage> openedPages() { return this.openedPages; }
    public boolean hasPreview() { return !this.availablePages.isEmpty(); }
    public List<List<UnlockCondition>> stages() { return this.stages; }
    public List<UnlockCondition> hiddenUntil() { return this.hiddenUntil; }
    public boolean hasStages() { return !this.stages.isEmpty(); }

    public List<List<BookPage>> stagePages() { return stagePages; }

    public List<BookPage> visiblePages(BookProgress progress) {
        EntryState state = progress.stateOf(this);
        if (state == EntryState.LOCKED || EntryAccess.needsHold(this, progress)) { return List.of(); }
        if (!hasStages()) { return pagesFor(state); }
        List<BookPage> result = new ArrayList<>(pages);
        result.addAll(availablePages);
        int limit = state == EntryState.OPENED ? stages.size() : Math.min(stages.size(), progress.stageOf(this) + 1);
        for (int i = 0; i < limit; i++) { result.addAll(stagePages.get(i)); }
        if (state == EntryState.OPENED) { result.addAll(openedPages); }
        return result;
    }

    public List<BookPage> pagesFor(EntryState state) {
        if (state == EntryState.AVAILABLE && this.hasPreview()) { return this.availablePages; }
        if (state == EntryState.OPENED && !this.openedPages.isEmpty()) { return this.openedPages; }
        if (!this.pages.isEmpty()) { return this.pages; }
        if (!this.openedPages.isEmpty()) { return this.openedPages; }
        return this.availablePages;
    }

    public JsonObject toJson(HolderLookup.Provider provider) {
        JsonObject json = new JsonObject();
        json.add("title", BookJson.componentToJson(this.title, provider));
        if (!this.tooltip.getString().isEmpty()) { json.add("tooltip", BookJson.componentToJson(this.tooltip, provider)); }
        json.addProperty("chapter", this.chapter.toString());
        if (stageFill != StageFill.BOTTOM_UP) json.addProperty("stage_fill", stageFill.id());
        if (appearance.size() != 24) json.addProperty("size", appearance.size());
        json.addProperty("shape", this.shape.getSerializedName());
        json.addProperty("x", this.x);
        json.addProperty("y", this.y);
        if (!this.requires.isEmpty()) {
            JsonArray array = new JsonArray();
            for (ResourceLocation required : this.requires) {
                if (requiredStage(required) == 0 && !appearance.lines().containsKey(required)) {
                    array.add(required.toString());
                } else {
                    JsonObject dependency = new JsonObject();
                    dependency.addProperty("id", required.toString());
                    if (requiredStage(required) > 0) dependency.addProperty("stage", requiredStage(required));
                    appearance.line(required).write(dependency);
                    array.add(dependency);
                }
            }
            json.add("requires", array);
        }
        if (!this.unlocks.isEmpty()) {
            JsonArray array = new JsonArray();
            for (UnlockCondition unlock : this.unlocks) { array.add(unlock.toJson()); }
            json.add("unlock", array);
        }
        if (this.startUnlocked) { json.addProperty("start_unlocked", true); }
        if (this.visibility != EntryVisibility.ALWAYS) { json.addProperty("visibility", this.visibility.getSerializedName()); }
        if (!this.hiddenUntil.isEmpty()) {
            JsonArray array = new JsonArray();
            for (UnlockCondition condition : this.hiddenUntil) { array.add(condition.toJson()); }
            json.add("hidden_until", array);
        }
        if (!stages.isEmpty()) { json.add("stages", stagesToJson(provider)); }
        json.add("icon", this.icon.toJson());
        writePages(json, "pages", this.pages, provider);
        writePages(json, "available_pages", this.availablePages, provider);
        writePages(json, "opened_pages", this.openedPages, provider);
        return json;
    }

    JsonArray stagesToJson(HolderLookup.Provider provider) {
        JsonArray result = new JsonArray();
        for (int i = 0; i < stages.size(); i++) {
            JsonObject stage = new JsonObject();
            JsonArray conditions = new JsonArray();
            for (UnlockCondition condition : stages.get(i)) { conditions.add(condition.toJson()); }
            stage.add("conditions", conditions);
            writePages(stage, "pages", stagePages.get(i), provider);
            result.add(stage);
        }
        return result;
    }

    private static void writePages(JsonObject json, String key, List<BookPage> pages, HolderLookup.Provider provider) {
        if (pages.isEmpty()) { return; }
        JsonArray array = new JsonArray();
        for (BookPage page : pages) { array.add(page.toJson(provider)); }
        json.add(key, array);
    }

    public static BookEntry fromJson(ResourceLocation id, JsonObject json, Map<ResourceLocation, BookPage> pages, HolderLookup.Provider provider) {
        if (!json.has("chapter")) { return null; }
        ResourceLocation chapter = ResourceLocation.tryParse(json.get("chapter").getAsString());
        if (chapter == null) { return null; }
        List<UnlockCondition> unlocks = new ArrayList<>();
        if (json.has("unlock") && json.get("unlock").isJsonArray()) {
            for (JsonElement element : json.getAsJsonArray("unlock")) {
                if (element.isJsonObject()) {
                    UnlockCondition condition = UnlockCondition.fromJson(element.getAsJsonObject());
                    if (condition != null) { unlocks.add(condition); }
                }
            }
        }
        UnlockShape shape = json.has("shape") ? UnlockShape.byName(json.get("shape").getAsString()) : UnlockShape.CIRCLE;
        List<ResourceLocation> requires = new ArrayList<>();
        Map<ResourceLocation, Integer> thresholds = new java.util.LinkedHashMap<>();
        var styles = new java.util.LinkedHashMap<ResourceLocation, EntryAppearance.Line>();
        if (json.has("requires") && json.get("requires").isJsonArray()) {
            for (JsonElement element : json.getAsJsonArray("requires")) {
                JsonObject dependency = element.isJsonObject() ? element.getAsJsonObject() : null;
                if (dependency != null && !dependency.has("id")) continue;
                ResourceLocation required = ResourceLocation.tryParse(dependency == null ? element.getAsString() : dependency.get("id").getAsString());
                if (required != null && dependency != null) {
                    var line = EntryAppearance.Line.read(dependency);
                    if (!line.equals(EntryAppearance.Line.DEFAULT)) styles.put(required, line);
                }
                if (required != null && dependency != null && dependency.has("stage")) {
                    thresholds.put(required, dependency.get("stage").getAsInt());
                }
                if (required != null) { requires.add(required); }
            }
        }
        return new BookEntry(
                id,
                chapter,
                BookJson.parseComponent(json.get("title"), provider),
                BookJson.parseComponent(json.get("tooltip"), provider),
                shape,
                json.has("x") ? json.get("x").getAsFloat() : 136.0F,
                json.has("y") ? json.get("y").getAsFloat() : 90.0F,
                requires,
                unlocks,
                json.has("start_unlocked") && json.get("start_unlocked").getAsBoolean(),
                json.has("visibility") ? EntryVisibility.byName(json.get("visibility").getAsString()) : EntryVisibility.ALWAYS,
                BookIcon.fromJson(json.get("icon")),
                readPages(json.get("pages"), pages, provider),
                readPages(json.get("available_pages"), pages, provider),
                readPages(json.get("opened_pages"), pages, provider),
                readStages(json.get("stages")),
                readConditions(json.get("hidden_until")),
                readStagePages(json.get("stages"), pages, provider),
                json.has("stage_fill") ? StageFill.byName(json.get("stage_fill").getAsString()) : StageFill.BOTTOM_UP, thresholds,
                new EntryAppearance(json.has("size") ? json.get("size").getAsInt() : 24, styles)
        );
    }

    private static List<List<BookPage>> readStagePages(JsonElement element, Map<ResourceLocation, BookPage> pages, HolderLookup.Provider provider) {
        List<List<BookPage>> result = new ArrayList<>();
        if (element != null && element.isJsonArray()) {
            for (JsonElement stage : element.getAsJsonArray()) {
                if (stage.isJsonObject()) { result.add(readPages(stage.getAsJsonObject().get("pages"), pages, provider)); }
            }
        }
        return result;
    }

    private static List<List<UnlockCondition>> readStages(JsonElement element) {
        List<List<UnlockCondition>> stages = new ArrayList<>();
        if (element == null || !element.isJsonArray()) { return stages; }
        for (JsonElement child : element.getAsJsonArray()) {
            if (!child.isJsonObject()) { continue; }
            stages.add(readConditions(child.getAsJsonObject().get("conditions")));
        }
        return stages;
    }

    private static List<UnlockCondition> readConditions(JsonElement element) {
        List<UnlockCondition> conditions = new ArrayList<>();
        if (element == null || !element.isJsonArray()) { return conditions; }
        for (JsonElement child : element.getAsJsonArray()) {
            if (child.isJsonObject()) {
                UnlockCondition condition = UnlockCondition.fromJson(child.getAsJsonObject());
                if (condition != null) { conditions.add(condition); }
            }
        }
        return conditions;
    }

    private static List<BookPage> readPages(JsonElement element, Map<ResourceLocation, BookPage> pages, HolderLookup.Provider provider) {
        List<BookPage> result = new ArrayList<>();
        if (element == null || !element.isJsonArray()) { return result; }
        for (JsonElement child : element.getAsJsonArray()) {
            if (child.isJsonObject()) {
                JsonObject page = child.getAsJsonObject();
                ResourceLocation pageId = page.has("id") ? ResourceLocation.tryParse(page.get("id").getAsString()) : null;
                result.add(BookPage.fromJson(page, provider, pageId));
            } else if (child.isJsonPrimitive()) {
                ResourceLocation id = ResourceLocation.tryParse(child.getAsString());
                if (id != null) {
                    BookPage page = pages.get(id);
                    if (page != null) { result.add(page); }
                }
            }
        }
        return result;
    }

    public static Builder builder(ResourceLocation id) {
        return new Builder(id);
    }

    public static final class Builder {
        private final ResourceLocation id;
        private ResourceLocation chapter;
        private Component title;
        private Component tooltip;
        private UnlockShape shape;
        private StageFill stageFill = StageFill.BOTTOM_UP;
        private float x = 136.0F;
        private float y = 90.0F;
        private final List<ResourceLocation> requires = new ArrayList<>();
        private final List<UnlockCondition> unlocks = new ArrayList<>();
        private boolean startUnlocked;
        private EntryVisibility visibility = EntryVisibility.ALWAYS;
        private BookIcon icon;
        private final List<BookPage> pages = new ArrayList<>();
        private final List<BookPage> availablePages = new ArrayList<>();
        private final List<BookPage> openedPages = new ArrayList<>();
        private final List<List<UnlockCondition>> stages = new ArrayList<>();
        private final List<List<BookPage>> stagePages = new ArrayList<>();
        private final List<UnlockCondition> hiddenUntil = new ArrayList<>();

        private Builder(ResourceLocation id) { this.id = id; }

        public Builder chapter(ResourceLocation chapter) {
            this.chapter = chapter;
            return this;
        }

        public Builder title(Component title) {
            this.title = title;
            return this;
        }

        public Builder tooltip(Component tooltip) {
            this.tooltip = tooltip;
            return this;
        }

        public Builder stageFill(StageFill fill) {
            this.stageFill = fill;
            return this;
        }

        public Builder shape(UnlockShape shape) {
            this.shape = shape;
            return this;
        }

        public Builder pos(float x, float y) {
            this.x = x;
            this.y = y;
            return this;
        }

        public Builder requires(ResourceLocation... ids) {
            Collections.addAll(this.requires, ids);
            return this;
        }

        public Builder unlock(UnlockCondition... conditions) {
            Collections.addAll(this.unlocks, conditions);
            return this;
        }

        public Builder startUnlocked() {
            this.startUnlocked = true;
            return this;
        }

        public Builder visibility(EntryVisibility visibility) {
            this.visibility = visibility;
            return this;
        }

        public Builder icon(BookIcon icon) {
            this.icon = icon;
            return this;
        }

        public Builder pages(BookPage... pages) {
            Collections.addAll(this.pages, pages);
            return this;
        }

        public Builder availablePages(BookPage... pages) {
            Collections.addAll(this.availablePages, pages);
            return this;
        }

        public Builder openedPages(BookPage... pages) {
            Collections.addAll(this.openedPages, pages);
            return this;
        }

        public Builder stage(UnlockCondition... conditions) {
            return stage(List.of(), conditions);
        }

        public Builder stage(List<BookPage> pages, UnlockCondition... conditions) {
            this.stagePages.add(List.copyOf(pages));
            this.stages.add(List.of(conditions));
            return this;
        }

        public Builder hiddenUntil(UnlockCondition... conditions) {
            Collections.addAll(this.hiddenUntil, conditions);
            return this;
        }

        public BookEntry build() {
            if (this.chapter == null) { throw new IllegalStateException("Entry " + this.id + " has no chapter"); }
            UnlockShape resolved = this.shape != null ? this.shape : UnlockShape.CIRCLE;
            return new BookEntry(
                    this.id,
                    this.chapter,
                    this.title,
                    this.tooltip,
                    resolved,
                    this.x,
                    this.y,
                    this.requires,
                    this.unlocks,
                    this.startUnlocked,
                    this.visibility,
                    this.icon,
                    this.pages,
                    this.availablePages,
                    this.openedPages,
                    this.stages,
                    this.hiddenUntil,
                    this.stagePages,
                    this.stageFill
            );
        }
    }
}
