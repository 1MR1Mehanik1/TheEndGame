package the_end_game.init.item.etericon.editor;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Items;
import the_end_game.init.item.etericon.book.BookCatalog;
import the_end_game.init.item.etericon.book.BookChapter;
import the_end_game.init.item.etericon.book.BookIcon;
import the_end_game.init.item.etericon.book.ChapterLayout;
import the_end_game.init.item.etericon.book.ChapterLayout.Decoration;

import net.minecraft.network.chat.Component;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.ArrayList;
import java.util.UUID;

final class ChapterEditor {
    static BookCatalog manage(BookCatalog catalog, BookChapter current, String action, String value) {
        var chapters = new LinkedHashMap<>(catalog.chapters());
        var sorted = catalog.sortedChapters();
        Component title = current.title();
        Component subtitle = current.subtitle();
        BookIcon icon = current.icon();
        switch (action) {
            case "chapter_group" -> {
                if (value.length() > 48 || value.chars().anyMatch(Character::isISOControl)) return null;
                chapters.put(current.id(), current.withLayout(current.layout().withGroup(value.equals("-") ? "" : value.strip())));
            }
            case "chapter_new" -> {
                var parts = value.split(" ", 2);
                var id = EtericonEditor.parseId(parts[0]);
                if (id == null || chapters.containsKey(id) || parts.length < 2 || parts[1].isBlank()) return null;
                chapters.put(id, new BookChapter(id, Component.literal(parts[1]), Component.empty(), null,
                        sorted.stream().mapToInt(BookChapter::order).max().orElse(0) + 1, 0, 0, 0, 0, 0, 0, 0, 0, null, null, null, null, true, List.of()));
            }
            case "chapter_delete" -> {
                if (chapters.size() <= 1 || !current.id().toString().equals(value) || !catalog.entriesFor(current.id()).isEmpty()
                        || !current.layout().objects().isEmpty()) return null;
                chapters.remove(current.id());
            }
            case "chapter_prev", "chapter_next" -> {
                sorted.removeIf(c -> !c.layout().group().equals(current.layout().group()));
                int index = sorted.indexOf(current);
                int next = index + (action.equals("chapter_prev") ? -1 : 1);
                if (next < 0 || next >= sorted.size()) return null;
                java.util.Collections.swap(sorted, index, next);
                for (int i = 0; i < sorted.size(); i++) {
                    var c = sorted.get(i);
                    if (c.order() != i) chapters.put(c.id(), update(c, c.title(), c.subtitle(), c.icon(), i));
                }
            }
            case "chapter_text", "chapter_item", "chapter_texture" -> {
                if (action.equals("chapter_text")) {
                    var parts = value.split("\n", -1);
                    if (parts.length != 2 || !parts[1].isEmpty() && !parts[1].startsWith("+")) return null;
                    if (!parts[0].isBlank()) title = Component.literal(parts[0]);
                    if (!parts[1].isEmpty()) subtitle = Component.literal(parts[1].substring(1));
                } else if (action.equals("chapter_item")) {
                    var item = BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(value)).orElse(Items.AIR);
                    if (item == Items.AIR) return null;
                    icon = new BookIcon.ItemIcon(item.getDefaultInstance(), 16, 16);
                } else {
                    icon = TextureSelection.decode(value);
                    if (icon == null) return null;
                }
                chapters.put(current.id(), update(current, title, subtitle, icon, current.order()));
            }
            default -> { return null; }
        }
        return new BookCatalog(chapters, catalog.entries(), catalog.pages());
    }

    private static BookChapter update(BookChapter c, Component title, Component subtitle, BookIcon icon, int order) {
        return new BookChapter(c.id(), title, subtitle, icon, order, c.bookmark(), c.frame(), c.left(), c.right(),
                c.bookmarkWidth(), c.bookmarkHeight(), c.frameWidth(), c.frameHeight(), c.bookmarkImage(), c.frameImage(),
                c.leftImage(), c.rightImage(), c.startUnlocked(), c.unlocks(), c.layout());
    }

    static BookChapter edit(BookCatalog catalog, BookChapter chapter, String action, int x, int y, String value) {
        var objects = new ArrayList<>(chapter.layout().objects());
        var background = chapter.layout().background();
        var focus = chapter.layout().focus();
        switch (action) {
            case "focus", "link" -> {
                var id = ResourceLocation.tryParse(value);
                if (id == null || catalog.entry(id) == null) return null;
                if (action.equals("focus")) {
                    if (!catalog.entry(id).chapter().equals(chapter.id())) return null;
                    focus = id.equals(focus) ? null : id;
                } else {
                    objects.add(new Decoration(UUID.randomUUID(), x, y, 24, catalog.entry(id).icon(), 0, id));
                }
            }
            case "replace_item", "replace_texture" -> {
                var parts = value.split(" ", 2);
                if (parts.length != 2) return null;
                var id = UUID.fromString(parts[0]);
                var old = objects.stream().filter(o -> o.id().equals(id)).findFirst().orElse(null);
                if (old == null || old.link() != null) return null;
                BookIcon icon;
                if (action.equals("replace_texture")) {
                    icon = TextureSelection.decode(parts[1]);
                    if (icon == null) return null;
                } else {
                    var item = BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(parts[1])).orElse(Items.AIR);
                    if (item == Items.AIR) return null;
                    icon = new BookIcon.ItemIcon(item.getDefaultInstance(), 16, 16);
                }
                objects.set(objects.indexOf(old), new Decoration(id, old.x(), old.y(), old.size(), icon, old.rotation(), null));
            }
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
                objects.add(original.at(UUID.randomUUID(), x, y));
            }
            case "remove", "larger", "smaller", "move", "rotate", "reverse", "front", "back" -> {
                UUID id = UUID.fromString(value);
                var original = objects.stream().filter(o -> o.id().equals(id)).findFirst().orElse(null);
                if (original == null) return null;
                int index = objects.indexOf(original);
                if (action.equals("remove")) objects.remove(index);
                else if (action.equals("move")) objects.set(index, original.at(id, x, y));
                else if (action.equals("front")) { objects.remove(index); objects.addLast(original); }
                else if (action.equals("back")) { objects.remove(index); objects.addFirst(original); }
                else if (action.equals("rotate") || action.equals("reverse"))
                    objects.set(index, original.transform(0, action.equals("rotate") ? 15 : -15));
                else objects.set(index, original.transform(action.equals("larger") ? 4 : -4, 0));
            }
            default -> { return null; }
        }
        return chapter.withLayout(new ChapterLayout(background, objects, focus, chapter.layout().group()));
    }
}
