package the_end_game.init.item.etericon.editor;

import net.minecraft.core.HolderLookup;
import net.minecraft.resources.ResourceLocation;
import the_end_game.init.item.etericon.book.BookCatalog;
import the_end_game.init.item.etericon.book.BookChapter;
import the_end_game.init.item.etericon.book.BookIcon;

import java.util.Map;

final class ChapterEditorTest {
    static void run(HolderLookup.Provider registries) {
        var id = ResourceLocation.parse("test:chapter");
        var chapter = BookChapter.builder(id).build();
        var catalog = new BookCatalog(Map.of(id, chapter), Map.of(), Map.of());
        var item = ChapterEditor.edit(catalog, chapter, "item", 12, -24, "minecraft:emerald");
        var atlas = ChapterEditor.edit(catalog, item, "texture", 24, 8, "test:textures/map.png 64 64 4 5 10 16");
        var styled = ChapterEditor.edit(catalog, atlas, "background", 0, 0, "test:textures/map.png 64 64");
        var restored = BookChapter.fromJson(id, styled.toJson(registries), registries);
        var objects = restored.layout().objects();
        if (objects.size() != 2 || !(objects.getFirst().icon() instanceof BookIcon.ItemIcon)
                || !(objects.getLast().icon() instanceof BookIcon.AtlasIcon)
                || !(restored.layout().background() instanceof BookIcon.TextureIcon)
                || !chapter.layout().objects().isEmpty()) throw new AssertionError("Chapter layout round trip");
        String key = objects.getFirst().id().toString();
        var updated = new BookCatalog(Map.of(id, restored), Map.of(), Map.of());
        var copy = ChapterEditor.edit(updated, restored, "duplicate", 7, 9, id + " " + key);
        var moved = ChapterEditor.edit(updated, copy, "move", -15, 20, key);
        var larger = ChapterEditor.edit(updated, moved, "larger", 0, 0, key);
        var first = larger.layout().objects().getFirst();
        if (first.size() != 28 || first.x() != -15 || first.y() != 20 || larger.layout().objects().getLast().x() != 7)
            throw new AssertionError("Editing independent copies");
        var deleted = ChapterEditor.edit(updated, larger, "remove", 0, 0, key);
        var reset = ChapterEditor.edit(updated, deleted, "reset", 0, 0, "-");
        if (reset.layout().background() != null || reset.layout().objects().size() != 2)
            throw new AssertionError("Reset and remove");
    }
}
