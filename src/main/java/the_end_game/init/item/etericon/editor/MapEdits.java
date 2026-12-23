package the_end_game.init.item.etericon.editor;

import net.minecraft.resources.ResourceLocation;
import the_end_game.init.item.etericon.book.BookCatalog;
import the_end_game.init.item.etericon.book.BookEntry;
import the_end_game.init.item.etericon.book.ChapterLayout;
import the_end_game.init.item.etericon.book.EntryAppearance;
import the_end_game.init.item.etericon.book.ChapterLayout.Decoration;
import the_end_game.init.item.etericon.network.editor.MapEditPayload;
import the_end_game.init.item.etericon.network.editor.MapEditPayload.Action;

import java.util.*;
import java.util.function.Predicate;

final class MapEdits {
    private MapEdits() {}

    static boolean reaches(Map<ResourceLocation, BookEntry> entries, ResourceLocation from, ResourceLocation to) {
        var queue = new ArrayDeque<ResourceLocation>();
        var seen = new HashSet<ResourceLocation>();
        queue.add(from);
        while (!queue.isEmpty()) {
            var id = queue.removeFirst();
            if (id.equals(to)) return true;
            if (seen.add(id) && entries.containsKey(id)) queue.addAll(entries.get(id).requires());
        }
        return false;
    }

    static BookCatalog prepare(BookCatalog catalog, MapEditPayload edit, Predicate<ResourceLocation> occupied) {
        var ids = new LinkedHashSet<>(edit.entries());
        var objects = new LinkedHashSet<>(edit.objects());
        var chapter = catalog.chapter(edit.chapter());
        if (chapter == null || ids.isEmpty() && objects.isEmpty() || ids.size() != edit.entries().size()
                || objects.size() != edit.objects().size()) return null;
        for (var id : ids) {
            var entry = catalog.entry(id);
            if (entry == null || !entry.chapter().equals(edit.chapter())) return null;
        }
        var decorations = chapter.layout().objects().stream().filter(o -> objects.contains(o.id())).toList();
        if (decorations.size() != objects.size()) return null;
        var entries = new LinkedHashMap<>(catalog.entries());
        var chapters = new LinkedHashMap<>(catalog.chapters());
        var action = edit.action();
        var target = edit.target();
        switch (action) {
            case ADD_PARENT, DROP_PARENT, ADD_CHILD, DROP_CHILD -> {
                if (target == null || !entries.containsKey(target) || ids.contains(target) || ids.isEmpty()) return null;
                boolean parent = action == Action.ADD_PARENT || action == Action.DROP_PARENT;
                boolean add = action == Action.ADD_PARENT || action == Action.ADD_CHILD;
                for (var id : ids) {
                    var child = entries.get(parent ? id : target);
                    var required = parent ? target : id;
                    var links = new ArrayList<>(child.requires());
                    if (add) {
                        if (links.contains(required)) continue;
                        if (reaches(entries, required, child.id())) return null;
                        links.add(required);
                    } else if (!links.remove(required)) continue;
                    entries.put(child.id(), EtericonEditor.withRequires(child, links));
                }
            }
            case DELETE -> {
                ids.forEach(entries::remove);
                entries.replaceAll((id, entry) -> Collections.disjoint(entry.requires(), ids) ? entry :
                        EtericonEditor.withRequires(entry, entry.requires().stream().filter(p -> !ids.contains(p)).toList()));
                for (var ch : catalog.chapters().values()) {
                    var layout = ch.layout();
                    var remaining = layout.objects().stream().filter(o -> !(ch == chapter && objects.contains(o.id()))
                            && !ids.contains(o.link())).toList();
                    var focus = ids.contains(layout.focus()) ? null : layout.focus();
                    if (remaining.size() != layout.objects().size() || focus != layout.focus())
                        chapters.put(ch.id(), ch.withLayout(new ChapterLayout(layout.background(), remaining, focus, layout.group())));
                }
            }
            case TOGGLE_LINE, CLEAR_CURVE -> {
                if (ids.size() != 1 || target == null || !objects.isEmpty()) return null;
                var entry = entries.get(ids.getFirst());
                if (!entry.requires().contains(target)) return null;
                var style = entry.appearance();
                var line = style.line(target);
                var next = action == Action.TOGGLE_LINE ? new EntryAppearance.Line(!line.hidden(), line.curve())
                        : new EntryAppearance.Line(line.hidden(), null);
                entries.put(entry.id(), entry.withAppearance(style.withLine(target, next)));
            }
            case SET_SIZE, SET_ANGLE -> {
                if (ids.size() + objects.size() != 1) return null;
                if (action == Action.SET_ANGLE && (objects.isEmpty() || edit.x() < 0 || edit.x() >= 360)) return null;
                if (action == Action.SET_SIZE && (edit.x() < (ids.isEmpty() ? 4 : 12) || edit.x() > (ids.isEmpty() ? 256 : 72))) return null;
                if (!ids.isEmpty()) {
                    var entry = entries.get(ids.getFirst());
                    entries.put(entry.id(), entry.withAppearance(new EntryAppearance(edit.x(), entry.appearance().lines())));
                } else {
                    var object = decorations.getFirst();
                    var list = new ArrayList<>(chapter.layout().objects());
                    list.set(list.indexOf(object), action == Action.SET_SIZE ? object.transform(edit.x() - object.size(), 0)
                            : object.transform(0, edit.x() - object.rotation()));
                    chapters.put(chapter.id(), chapter.withLayout(chapter.layout().withObjects(list)));
                }
            }
            case RESIZE, ROTATE, ALIGN_X, ALIGN_Y, STYLE -> {
                if (action == Action.RESIZE && Math.abs((long) edit.x()) != 4) return null;
                if (action == Action.ROTATE && (objects.isEmpty() || Math.abs((long) edit.x()) != 15)) return null;
                var template = target == null ? null : entries.get(target);
                if (action == Action.STYLE && (template == null || ids.isEmpty())) return null;
                var first = ids.isEmpty() ? null : entries.get(ids.getFirst());
                int x = first == null ? decorations.getFirst().x() : Math.round(first.x());
                int y = first == null ? decorations.getFirst().y() : Math.round(first.y());
                for (var id : ids) {
                    var e = entries.get(id);
                    if (action == Action.ALIGN_X) e = e.moved(x - e.x(), 0);
                    if (action == Action.ALIGN_Y) e = e.moved(0, y - e.y());
                    if (action == Action.RESIZE) e = e.withAppearance(new EntryAppearance(e.appearance().size() + edit.x(), e.appearance().lines()));
                    if (action == Action.STYLE) {
                        e = EntrySettings.apply(e, catalog, "shape 0 1 " + template.shape().getSerializedName());
                        e = EntrySettings.apply(e, catalog, "stage_fill 0 1 " + template.stageFill().id());
                        e = e.withAppearance(new EntryAppearance(template.appearance().size(), e.appearance().lines()));
                    }
                    entries.put(id, e);
                }
                if (!objects.isEmpty() && action != Action.STYLE) {
                    var list = new ArrayList<>(chapter.layout().objects());
                    list.replaceAll(o -> !objects.contains(o.id()) ? o : switch (action) {
                        case ALIGN_X -> o.at(o.id(), x, o.y());
                        case ALIGN_Y -> o.at(o.id(), o.x(), y);
                        case ROTATE -> o.transform(0, edit.x());
                        default -> o.transform(edit.x(), 0);
                    });
                    chapters.put(chapter.id(), chapter.withLayout(chapter.layout().withObjects(list)));
                }
            }
            case TRANSFER -> {
                var destination = target == null ? null : catalog.chapter(target);
                if (destination == null || destination == chapter) return null;
                for (var id : ids) {
                    var e = entries.get(id);
                    entries.put(id, new BookEntry(id, target, e.title(), e.tooltip(), e.shape(), e.x(), e.y(), e.requires(),
                            e.unlocks(), e.startUnlocked(), e.visibility(), e.icon(), e.pages(), e.availablePages(), e.openedPages(),
                            e.stages(), e.hiddenUntil(), e.stagePages(), e.stageFill(), e.requiredStages(), e.appearance()));
                }
                var layout = chapter.layout();
                var rest = layout.objects().stream().filter(o -> !objects.contains(o.id())).toList();
                if (rest.size() != layout.objects().size() || ids.contains(layout.focus()))
                    chapters.put(chapter.id(), chapter.withLayout(new ChapterLayout(layout.background(), rest,
                            ids.contains(layout.focus()) ? null : layout.focus(), layout.group())));
                if (!objects.isEmpty()) {
                    var list = new ArrayList<>(destination.layout().objects());
                    if (list.stream().anyMatch(o -> objects.contains(o.id()))) return null;
                    list.addAll(decorations);
                    chapters.put(target, destination.withLayout(destination.layout().withObjects(list)));
                }
            }
            case MOVE, PASTE, PASTE_FREE -> {
                boolean paste = action != Action.MOVE;
                var destination = paste && target != null ? catalog.chapter(target) : chapter;
                if (destination == null || Math.abs((long) edit.x()) > 100000 || Math.abs((long) edit.y()) > 100000) return null;
                var copies = new LinkedHashMap<ResourceLocation, ResourceLocation>();
                if (paste) {
                    for (var id : ids) {
                        String base = id.getPath().substring(0, Math.min(80, id.getPath().length())) + "_copy";
                        int suffix = 1;
                        ResourceLocation next;
                        do {
                            next = EtericonEditor.parseId(base + (suffix == 1 ? "" : suffix));
                            if (next == null || ++suffix > 10000) return null;
                        } while (entries.containsKey(next) || copies.containsValue(next) || occupied.test(next));
                        copies.put(id, next);
                    }
                }
                var first = ids.isEmpty() ? null : entries.get(ids.getFirst());
                int dx = edit.x(), dy = edit.y();
                if (paste) {
                    dx -= first == null ? decorations.getFirst().x() : Math.round(first.x());
                    dy -= first == null ? decorations.getFirst().y() : Math.round(first.y());
                }
                for (var id : ids) {
                    var source = entries.get(id);
                    if (!paste) {
                        entries.put(id, source.moved(dx, dy));
                        continue;
                    }
                    var requires = new ArrayList<ResourceLocation>();
                    var stages = new LinkedHashMap<ResourceLocation, Integer>();
                    if (action != Action.PASTE_FREE) {
                        for (var parent : source.requires()) {
                            var mapped = copies.getOrDefault(parent, parent);
                            requires.add(mapped);
                            if (source.requiredStage(parent) > 0) stages.put(mapped, source.requiredStage(parent));
                        }
                    }
                    var copy = new BookEntry(copies.get(id), destination.id(), source.title(), source.tooltip(), source.shape(),
                            source.x() + dx, source.y() + dy, requires, source.unlocks(), source.startUnlocked(),
                            source.visibility(), source.icon(), source.pages(), source.availablePages(), source.openedPages(),
                            source.stages(), source.hiddenUntil(), source.stagePages(), source.stageFill(), stages, source.appearance().remap(requires, copies));
                    entries.put(copy.id(), copy);
                }
                if (!objects.isEmpty()) {
                    var list = new ArrayList<>(destination.layout().objects());
                    for (var o : decorations) {
                        var next = o.at(paste ? UUID.randomUUID() : o.id(), o.x() + dx, o.y() + dy);
                        if (paste) list.add(next);
                        else list.set(list.indexOf(o), next);
                    }
                    chapters.put(destination.id(), destination.withLayout(destination.layout().withObjects(list)));
                }
            }
            default -> { return null; }
        }
        return new BookCatalog(chapters, entries, catalog.pages());
    }
}
