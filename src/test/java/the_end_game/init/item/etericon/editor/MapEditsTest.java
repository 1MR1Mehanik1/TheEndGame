package the_end_game.init.item.etericon.editor;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import the_end_game.init.item.etericon.book.*;
import the_end_game.init.item.etericon.network.editor.MapEditPayload;
import the_end_game.init.item.etericon.network.editor.MapEditPayload.Action;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.UUID;

final class MapEditsTest {
    private static ResourceLocation id(String path) { return ResourceLocation.parse("the_end_game:" + path); }

    private static BookCatalog apply(BookCatalog catalog, MapEditPayload edit) {
        return MapEdits.prepare(catalog, edit, unused -> false);
    }

    static void run(RegistryFriendlyByteBuf buffer) {
        var a = id("a");
        var b = id("b");
        var c = id("chapter");
        var parent = BookEntry.builder(a).chapter(c).pos(10, 12).stage(new UnlockCondition.Research(3)).build();
        var child = BookEntry.builder(b).chapter(c).pos(18, 30).requires(a).build();
        var chapter = ChapterEditor.edit(null, BookChapter.builder(c).build(), "item", 15, 5, "minecraft:diamond");
        var catalog = new BookCatalog(Map.of(c, chapter), Map.of(a, parent, b, child), Map.of());
        child = EntrySettings.apply(child, catalog, "parent_stage 0 1 " + a);
        catalog = new BookCatalog(Map.of(c, chapter), Map.of(a, parent, b, child), Map.of());
        var ids = List.of(a, b);
        var objects = List.of(chapter.layout().objects().getFirst().id());
        var curved = EntrySettings.apply(child, catalog, "curve " + a + " 10 -24 22 17");
        if (curved == null || EntrySettings.apply(child, catalog, "curve " + c + " 1 2 3 4") != null)
            throw new AssertionError("Invalid curve parent");
        var styled = new BookCatalog(Map.of(c, chapter), Map.of(a, parent, b, curved), Map.of());
        styled = apply(styled, new MapEditPayload("v", Action.TOGGLE_LINE, c, List.of(b), List.of(), a, 0, 0));
        styled = apply(styled, new MapEditPayload("v", Action.RESIZE, c, ids, objects, null, 4, 0));
        styled = apply(styled, new MapEditPayload("v", Action.ROTATE, c, ids, objects, null, -15, 0));
        styled = apply(styled, new MapEditPayload("v", Action.ALIGN_Y, c, ids, objects, null, 0, 0));
        styled = BookCatalog.fromJson(styled.toJson(buffer.registryAccess()), buffer.registryAccess());
        var decoration = styled.chapter(c).layout().objects().getFirst();
        var line = styled.entry(b).appearance().line(a);
        if (!line.hidden() || line.curve().ay() != -24 || styled.entry(b).requiredStage(a) != 1
                || styled.entry(b).appearance().size() != 28 || decoration.size() != 28 || decoration.rotation() != 345
                || styled.entry(b).y() != 12 || decoration.y() != 12) throw new AssertionError("Layout round trip");
        var precise = apply(styled, new MapEditPayload("v", Action.SET_ANGLE, c, List.of(), objects, null, 27, 0));
        precise = apply(precise, new MapEditPayload("v", Action.SET_SIZE, c, List.of(a), List.of(), null, 42, 0));
        if (precise.entry(a).appearance().size() != 42 || precise.chapter(c).layout().objects().getFirst().rotation() != 27)
            throw new AssertionError("Precise transforms");
        if (apply(precise, new MapEditPayload("v", Action.SET_SIZE, c, List.of(a), List.of(), null, 999, 0)) != null)
            throw new AssertionError("Oversized node");
        var cloneStyle = apply(styled, new MapEditPayload("v", Action.PASTE, c, ids, objects, c, 0, 0));
        if (!cloneStyle.entry(id("b_copy")).appearance().line(id("a_copy")).equals(line))
            throw new AssertionError("Curve remapping");
        var d = id("second");
        var more = ChapterEditor.manage(styled, styled.chapter(c), "chapter_new", "second Second");
        more = ChapterEditor.manage(more, more.chapter(d), "chapter_group", "Group");
        var focused = ChapterEditor.edit(more, more.chapter(c), "focus", 0, 0, b.toString());
        var linked = ChapterEditor.edit(more, focused, "link", 99, 99, b.toString());
        more = new BookCatalog(Map.of(c, linked, d, more.chapter(d)), more.entries(), more.pages());
        more = BookCatalog.fromJson(more.toJson(buffer.registryAccess()), buffer.registryAccess());
        if (!more.chapter(c).layout().focus().equals(b) || !more.chapter(d).layout().group().equals("Group")
                || !more.chapter(c).layout().objects().getLast().link().equals(b)) throw new AssertionError("Chapter metadata");
        var transferred = apply(more, new MapEditPayload("v", Action.TRANSFER, c, List.of(b), objects, d, 0, 0));
        if (!transferred.entry(b).chapter().equals(d) || transferred.chapter(c).layout().focus() != null
                || transferred.chapter(d).layout().objects().size() != 1 || !transferred.entry(b).appearance().line(a).equals(line))
            throw new AssertionError("Chapter transfer");
        if (ChapterEditor.manage(transferred, transferred.chapter(d), "chapter_delete", d.toString()) != null)
            throw new AssertionError("Deleting occupied chapter");
        var unlinked = apply(transferred, new MapEditPayload("v", Action.DELETE, d, List.of(b), List.of(), null, 0, 0));
        if (!unlinked.chapter(c).layout().objects().isEmpty()) throw new AssertionError("Dangling link");
        var copiedTask = EntrySettings.apply(child, catalog, "paste_task 0 " + a + " 1 0");
        if (!copiedTask.unlocks().equals(parent.stages().getFirst()) ||
                EntrySettings.apply(copiedTask, catalog, "paste_task 0 " + a + " 1 0") != null)
            throw new AssertionError("Task copy");
        var move = new MapEditPayload("v", Action.MOVE, c, ids, objects, null, 6, -2);
        MapEditPayload.CODEC.encode(buffer, move);
        if (!move.equals(MapEditPayload.CODEC.decode(buffer))) throw new AssertionError("Group packet");
        var moved = apply(catalog, move);
        if (moved.entry(a).x() != 16 || moved.entry(b).y() != 28 || moved.chapter(c).layout().objects().getFirst().y() != 3)
            throw new AssertionError("Mixed move");
        var pasted = apply(catalog, new MapEditPayload("v", Action.PASTE, c, ids, objects, c, 50, 20));
        var clone = pasted.entry(id("b_copy"));
        if (clone.x() != 58 || clone.y() != 38 || !clone.requires().equals(List.of(id("a_copy")))
                || clone.requiredStage(id("a_copy")) != 1 || pasted.chapter(c).layout().objects().getLast().x() != 55)
            throw new AssertionError("Internal links and positions");
        var free = apply(catalog, new MapEditPayload("v", Action.PASTE_FREE, c, ids, objects, c, 60, 100));
        if (!free.entry(id("b_copy")).requires().isEmpty()) throw new AssertionError("Paste without parents");
        var cycle = new MapEditPayload("v", Action.ADD_PARENT, c, List.of(a), List.of(), b, 0, 0);
        if (apply(catalog, cycle) != null) throw new AssertionError("Cycle");
        var removed = apply(catalog, new MapEditPayload("v", Action.DELETE, c, List.of(a), objects, null, 0, 0));
        if (removed.entry(a) != null || !removed.entry(b).requires().isEmpty() || !removed.chapter(c).layout().objects().isEmpty())
            throw new AssertionError("Delete and detach");
        var edited = EntrySettings.apply(parent, catalog, "edit:0:research 1 7 points");
        if (!edited.stages().getFirst().equals(List.of(new UnlockCondition.Research(7)))) throw new AssertionError("Task replacement");
        var updated = ChapterEditor.edit(catalog, chapter, "replace_item", 0, 0, objects.getFirst() + " minecraft:gold_ingot");
        var replaced = updated.layout().objects().getFirst();
        if (!replaced.id().equals(objects.getFirst()) || replaced.x() != 15 || !(replaced.icon() instanceof BookIcon.ItemIcon icon)
                || !icon.stack().is(net.minecraft.world.item.Items.GOLD_INGOT)) throw new AssertionError("Change object icon");
        var two = EntrySettings.apply(copiedTask, catalog, "craft 0 1 minecraft:stick");
        var reordered = EntrySettings.apply(two, catalog, "task_up 0 1 row");
        if (!(reordered.unlocks().getFirst() instanceof UnlockCondition.Craft) || !(two.unlocks().getFirst() instanceof UnlockCondition.Research))
            throw new AssertionError("Task order");
        try {
            var file = CatalogExport.save(Path.of("build"), styled.toJson(buffer.registryAccess()));
            try (var zip = new java.util.zip.ZipFile(file.toFile())) {
                if (zip.getEntry("pack.mcmeta") == null || zip.getEntry("data/the_end_game/etericon/chapters/chapter.json") == null
                        || zip.getEntry("data/the_end_game/etericon/entries/b.json") == null) throw new AssertionError("Catalog export");
            } finally { Files.deleteIfExists(file); }
            history(catalog, moved);
        }
        catch (IOException e) { throw new AssertionError(e); }
    }

    private static void history(BookCatalog before, BookCatalog after) throws IOException {
        var dir = Files.createTempDirectory(Path.of("build"), "editor-history");
        var first = dir.resolve("first.json");
        var second = dir.resolve("second.json");
        try {
            Files.writeString(first, "old");
            var change = new EditorHistory.Change(UUID.randomUUID(), before, after, List.of(
                    new EditorHistory.FileEdit(first, "old".getBytes(), "new".getBytes()),
                    new EditorHistory.FileEdit(second, null, "another".getBytes())));
            if (!change.apply(true) || !change.apply(false) || Files.exists(second) || !Files.readString(first).equals("old"))
                throw new AssertionError("Undo");
            if (!change.apply(true) || !Files.readString(first).equals("new")) throw new AssertionError("Redo");
            Files.writeString(second, "external");
            if (change.apply(false) || !Files.readString(first).equals("new")) throw new AssertionError("External edit");
        } finally {
            Files.deleteIfExists(first);
            Files.deleteIfExists(second);
            Files.deleteIfExists(dir);
        }
    }
}
