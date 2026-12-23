package the_end_game.init.item.etericon.editor;

import the_end_game.init.item.etericon.book.condition.ResearchConditions;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Items;
import the_end_game.init.item.etericon.book.BookCatalog;
import the_end_game.init.item.etericon.book.BookEntry;
import the_end_game.init.item.etericon.book.EntryAppearance;
import the_end_game.init.item.etericon.book.EntryVisibility;
import the_end_game.init.item.etericon.book.BookIcon;
import the_end_game.init.item.etericon.book.BookPage;
import the_end_game.init.item.etericon.book.UnlockCondition;
import the_end_game.init.item.etericon.book.StageFill;
import the_end_game.init.item.etericon.book.UnlockShape;

import java.util.ArrayList;
import java.util.List;

final class EntrySettings {
    private EntrySettings() {}

    static BookEntry apply(BookEntry entry, BookCatalog catalog, String request) {
        return apply(entry, catalog, request, null, -1);
    }

    static BookEntry withCondition(BookEntry entry, int stage, int index, UnlockCondition added) {
        return apply(entry, null, "condition " + stage + " 0 new", added, index);
    }

    private static BookEntry apply(BookEntry entry, BookCatalog catalog, String request, UnlockCondition replacement, int index) {
        if (request.startsWith("paste_task ")) {
            String[] values = request.split(" ");
            if (catalog == null || values.length != 5) return null;
            var id = ResourceLocation.tryParse(values[2]);
            var source = id == null ? null : catalog.entry(id);
            if (source == null) return null;
            try {
                int stage = Integer.parseInt(values[1]);
                int from = Integer.parseInt(values[3]);
                int row = Integer.parseInt(values[4]);
                if (stage < 0 || from < 0 || stage > entry.stages().size() || from > source.stages().size()) return null;
                var goals = from == 0 ? source.unlocks() : source.stages().get(from - 1);
                if (row < 0 || row >= goals.size()) return null;
                var added = goals.get(row);
                var existing = stage == 0 ? entry.unlocks() : entry.stages().get(stage - 1);
                if (existing.stream().anyMatch(old -> sameTarget(old, added))) return null;
                return withCondition(entry, stage, -1, added);
            } catch (NumberFormatException invalid) { return null; }
        }
        if (request.startsWith("curve ")) {
            String[] values = request.split(" ");
            if (values.length != 6) return null;
            var parent = ResourceLocation.tryParse(values[1]);
            if (parent == null || !entry.requires().contains(parent)) return null;
            int[] coords = new int[4];
            try {
                for (int i = 0; i < 4; i++) {
                    coords[i] = Integer.parseInt(values[i + 2]);
                    if (Math.abs((long) coords[i]) > 2 * BookEntry.MAP_LIMIT) return null;
                }
            } catch (NumberFormatException invalid) { return null; }
            var curve = new EntryAppearance.Curve(coords[0], coords[1], coords[2], coords[3]);
            return entry.withAppearance(entry.appearance().withLine(parent, new EntryAppearance.Line(false, curve)));
        }
        String[] parts = request.split(" ", 4);
        if (parts.length != 4) { return null; }
        int stage;
        int amount;
        try {
            stage = Integer.parseInt(parts[1]);
            amount = Integer.parseInt(parts[2]);
        } catch (NumberFormatException invalid) { return null; }
        if (stage < 0 || stage > entry.stages().size() || amount < 0) { return null; }
        ResourceLocation id = parts[0].equals("texture") ? null : ResourceLocation.tryParse(parts[3]);
        if (id == null && !parts[0].equals("texture")) { return null; }
        BookIcon icon = entry.icon();
        UnlockShape shape = entry.shape();
        EntryVisibility visibility = entry.visibility();
        StageFill fill = entry.stageFill();
        var thresholds = new java.util.LinkedHashMap<>(entry.requiredStages());
        List<UnlockCondition> unlocks = new ArrayList<>(entry.unlocks());
        List<List<UnlockCondition>> stages = new ArrayList<>(entry.stages());
        List<List<BookPage>> pages = new ArrayList<>(entry.stagePages());
        List<UnlockCondition> conditions = unlocks;
        if (stage > 0) {
            conditions = new ArrayList<>(stages.get(stage - 1));
            stages.set(stage - 1, conditions);
        }
        int replaceIndex = -1;
        if (parts[0].startsWith("edit:")) {
            String[] edit = parts[0].split(":", 3);
            if (edit.length != 3) return null;
            try { replaceIndex = Integer.parseInt(edit[1]); }
            catch (NumberFormatException invalid) { return null; }
            if (replaceIndex < 0 || replaceIndex >= conditions.size()) return null;
            parts[0] = edit[2];
            if (!List.of("research", "item", "kill", "study", "craft", "theory", "advancement").contains(parts[0])) return null;
        }
        switch (parts[0]) {
            case "condition" -> {
                if (replacement == null || index < -1 || index >= conditions.size()) return null;
                if (index < 0) conditions.add(replacement);
                else if (conditions.get(index).getClass() == replacement.getClass()) conditions.set(index, replacement);
                else return null;
            }
            case "texture" -> {
                icon = TextureSelection.decode(parts[3]);
                if (icon == null) return null;
            }
            case "icon" -> {
                var item = BuiltInRegistries.ITEM.getOptional(id).orElse(Items.AIR);
                if (item == Items.AIR) { return null; }
                icon = new BookIcon.ItemIcon(item.getDefaultInstance(), 16, 16);
            }
            case "parent_stage" -> {
                if (catalog == null || !entry.requires().contains(id)) return null;
                BookEntry parent = catalog.entry(id);
                if (parent == null || amount > parent.stages().size()) return null;
                if (amount == 0) thresholds.remove(id);
                else thresholds.put(id, amount);
            }
            case "visibility" -> {
                visibility = EntryVisibility.byName(parts[3]);
                if (!visibility.getSerializedName().equals(parts[3])) return null;
            }
            case "stage_fill" -> {
                fill = StageFill.byName(parts[3]);
                if (!fill.id().equals(parts[3])) return null;
            }
            case "shape" -> {
                shape = UnlockShape.byName(parts[3]);
                if (!shape.getSerializedName().equals(parts[3])) { return null; }
            }
            case "append" -> {
                if (stage != stages.size()) { return null; }
                stages.add(List.of());
                pages.add(List.of());
            }
            case "remove_stage" -> {
                if (stage == 0 || amount != stages.size()) { return null; }
                stages.remove(stage - 1);
                pages.remove(stage - 1);
            }
            case "page", "unpage" -> {
                if (stage == 0) { return null; }
                List<BookPage> group = new ArrayList<>(pages.get(stage - 1));
                if (parts[0].equals("page")) {
                    if (catalog.page(id) == null || group.stream().anyMatch(page -> id.equals(page.id()))) { return null; }
                    group.add(catalog.page(id));
                } else {
                    if (amount >= group.size()) { return null; }
                    group.remove(amount);
                }
                pages.set(stage - 1, group);
            }
            case "task_up", "task_down", "page_up", "page_down" -> {
                boolean page = parts[0].startsWith("page");
                if (page && stage == 0) return null;
                int next = amount + (parts[0].endsWith("up") ? -1 : 1);
                if (page) pages.set(stage - 1, new ArrayList<>(pages.get(stage - 1)));
                var rows = page ? pages.get(stage - 1) : conditions;
                if (amount >= rows.size() || next < 0 || next >= rows.size()) return null;
                java.util.Collections.swap(rows, amount, next);
            }
            case "remove" -> {
                if (amount >= conditions.size()) { return null; }
                conditions.remove(amount);
            }
            default -> {
                if (amount < 1) { return null; }
                UnlockCondition added = switch (parts[0]) {
                    case "research" -> new UnlockCondition.Research(amount);
                    case "theory" -> new UnlockCondition.Theory(id);
                    case "study" -> new UnlockCondition.Study(id);
                    case "advancement" -> new UnlockCondition.Advancement(id);
                    case "kill" -> BuiltInRegistries.ENTITY_TYPE.containsKey(id) || ResearchConditions.isKill(id) ? new UnlockCondition.Kill(id, amount) : null;
                    case "craft" -> BuiltInRegistries.ITEM.containsKey(id) ? new UnlockCondition.Craft(id) : null;
                    case "item" -> BuiltInRegistries.ITEM.containsKey(id) ? new UnlockCondition.Item(id, amount) : null;
                    default -> null;
                };
                if (added == null) { return null; }
                if (replaceIndex >= 0) {
                    if (conditions.get(replaceIndex).getClass() != added.getClass()) return null;
                    for (int i = 0; i < conditions.size(); i++)
                        if (i != replaceIndex && sameTarget(conditions.get(i), added)) return null;
                    conditions.set(replaceIndex, added);
                } else {
                    conditions.removeIf(old -> sameTarget(old, added));
                    conditions.add(added);
                }
            }
        }
        return new BookEntry(entry.id(), entry.chapter(), entry.title(), entry.tooltip(), shape, entry.x(), entry.y(),
                entry.requires(), unlocks, entry.startUnlocked(), visibility, icon, entry.pages(),
                entry.availablePages(), entry.openedPages(), stages, entry.hiddenUntil(), pages, fill, thresholds, entry.appearance());
    }

    private static boolean sameTarget(UnlockCondition old, UnlockCondition added) {
        if (old instanceof UnlockCondition.Research && added instanceof UnlockCondition.Research) { return true; }
        if (old instanceof UnlockCondition.Kill a && added instanceof UnlockCondition.Kill b) { return a.entity().equals(b.entity()); }
        if (old instanceof UnlockCondition.Item a && added instanceof UnlockCondition.Item b) { return a.item().equals(b.item()); }
        return old.equals(added);
    }
}
