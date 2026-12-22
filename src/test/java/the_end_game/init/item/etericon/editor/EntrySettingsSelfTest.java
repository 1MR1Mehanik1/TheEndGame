package the_end_game.init.item.etericon.editor;

import the_end_game.init.item.etericon.book.BookCatalog;
import the_end_game.init.item.etericon.book.BookEntry;
import the_end_game.init.item.etericon.book.BookProgress;
import the_end_game.init.item.etericon.book.EntryState;
import the_end_game.init.item.etericon.book.UnlockCondition;
import the_end_game.init.item.etericon.book.UnlockShape;

public final class EntrySettingsSelfTest {
    private EntrySettingsSelfTest() {}

    public static void run(BookEntry source, BookCatalog catalog) {
        BookEntry changed = EntrySettings.apply(source, catalog, "shape 0 1 square");
        check(changed.shape() == UnlockShape.SQUARE && changed.unlocks().equals(source.unlocks()), "independent shape");
        check(changed.stagePages().equals(source.stagePages()), "preserved pages");
        changed = EntrySettings.apply(changed, catalog, "research 0 12 points");
        check(changed.unlocks().size() == source.unlocks().size() && changed.unlocks().contains(new UnlockCondition.Research(12)), "replace opening price");
        check(EntrySettings.apply(changed, catalog, "remove_stage 0 2 version") == null, "protect opening");
        BookEntry remaining = EntrySettings.apply(changed, catalog, "remove_stage 1 2 version");
        check(remaining.stages().getFirst().equals(source.stages().getLast()), "shift conditions");
        check(remaining.stagePages().getFirst().equals(source.stagePages().getLast()), "shift pages");
        check(EntrySettings.apply(remaining, catalog, "remove_stage 1 2 version") == null, "reject stale deletion");
        BookProgress progress = new BookProgress();
        progress.setState(source.id(), EntryState.AVAILABLE);
        progress.setStage(source.id(), 1);
        progress.onStageRemoved(remaining, 1);
        check(progress.stageOf(remaining) == 0 && progress.started(remaining), "preserve active stage");
        BookEntry empty = EntrySettings.apply(remaining, catalog, "remove_stage 1 1 version");
        progress.onStageRemoved(empty, 1);
        check(!empty.hasStages() && progress.stateOf(empty) == EntryState.OPENED, "remove only stage");
        changed = EntrySettings.apply(changed, catalog, "append 2 0 new");
        check(changed.stages().size() == 3 && changed.stagePages().size() == 3, "append stage");
        changed = EntrySettings.apply(changed, catalog, "research 3 7 points");
        check(changed.stages().get(2).getFirst().equals(new UnlockCondition.Research(7)), "new condition");
        check(EntrySettings.apply(changed, catalog, "remove 3 2 remove") == null, "reject invalid index");
        changed = EntrySettings.apply(changed, catalog, "remove 3 0 remove");
        changed = EntrySettings.apply(changed, catalog, "remove_stage 3 3 version");
        check(changed.stages().equals(source.stages()) && changed.stagePages().equals(source.stagePages()), "remove empty stage");
    }

    private static void check(boolean value, String message) {
        if (!value) { throw new AssertionError(message); }
    }
}
