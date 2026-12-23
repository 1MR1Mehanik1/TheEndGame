package the_end_game.init.item.etericon.book.condition;

import net.minecraft.resources.ResourceLocation;
import the_end_game.init.item.etericon.book.BookCatalog;
import the_end_game.init.item.etericon.book.BookChapter;
import the_end_game.init.item.etericon.book.BookEntry;
import the_end_game.init.item.etericon.book.BookProgress;
import the_end_game.init.item.etericon.book.EntryState;
import the_end_game.init.item.etericon.book.EntryVisibility;
import the_end_game.init.item.etericon.book.UnlockCondition;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class EntryAccess {
    public static boolean isVisible(BookEntry entry, BookProgress progress, BookCatalog catalog) {
        if (entry.visibility() != EntryVisibility.UNTIL_PARENTS_VISIBLE) return visibleDirectly(entry, progress);
        var pending = new ArrayDeque<BookEntry>();
        var seen = new HashSet<ResourceLocation>();
        pending.add(entry);
        while (!pending.isEmpty()) {
            BookEntry current = pending.remove();
            if (!seen.add(current.id())) continue;
            if (current.visibility() == EntryVisibility.UNTIL_PARENTS_VISIBLE) {
                for (var id : current.requires()) {
                    BookEntry parent = catalog == null ? null : catalog.entry(id);
                    if (parent == null) return false;
                    pending.add(parent);
                }
            } else if (!visibleDirectly(current, progress)) return false;
        }
        return true;
    }

    private static boolean visibleDirectly(BookEntry entry, BookProgress progress) {
        return switch (entry.visibility()) {
            case ALWAYS -> true;
            case UNTIL_OPENED -> progress.stateOf(entry) == EntryState.OPENED;
            case UNTIL_PARENTS_VISIBLE -> throw new IllegalStateException();
            case UNTIL_REQUIREMENTS, HIDDEN_WITH_LINE -> requirementsMet(entry, progress);
            case HIDDEN_UNTIL -> progress.started(entry) || ready(entry.hiddenUntil(), progress);
        };
    }

    public static boolean dependencyMet(BookEntry entry, ResourceLocation parent, BookProgress progress) {
        if (progress.isForgotten(parent)) return false;
        int required = entry.requiredStage(parent);
        return progress.stateOf(parent) == EntryState.OPENED || required > 0 && progress.stageOf(parent) >= required;
    }

    public static boolean requirementsMet(BookEntry entry, BookProgress progress) {
        for (ResourceLocation required : entry.requires()) {
            if (!dependencyMet(entry, required, progress)) { return false; }
        }
        return true;
    }

    public static boolean isAvailable(BookEntry entry, BookProgress progress) {
        if (progress.isForgotten(entry.id())) { return false; }
        if (progress.started(entry)) { return true; }
        return (entry.startUnlocked() || requirementsMet(entry, progress)) && ready(entry.unlocks(), progress);
    }

    public static boolean needsTheory(BookCatalog catalog, BookProgress progress, ResourceLocation id) {
        if (id == null || progress.completedTheories().contains(id)) { return false; }
        UnlockCondition.Theory theory = new UnlockCondition.Theory(id);
        for (BookEntry entry : catalog.entries().values()) {
            if (activeRequirements(catalog, progress, entry).contains(theory)) return true;
        }
        return false;
    }

    static List<UnlockCondition> activeRequirements(BookCatalog catalog, BookProgress progress, BookEntry entry) {
        if (progress.stateOf(entry) == EntryState.OPENED || progress.isForgotten(entry.id())) return List.of();
        if (catalog.chapter(entry.chapter()) == null || !entry.isVisible(progress, catalog)) return List.of();
        if (progress.started(entry)) return currentStage(entry, progress);
        return requirementsMet(entry, progress) ? entry.unlocks() : List.of();
    }

    public static boolean theoryReached(BookCatalog catalog, BookProgress progress, ResourceLocation id) {
        if (id == null) { return false; }
        UnlockCondition.Theory theory = new UnlockCondition.Theory(id);
        for (BookEntry entry : catalog.entries().values()) {
            if (progress.isForgotten(entry.id())) { continue; }
            if (!progress.started(entry) && !requirementsMet(entry, progress)) { continue; }
            BookChapter chapter = catalog.chapter(entry.chapter());
            if (chapter == null) { continue; }
            if (entry.visibility() == EntryVisibility.HIDDEN_UNTIL && entry.hiddenUntil().contains(theory)) { return true; }
            if (!entry.isVisible(progress, catalog)) { continue; }
            if (entry.unlocks().contains(theory)) { return true; }
            if (!progress.started(entry)) { continue; }
            int reached = progress.stateOf(entry) == EntryState.OPENED
                    ? entry.stages().size() : Math.min(entry.stages().size(), stageIndex(entry, progress) + 1);
            for (int i = 0; i < reached; i++) {
                if (entry.stages().get(i).contains(theory)) { return true; }
            }
        }
        return false;
    }

    public static boolean needsHold(BookEntry entry, BookProgress progress) {
        return !progress.started(entry) && !entry.unlocks().isEmpty();
    }

    public static boolean ready(List<UnlockCondition> conditions, BookProgress progress) {
        long points = 0;
        Map<ResourceLocation, Long> counts = null;
        for (UnlockCondition condition : conditions) {
            if (condition instanceof UnlockCondition.Research research) {
                points += research.points();
                if (points > progress.researchPoints()) { return false; }
            } else if (condition instanceof UnlockCondition.Item item) {
                if (counts == null) { counts = new HashMap<>(); }
                if (counts.merge(item.item(), (long) item.count(), Long::sum) > progress.itemCount(item.item())) { return false; }
            } else if (!condition.isSatisfied(progress)) { return false; }
        }
        return true;
    }

    public static int researchCost(List<UnlockCondition> conditions) {
        long cost = 0;
        for (UnlockCondition condition : conditions) {
            if (condition instanceof UnlockCondition.Research research) { cost += research.points(); }
        }
        return (int) Math.min(Integer.MAX_VALUE, cost);
    }

    public static int stageIndex(BookEntry entry, BookProgress progress) {
        return Math.max(0, Math.min(entry.stages().size(), progress.stageOf(entry.id())));
    }

    public static List<UnlockCondition> currentStage(BookEntry entry, BookProgress progress) {
        int index = stageIndex(entry, progress);
        if (index >= entry.stages().size()) { return List.of(); }
        return entry.stages().get(index);
    }

    public static boolean canPayStage(BookEntry entry, BookProgress progress) {
        return progress.stateOf(entry) == EntryState.AVAILABLE && stageIndex(entry, progress) < entry.stages().size()
                && ready(currentStage(entry, progress), progress);
    }

    public static int chapterTotal(BookChapter chapter, BookCatalog catalog) {
        return catalog.entriesFor(chapter.id()).size();
    }

    public static int chapterOpened(BookChapter chapter, BookCatalog catalog, BookProgress progress) {
        int opened = 0;
        for (BookEntry entry : catalog.entriesFor(chapter.id())) {
            if (progress.stateOf(entry) == EntryState.OPENED) { opened++; }
        }
        return opened;
    }

    public static int chapterPercent(BookChapter chapter, BookCatalog catalog, BookProgress progress) {
        int total = chapterTotal(chapter, catalog);
        if (total <= 0) { return 0; }
        return Math.round(chapterOpened(chapter, catalog, progress) * 100.0F / total);
    }

    public static float chapterFraction(BookChapter chapter, BookCatalog catalog, BookProgress progress) {
        int total = chapterTotal(chapter, catalog);
        if (total <= 0) { return 0.0F; }
        return chapterOpened(chapter, catalog, progress) / (float) total;
    }
}
