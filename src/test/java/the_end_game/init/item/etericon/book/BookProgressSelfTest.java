package the_end_game.init.item.etericon.book;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import the_end_game.init.item.etericon.book.condition.EntryAccess;
import the_end_game.init.item.etericon.book.data.BookJson;
import the_end_game.init.item.etericon.book.data.EtericonValidator;

import java.util.List;
import java.util.Map;

public final class BookProgressSelfTest {
    private static final ResourceLocation ENTRY = ResourceLocation.fromNamespaceAndPath("test", "entry");
    private static final ResourceLocation THEORY = ResourceLocation.fromNamespaceAndPath("test", "theory");
    private static final ResourceLocation ITEM = ResourceLocation.fromNamespaceAndPath("test", "item");
    private static final ResourceLocation TARGET = ResourceLocation.fromNamespaceAndPath("test", "target");
    private static final ResourceLocation ENTITY = ResourceLocation.fromNamespaceAndPath("test", "entity");
    private static final ResourceLocation CHAPTER = ResourceLocation.fromNamespaceAndPath("test", "chapter");
    private static final ResourceLocation OTHER = ResourceLocation.fromNamespaceAndPath("test", "other");
    private static final ResourceLocation HIDDEN = ResourceLocation.fromNamespaceAndPath("test", "hidden");
    private static final ResourceLocation REQUIRES = ResourceLocation.fromNamespaceAndPath("test", "requires");
    private static final ResourceLocation STAGED = ResourceLocation.fromNamespaceAndPath("test", "staged");
    private static final ResourceLocation PAID = ResourceLocation.fromNamespaceAndPath("test", "paid");
    private static final ResourceLocation FIRST = ResourceLocation.fromNamespaceAndPath("test", "first");
    private static final ResourceLocation SECOND = ResourceLocation.fromNamespaceAndPath("test", "second");

    public static void main(String[] args) {
        BookProgress progress = new BookProgress(BookProgress.CURRENT_VERSION, Map.of(ENTRY, EntryState.LOCKED), 7, List.of(THEORY), List.of(ITEM), List.of(TARGET), Map.of(ENTITY, 3), List.of(ENTRY));
        BookProgress jsonRestored = BookProgress.fromJson(progress.toJson());
        check(jsonRestored.version() == BookProgress.CURRENT_VERSION, "json version");
        check(jsonRestored.researchPoints() == 7, "json points");
        check(jsonRestored.isForgotten(ENTRY), "json forgotten");
        check(jsonRestored.completedTheories().contains(THEORY), "json theories");
        check(jsonRestored.craftedItems().contains(ITEM), "json crafted");
        check(jsonRestored.studiedTargets().contains(TARGET), "json studied");
        check(jsonRestored.kills().get(ENTITY) == 3, "json kills");

        JsonElement encoded = BookProgress.CODEC.encodeStart(JsonOps.INSTANCE, progress).getOrThrow();
        BookProgress codecRestored = BookProgress.CODEC.parse(JsonOps.INSTANCE, encoded).getOrThrow();
        check(codecRestored.version() == BookProgress.CURRENT_VERSION, "codec version");
        check(codecRestored.isForgotten(ENTRY), "codec forgotten");
        check(codecRestored.researchPoints() == 7, "codec points");

        BookProgress state = new BookProgress();
        state.forget(ENTRY);
        check(state.stateOf(ENTRY) == EntryState.LOCKED, "forget state");
        check(state.isForgotten(ENTRY), "forget flag");
        state.restore(ENTRY);
        check(state.stateOf(ENTRY) == EntryState.OPENED, "restore state");
        check(!state.isForgotten(ENTRY), "restore flag");

        BookIcon icon = new BookIcon.AtlasIcon(ResourceLocation.fromNamespaceAndPath("test", "textures/test.png"), 16, 16, 0, 0, 16, 16, 16, 16);
        BookChapter chapter = new BookChapter(CHAPTER, Component.literal("Chapter"), Component.empty(), icon, 0, 0, 0, 0, 0, 0, 0, 0, 0, null, null, null, null, true, List.of());
        BookEntry entry = new BookEntry(ENTRY, CHAPTER, Component.literal("Entry"), Component.empty(), UnlockShape.CIRCLE, 10.0F, 10.0F, List.of(OTHER), List.of(), true, EntryVisibility.ALWAYS, icon, List.of(), List.of(), List.of());
        BookEntry other = new BookEntry(OTHER, CHAPTER, Component.literal("Other"), Component.empty(), UnlockShape.CIRCLE, 20.0F, 20.0F, List.of(ENTRY), List.of(), true, EntryVisibility.ALWAYS, icon, List.of(), List.of(), List.of());
        BookCatalog catalog = new BookCatalog(Map.of(CHAPTER, chapter), Map.of(ENTRY, entry, OTHER, other), Map.of());

        List<EtericonValidator.Issue> issues = EtericonValidator.validate(catalog);
        check(EtericonValidator.errorCount(issues) > 0, "requires cycle validation");

        BookProgress forgotten = new BookProgress();
        forgotten.recalculate(catalog);
        check(forgotten.stateOf(entry) == EntryState.AVAILABLE, "start unlocked");
        forgotten.forget(ENTRY);
        forgotten.recalculate(catalog);
        check(forgotten.stateOf(entry) == EntryState.AVAILABLE && !forgotten.isForgotten(ENTRY), "forgotten entry can be studied again");

        BookEntry hiddenEntry = new BookEntry(HIDDEN, CHAPTER, Component.literal("Hidden"), Component.empty(), UnlockShape.CIRCLE, 30.0F, 30.0F, List.of(), List.of(), true, EntryVisibility.UNTIL_OPENED, icon, List.of(), List.of(), List.of());
        BookEntry requiresEntry = new BookEntry(REQUIRES, CHAPTER, Component.literal("Requires"), Component.empty(), UnlockShape.CIRCLE, 40.0F, 40.0F, List.of(OTHER), List.of(), true, EntryVisibility.UNTIL_REQUIREMENTS, icon, List.of(), List.of(), List.of());
        BookProgress emptyProgress = new BookProgress();
        check(!hiddenEntry.isVisible(emptyProgress), "hidden before opened");
        BookProgress openedProgress = new BookProgress(Map.of(HIDDEN, EntryState.OPENED), 0, List.of(), List.of(), List.of(), Map.of());
        check(hiddenEntry.isVisible(openedProgress), "hidden after opened");
        BookProgress requiresProgress = new BookProgress(Map.of(OTHER, EntryState.OPENED), 0, List.of(), List.of(), List.of(), Map.of());
        check(requiresEntry.isVisible(requiresProgress), "requires visibility");

        BookChapter conditionalChapter = new BookChapter(CHAPTER, Component.literal("Conditional"), Component.empty(), icon, 0, 0, 0, 0, 0, 0, 0, 0, 0, null, null, null, null, false, List.of(new UnlockCondition.Craft(ITEM)));
        BookProgress craftedProgress = new BookProgress(Map.of(), 0, List.of(), List.of(ITEM), List.of(), Map.of());
        check(conditionalChapter.isUnlocked(catalog, craftedProgress), "chapter condition");

        BookChapter entryChapter = new BookChapter(CHAPTER, Component.literal("Entry"), Component.empty(), icon, 0, 0, 0, 0, 0, 0, 0, 0, 0, null, null, null, null, false, List.of());
        BookCatalog entryCatalog = new BookCatalog(Map.of(CHAPTER, entryChapter), Map.of(ENTRY, entry), Map.of());
        check(entryChapter.isUnlocked(entryCatalog, emptyProgress), "chapter entry visibility");

        JsonObject killJson = JsonParser.parseString("{\"type\":\"kill\",\"entity\":\"minecraft:zombie\",\"count\":2}").getAsJsonObject();
        UnlockCondition kill = UnlockCondition.fromJson(killJson);
        check(kill instanceof UnlockCondition.Kill, "kill parser");
        check(BookJson.parseColor(JsonParser.parseString("\"#80AABBCC\""), 0) == 0x80AABBCC, "color parser");

        BookEntry staged = new BookEntry(STAGED, CHAPTER, Component.literal("Staged"), Component.empty(), UnlockShape.CIRCLE, 50.0F, 50.0F,
                List.of(), List.of(), true, EntryVisibility.ALWAYS, icon, List.of(), List.of(), List.of(),
                List.of(List.of(new UnlockCondition.Craft(ITEM)), List.of(new UnlockCondition.Kill(ENTITY, 2))), List.of());
        BookCatalog stagedCatalog = new BookCatalog(Map.of(CHAPTER, chapter), Map.of(STAGED, staged), Map.of());
        BookProgress stagedProgress = new BookProgress();
        stagedProgress.markCrafted(ITEM);
        stagedProgress.recalculate(stagedCatalog);
        check(stagedProgress.stateOf(staged) == EntryState.AVAILABLE, "stage available");
        check(stagedProgress.stageOf(staged) == 0, "wait for confirmation");
        stagedProgress.begin(staged);
        check(stagedProgress.finishStage(staged, 0), "first stage confirmed");
        check(!stagedProgress.finishStage(staged, 1), "missing kills");
        check(stagedProgress.stageOf(staged) == 1, "stage first completed");
        stagedProgress.addKill(ENTITY, 2);
        stagedProgress.recalculate(stagedCatalog);
        check(!stagedProgress.finishStage(staged, 0), "stale confirmation");
        check(stagedProgress.finishStage(staged, 1), "second stage confirmed");
        check(stagedProgress.stateOf(staged) == EntryState.OPENED, "stage all completed");
        check(stagedProgress.stageOf(staged) == 2, "stage index finished");

        BookEntry paid = new BookEntry(PAID, CHAPTER, Component.literal("Paid"), Component.empty(), UnlockShape.CIRCLE, 60.0F, 60.0F,
                List.of(), List.of(), true, EntryVisibility.ALWAYS, icon, List.of(), List.of(), List.of(),
                List.of(List.of(new UnlockCondition.Research(5))), List.of());
        BookCatalog paidCatalog = new BookCatalog(Map.of(CHAPTER, chapter), Map.of(PAID, paid), Map.of());
        BookProgress paidProgress = new BookProgress();
        paidProgress.addResearchPoints(5);
        paidProgress.recalculate(paidCatalog);
        check(paidProgress.stateOf(paid) == EntryState.AVAILABLE, "research stage waits");
        check(EntryAccess.canPayStage(paid, paidProgress), "research stage payable");
        check(paidProgress.spendResearchPoints(5), "research points spent");
        paidProgress.advanceStage(paid.id());
        paidProgress.recalculate(paidCatalog);
        check(paidProgress.stateOf(paid) == EntryState.OPENED, "research stage completed");

        BookEntry hiddenUntilEntry = new BookEntry(HIDDEN, CHAPTER, Component.literal("Hidden until"), Component.empty(), UnlockShape.CIRCLE, 70.0F, 70.0F,
                List.of(), List.of(), true, EntryVisibility.HIDDEN_UNTIL, icon, List.of(), List.of(), List.of(), List.of(),
                List.of(new UnlockCondition.Craft(ITEM)));
        check(!hiddenUntilEntry.isVisible(new BookProgress()), "hidden before trigger");
        check(hiddenUntilEntry.isVisible(new BookProgress(Map.of(), 0, List.of(), List.of(ITEM), List.of(), Map.of())), "hidden after trigger");

        BookEntry first = new BookEntry(FIRST, CHAPTER, Component.literal("First"), Component.empty(), UnlockShape.CIRCLE, 80.0F, 80.0F,
                List.of(), List.of(), true, EntryVisibility.ALWAYS, icon, List.of(), List.of(), List.of());
        BookEntry second = new BookEntry(SECOND, CHAPTER, Component.literal("Second"), Component.empty(), UnlockShape.CIRCLE, 90.0F, 90.0F,
                List.of(), List.of(), true, EntryVisibility.ALWAYS, icon, List.of(), List.of(), List.of());
        BookCatalog percentCatalog = new BookCatalog(Map.of(CHAPTER, chapter), Map.of(FIRST, first, SECOND, second), Map.of());
        BookProgress percentProgress = new BookProgress(Map.of(FIRST, EntryState.OPENED), 0, List.of(), List.of(), List.of(), Map.of());
        check(EntryAccess.chapterPercent(chapter, percentCatalog, percentProgress) == 50, "chapter percent");

        JsonObject stagedJson = JsonParser.parseString("{\"chapter\":\"test:chapter\",\"title\":\"Staged\",\"start_unlocked\":true,\"icon\":{\"atlas\":\"test:textures/test.png\",\"w\":16,\"h\":16,\"width\":16,\"height\":16},\"stages\":[{\"conditions\":[{\"type\":\"craft\",\"item\":\"test:item\"}]},{\"conditions\":[{\"type\":\"kill\",\"entity\":\"test:entity\",\"count\":2}]}]}").getAsJsonObject();
        BookEntry stagedRestored = BookEntry.fromJson(STAGED, stagedJson, Map.of(), RegistryAccess.EMPTY);
        check(stagedRestored != null && stagedRestored.stages().size() == 2, "stage json round-trip");
        check(stagedRestored != null && stagedRestored.stages().get(1).get(0) instanceof UnlockCondition.Kill, "stage condition parser");
        JsonObject hiddenJson = JsonParser.parseString("{\"chapter\":\"test:chapter\",\"title\":\"Hidden\",\"visibility\":\"hidden_until\",\"icon\":{\"atlas\":\"test:textures/test.png\",\"w\":16,\"h\":16,\"width\":16,\"height\":16},\"hidden_until\":[{\"type\":\"craft\",\"item\":\"test:item\"}]}").getAsJsonObject();
        BookEntry hiddenRestored = BookEntry.fromJson(HIDDEN, hiddenJson, Map.of(), RegistryAccess.EMPTY);
        check(hiddenRestored != null && hiddenRestored.visibility() == EntryVisibility.HIDDEN_UNTIL, "hidden visibility round-trip");
        check(hiddenRestored != null && hiddenRestored.hiddenUntil().size() == 1, "hidden conditions round-trip");

        JsonObject firstStage = stagedJson.getAsJsonArray("stages").get(0).getAsJsonObject();
        firstStage.add("pages", JsonParser.parseString("[{},{}]"));
        stagedJson.getAsJsonArray("stages").get(1).getAsJsonObject().add("pages", JsonParser.parseString("[{}]"));
        stagedJson.add("unlock", JsonParser.parseString("""
                [{"type":"research","points":4},{"type":"item","item":"test:item","count":2},
                 {"type":"advancement","advancement":"test:target"}]
                """));
        BookEntry multi = BookEntry.fromJson(STAGED, stagedJson, Map.of(), RegistryAccess.EMPTY);
        check(multi.shape() == UnlockShape.CIRCLE, "default shape independent of goals");
        BookCatalog multiCatalog = new BookCatalog(Map.of(CHAPTER, chapter), Map.of(STAGED, multi), Map.of());
        BookProgress steps = new BookProgress();
        steps.setResearchPoints(4);
        steps.updateRequirements(java.util.Set.of(), Map.of(ITEM, 2));
        steps.recalculate(multiCatalog);
        check(steps.stateOf(multi) == EntryState.LOCKED, "all opening conditions required");
        ResourceLocation goal = ResourceLocation.parse("test:target");
        steps.updateRequirements(java.util.Set.of(goal), Map.of(ITEM, 2));
        steps.recalculate(multiCatalog);
        check(EntryAccess.needsHold(multi, steps) && multi.visiblePages(steps).isEmpty(), "closed until hold");
        check(!EntryAccess.ready(List.of(new UnlockCondition.Item(ITEM, 2), new UnlockCondition.Item(ITEM, 1)), steps), "sum item counts");
        check(!EntryAccess.ready(List.of(new UnlockCondition.Research(3), new UnlockCondition.Research(2)), steps), "sum costs");
        steps.begin(multi);
        steps.spendResearchPoints(4);
        steps.updateRequirements(java.util.Set.of(goal), Map.of());
        steps = BookProgress.CODEC.parse(JsonOps.INSTANCE, BookProgress.CODEC.encodeStart(JsonOps.INSTANCE, steps).getOrThrow()).getOrThrow();
        steps.recalculate(multiCatalog);
        check(steps.started(multi) && multi.visiblePages(steps).size() == 2, "paid opening persists");
        steps.markCrafted(ITEM);
        check(steps.finishStage(multi, 0) && multi.visiblePages(steps).size() == 3, "cumulative pages");
        check(steps.stateOf(multi) == EntryState.AVAILABLE, "not finished early");
        steps.addKill(ENTITY, 2);
        check(steps.finishStage(multi, 1) && steps.stateOf(multi) == EntryState.OPENED, "final stage opens");
        stagedJson.add("stages", multi.stagesToJson(RegistryAccess.EMPTY));
        steps.forget(OTHER);
        steps.resetEntries(multiCatalog);
        check(steps.stages().isEmpty() && steps.forgotten().isEmpty(), "reset clears stages and forced locks");
        check(steps.stateOf(multi) == EntryState.LOCKED, "reset restores unmet requirements");
        stagedProgress.resetEntries(stagedCatalog);
        check(stagedProgress.stateOf(staged) == EntryState.AVAILABLE && !stagedProgress.started(staged), "reset restores starting entry");
        check(steps.craftedItems().isEmpty() && steps.kills().isEmpty(), "reset clears recorded tasks");
        BookEntry parent = new BookEntry(OTHER, CHAPTER, Component.literal("Parent"), Component.empty(),
                UnlockShape.CIRCLE, 0, 0, List.of(), List.of(new UnlockCondition.Theory(THEORY)), false,
                EntryVisibility.HIDDEN_UNTIL, icon, List.of(), List.of(), List.of(), List.of(), List.of(new UnlockCondition.Study(TARGET)));
        com.google.gson.JsonArray parents = new com.google.gson.JsonArray();
        parents.add(OTHER.toString());
        stagedJson.add("requires", parents);
        BookEntry child = BookEntry.fromJson(STAGED, stagedJson, Map.of(), RegistryAccess.EMPTY);
        BookCatalog grants = new BookCatalog(Map.of(CHAPTER, chapter), Map.of(OTHER, parent, STAGED, child), Map.of());
        steps.updateRequirements(java.util.Set.of(), Map.of(ITEM, 1));
        steps.grantEntries(grants, List.of(STAGED));
        steps.grantEntries(grants, List.of(STAGED));
        check(steps.stateOf(parent) == EntryState.OPENED && steps.stageOf(child) == 2, "grant chain and stages");
        check(steps.completedTheories().contains(THEORY) && steps.studiedTargets().contains(TARGET), "grant prerequisite tasks");
        check(steps.craftedItems().contains(ITEM) && steps.kills().get(ENTITY) == 2, "repeatable grant");
        check(steps.itemCount(ITEM) == 1 && steps.researchPoints() == 0, "grant preserves resources");
        check(BookProgress.fromJson(steps.toJson()).hasAdvancement(goal), "sync granted goal");
        steps = BookProgress.CODEC.parse(JsonOps.INSTANCE, BookProgress.CODEC.encodeStart(JsonOps.INSTANCE, steps).getOrThrow()).getOrThrow();
        steps.updateRequirements(java.util.Set.of(ENTRY), Map.of());
        check(steps.hasAdvancement(goal), "grant survives refresh");
        steps.forget(OTHER);
        steps.recalculate(grants);
        check(!steps.started(child) && steps.stageOf(child) == 0, "forget parent resets child stages");
        check(steps.completedTheories().isEmpty() && steps.studiedTargets().isEmpty(), "forget parent conditions");
        check(steps.craftedItems().isEmpty() && steps.kills().isEmpty() && !steps.hasAdvancement(goal), "forget dependent conditions");
        steps.grantEntries(grants, List.of(STAGED));
        steps.resetEntries(grants);
        check(!steps.hasAdvancement(goal) && steps.hasAdvancement(ENTRY), "reset only local goals");
        check(steps.completedTheories().isEmpty() && steps.studiedTargets().isEmpty(), "reset all theories and studies");
        steps.grantEntries(catalog, List.of(ENTRY));
        check(steps.stateOf(OTHER) == EntryState.OPENED, "cyclic requirements terminate");
        steps.forget(ENTRY);
        steps.recalculate(catalog);
        check(!steps.started(entry) && !steps.started(other), "cyclic reset terminates");
        BookEntry root = BookEntry.builder(ENTRY).chapter(CHAPTER).icon(icon).build();
        BookEntry middle = new BookEntry(OTHER, CHAPTER, Component.literal("Middle"), Component.empty(),
                UnlockShape.CIRCLE, 0, 0, List.of(ENTRY), List.of(), false, EntryVisibility.ALWAYS, icon, List.of(), List.of(), List.of());
        BookCatalog chain = new BookCatalog(Map.of(CHAPTER, chapter), Map.of(ENTRY, root, OTHER, middle, STAGED, child, PAID, paid), Map.of());
        BookProgress branch = new BookProgress();
        branch.grantEntries(chain, List.of(STAGED, PAID));
        branch.forget(ENTRY);
        branch = BookProgress.fromJson(branch.toJson());
        branch.recalculate(chain);
        check(branch.stateOf(root) == EntryState.AVAILABLE, "legacy reset unlocks first entry");
        check(branch.stateOf(middle) == EntryState.LOCKED && !branch.started(child), "transitive reset");
        check(branch.stateOf(paid) == EntryState.OPENED, "independent branch preserved");
        branch.begin(root);
        branch.recalculate(chain);
        check(branch.stateOf(root) == EntryState.OPENED && branch.stateOf(middle) == EntryState.AVAILABLE, "relearn first entry");
        BookEntry gated = BookEntry.builder(STAGED).chapter(CHAPTER).icon(icon).requires(ENTRY)
                .unlock(new UnlockCondition.Theory(THEORY))
                .stage(new UnlockCondition.Theory(TARGET))
                .stage(new UnlockCondition.Theory(ITEM)).build();
        BookCatalog gatedCatalog = new BookCatalog(Map.of(CHAPTER, chapter), Map.of(ENTRY, root, STAGED, gated), Map.of());
        BookProgress learner = new BookProgress();
        learner.recalculate(gatedCatalog);
        check(!EntryAccess.theoryReached(gatedCatalog, learner, THEORY), "theory blocked before parent");
        check(!EntryAccess.needsTheory(gatedCatalog, learner, THEORY), "creation requires access to a parent");
        learner.begin(root);
        learner.recalculate(gatedCatalog);
        check(EntryAccess.theoryReached(gatedCatalog, learner, THEORY), "opening theory reachable before payment");
        check(!EntryAccess.theoryReached(gatedCatalog, learner, TARGET), "first stage not started");
        check(EntryAccess.needsTheory(gatedCatalog, learner, THEORY), "opening condition permits creation");
        check(!EntryAccess.needsTheory(gatedCatalog, learner, TARGET), "no future stage creation");
        learner.completeTheory(THEORY);
        check(!EntryAccess.needsTheory(gatedCatalog, learner, THEORY), "known theory cannot be created");
        learner.recalculate(gatedCatalog);
        learner.begin(gated);
        check(EntryAccess.theoryReached(gatedCatalog, learner, TARGET), "current theory available");
        check(!EntryAccess.theoryReached(gatedCatalog, learner, ITEM), "future theory locked");
        check(EntryAccess.needsTheory(gatedCatalog, learner, TARGET), "active stage permits creation");
        learner.completeTheory(TARGET);
        check(learner.finishStage(gated, 0) && EntryAccess.theoryReached(gatedCatalog, learner, ITEM), "next stage available");
        check(!EntryAccess.theoryReached(gatedCatalog, learner, OTHER), "unassigned theory blocked");
        BookEntry alternative = BookEntry.builder(OTHER).chapter(CHAPTER).icon(icon).unlock(new UnlockCondition.Theory(ITEM)).build();
        BookCatalog shared = new BookCatalog(Map.of(CHAPTER, chapter), Map.of(ENTRY, root, STAGED, gated, OTHER, alternative), Map.of());
        learner.open(gated);
        check(!EntryAccess.needsTheory(gatedCatalog, learner, ITEM), "completed research cannot grant another sheet");
        check(EntryAccess.needsTheory(shared, learner, ITEM), "another unfinished research permits the same theory");
        learner.completeTheory(ITEM);
        check(!EntryAccess.needsTheory(shared, learner, ITEM), "known theory blocked across entries");
        learner.forget(ENTRY);
        learner.recalculate(gatedCatalog);
        check(!EntryAccess.theoryReached(gatedCatalog, learner, ITEM), "reset blocks saved puzzle");
        steps.restore(STAGED);
        BookEntry roundTrip = BookEntry.fromJson(STAGED, stagedJson, Map.of(), RegistryAccess.EMPTY);
        for (UnlockCondition condition : multi.unlocks()) {
            check(condition.equals(UnlockCondition.fromJson(condition.toJson())), "unlock round trip");
        }
        check(roundTrip.visiblePages(steps).size() == 3 && roundTrip.unlocks().equals(multi.unlocks()), "stage pages and unlocks round trip");

        the_end_game.init.item.etericon.editor.EntrySettingsSelfTest.run(multi, multiCatalog);
        BookProgress stageJsonProgress = new BookProgress();
        stageJsonProgress.setStage(STAGED, 1);
        BookProgress stageJsonRestored = BookProgress.fromJson(stageJsonProgress.toJson());
        check(stageJsonRestored.stageOf(STAGED) == 1, "stage progress json");

        System.out.println("Etericon progress self-test passed");
    }

    private static void check(boolean condition, String name) {
        if (!condition) { throw new AssertionError(name); }
    }
}
