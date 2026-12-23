package the_end_game.init.item.etericon.editor;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import the_end_game.init.item.etericon.book.BookEntry;
import the_end_game.init.item.etericon.book.BookIcon;
import the_end_game.init.item.etericon.book.UnlockCondition;
import the_end_game.init.item.etericon.network.editor.EditConditionPayload;

import java.util.List;
import java.util.Map;
import the_end_game.init.item.etericon.book.BookCatalog;
import the_end_game.init.item.etericon.book.BookProgress;
import the_end_game.init.item.etericon.book.EntryState;
import the_end_game.init.item.etericon.book.EntryVisibility;
import the_end_game.init.item.etericon.network.editor.MoveEntriesPayload;

public final class ConditionEditTest {
    public static void run(RegistryFriendlyByteBuf buffer) {
        the_end_game.init.item.etericon.client.editor.pages.PageEditorTest.run(buffer);
        ChapterEditorTest.run(buffer.registryAccess());
        MapEditsTest.run(buffer);
        var id = ResourceLocation.parse("test:edit");
        var old = new UnlockCondition.Kill(ResourceLocation.parse("minecraft:zombie"), 4);
        var replacement = new UnlockCondition.Kill(ResourceLocation.parse("test:burning"), 2);
        var entry = BookEntry.builder(id).chapter(id).unlock(old).stage(old).stage(old).build();
        for (var fill : the_end_game.init.item.etericon.book.StageFill.values()) {
            var styled = EntrySettings.apply(entry, null, "stage_fill 0 1 " + fill.id());
            var edited = EntrySettings.apply(styled, null, "shape 0 1 square");
            var saved = edited.toJson(buffer.registryAccess());
            var restored = BookEntry.fromJson(id, saved, java.util.Map.of(), buffer.registryAccess());
            if (restored.stageFill() != fill) throw new AssertionError("Stage fill " + fill.id());
        }
        if (EntrySettings.apply(entry, null, "stage_fill 0 1 unknown") != null) throw new AssertionError("Unknown fill");
        var childId = ResourceLocation.parse("test:child");
        var child = BookEntry.builder(childId).chapter(id).requires(id).visibility(EntryVisibility.UNTIL_REQUIREMENTS).build();
        var catalog = new BookCatalog(Map.of(), Map.of(id, entry, childId, child), Map.of());
        var gated = EntrySettings.apply(child, catalog, "parent_stage 0 1 " + id);
        for (var mode : EntryVisibility.values()) {
            var configured = EntrySettings.apply(gated, catalog, "visibility 0 1 " + mode.getSerializedName());
            var saved = BookEntry.fromJson(childId, configured.toJson(buffer.registryAccess()), Map.of(), buffer.registryAccess());
            if (saved.visibility() != mode || saved.requiredStage(id) != 1) throw new AssertionError(mode);
        }
        if (EntrySettings.apply(gated, catalog, "visibility 0 1 unknown") != null) throw new AssertionError("Unknown visibility");
        var hint = EntrySettings.apply(gated, catalog, "visibility 0 1 hidden_with_line");
        var next = BookEntry.builder(ResourceLocation.parse("test:next")).chapter(id).requires(childId)
                .visibility(EntryVisibility.UNTIL_PARENTS_VISIBLE).build();
        var moved = gated.moved(-13, 17);
        var restored = BookEntry.fromJson(childId, moved.toJson(buffer.registryAccess()), Map.of(), buffer.registryAccess());
        if (restored.requiredStage(id) != 1 || restored.x() != child.x() - 13 || restored.y() != child.y() + 17)
            throw new AssertionError("Moving must preserve dependency settings");
        var progress = new BookProgress();
        progress.setState(id, EntryState.AVAILABLE);
        progress.setStage(id, 0);
        if (restored.isVisible(progress) || progress.requirementsMet(restored)) throw new AssertionError("Early access");
        if (hint.isVisible(progress, catalog) || next.isVisible(progress, catalog)) throw new AssertionError("Hidden dependency");
        progress.setStage(id, 1);
        if (!hint.isVisible(progress, catalog)) throw new AssertionError("Hint reveal");
        if (!next.isVisible(progress, new BookCatalog(Map.of(), Map.of(childId, hint), Map.of())))
            throw new AssertionError("Visible dependency");
        if (!restored.isVisible(progress) || !progress.requirementsMet(restored) || progress.requirementsMet(child))
            throw new AssertionError("Parent stage threshold");
        if (EntrySettings.apply(child, catalog, "parent_stage 0 3 " + id) != null)
            throw new AssertionError("Missing parent stage");
        var full = EntrySettings.apply(restored, catalog, "parent_stage 0 0 " + id);
        if (progress.requirementsMet(full)) throw new AssertionError("Full completion required");
        progress.setState(id, EntryState.OPENED);
        if (!progress.requirementsMet(full)) throw new AssertionError("Parent complete");
        var move = new MoveEntriesPayload("version", List.of(id, childId), -13, 17);
        MoveEntriesPayload.CODEC.encode(buffer, move);
        if (!move.equals(MoveEntriesPayload.CODEC.decode(buffer))) throw new AssertionError("Group move");
        var image = ResourceLocation.parse("test:textures/gui/icons.png");
        for (var selection : List.of(new TextureSelection(image, 512, 256, 0, 0, 512, 256, false),
                new TextureSelection(image, 512, 256, 496, 224, 16, 32, true))) {
            var result = EntrySettings.apply(entry, null, "texture 0 1 " + selection.encode());
            if (!selection.icon().equals(result.icon()) || !result.icon().equals(BookIcon.fromJson(result.icon().toJson())))
                throw new AssertionError("Texture round trip");
            if (result.icon().width() != (selection.atlas() ? 6 : 12) || result.icon().height() != (selection.atlas() ? 12 : 6))
                throw new AssertionError("Texture aspect ratio");
        }
        for (String invalid : List.of(image + " 0 16", image + " 16 16 -1 0 1 1", image + " 16 16 1 1 16 16",
                image + " 16 16 2147483647 0 2 2", "test:textures/../x.png 16 16", "test:textures/a.json 16 16")) {
            if (EntrySettings.apply(entry, null, "texture 0 1 " + invalid) != null) throw new AssertionError(invalid);
        }
        var changed = EntrySettings.withCondition(entry, 1, 0, replacement);
        if (!changed.stages().getFirst().equals(List.of(replacement)) || !changed.unlocks().equals(List.of(old))
                || !changed.stages().getLast().equals(List.of(old)) || !entry.stages().getFirst().equals(List.of(old)))
            throw new AssertionError("Only one stage should change");
        var study = new UnlockCondition.Study(id);
        if (EntrySettings.withCondition(entry, 0, 0, study) != null
                || !EntrySettings.withCondition(entry, 0, -1, study).unlocks().equals(List.of(old, study)))
            throw new AssertionError("Opening task edit");
        var payload = new EditConditionPayload(id, "version", 1, -1, 2, true, "sample", 19);
        EditConditionPayload.CODEC.encode(buffer, payload);
        if (!payload.equals(EditConditionPayload.CODEC.decode(buffer))) throw new AssertionError("Condition packet");
    }
}
