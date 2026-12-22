package the_end_game.init.item.etericon.editor;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Items;
import the_end_game.init.item.etericon.book.BookCatalog;
import the_end_game.init.item.etericon.book.BookChapter;
import the_end_game.init.item.etericon.book.BookIcon;
import the_end_game.init.item.etericon.book.ChapterLayout;
import the_end_game.init.item.etericon.book.ChapterLayout.Decoration;

import java.util.ArrayList;
import java.util.UUID;

final class ChapterEditor {
    static BookChapter edit(BookCatalog catalog, BookChapter chapter, String action, int x, int y, String value) {
        var objects = new ArrayList<>(chapter.layout().objects());
        var background = chapter.layout().background();
        switch (action) {
            case "reset" -> background = null;
            case "background", "texture" -> {
                BookIcon icon = TextureSelection.decode(value);
                if (icon == null) return null;
                if (action.equals("background")) background = icon;
                else objects.add(new Decoration(UUID.randomUUID(), x, y, 24, icon));
            }
            case "item" -> {
                var item = BuiltInRegistries.ITEM.get(ResourceLocation.parse(value));
                if (item == null || item == Items.AIR) return null;
                objects.add(new Decoration(UUID.randomUUID(), x, y, 24, new BookIcon.ItemIcon(item.getDefaultInstance(), 16, 16)));
            }
            case "duplicate" -> {
                String[] parts = value.split(" ", 2);
                if (parts.length != 2) return null;
                var source = catalog.chapter(ResourceLocation.parse(parts[0]));
                if (source == null) return null;
                UUID id = UUID.fromString(parts[1]);
                var original = source.layout().objects().stream().filter(o -> o.id().equals(id)).findFirst().orElse(null);
                if (original == null) return null;
                objects.add(new Decoration(UUID.randomUUID(), x, y, original.size(), original.icon()));
            }
            case "remove", "larger", "smaller", "move" -> {
                UUID id = UUID.fromString(value);
                var original = objects.stream().filter(o -> o.id().equals(id)).findFirst().orElse(null);
                if (original == null) return null;
                int index = objects.indexOf(original);
                if (action.equals("remove")) objects.remove(index);
                else if (action.equals("move")) objects.set(index, new Decoration(id, x, y, original.size(), original.icon()));
                else objects.set(index, new Decoration(id, original.x(), original.y(),
                        original.size() + (action.equals("larger") ? 4 : -4), original.icon()));
            }
            default -> { return null; }
        }
        return chapter.withLayout(new ChapterLayout(background, objects));
    }
}
