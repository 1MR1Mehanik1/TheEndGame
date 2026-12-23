package the_end_game.init.item.etericon.editor;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.mojang.logging.LogUtils;
import the_end_game.init.item.etericon.network.editor.MapEditPayload;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.LevelResource;
import org.slf4j.Logger;
import the_end_game.Main;
import the_end_game.init.item.etericon.EtericonApi;
import the_end_game.init.item.etericon.book.BookCatalog;
import the_end_game.init.item.etericon.book.BookEntry;
import the_end_game.init.item.etericon.book.BookManager;
import the_end_game.init.item.etericon.book.UnlockCondition;
import the_end_game.init.item.etericon.book.UnlockShape;
import the_end_game.init.NetworkInit;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Серверная часть редактора изучений: создаёт/меняет/удаляет узлы карты
 * и пишет их в json (datapack мира + исходники мода), чтобы они переживали /reload.
 */
public final class EtericonEditor {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final int PACK_FORMAT = 48;
    private static final String ENTRIES_DIR = "etericon/entries";

    private EtericonEditor() {}

    public record Result(boolean ok, Component message) {
        public static Result ok(String key, Object... args) { return new Result(true, Component.translatable(key, args)); }
        public static Result error(String key, Object... args) { return new Result(false, Component.translatable(key, args)); }
    }

    public static Result create(ServerPlayer player, String rawId, String title, String chapterId, float x, float y, String shapeName) {
        return create(player, rawId, title, chapterId, x, y, shapeName, null);
    }

    private static Result create(ServerPlayer player, String rawId, String title, String chapterId, float x, float y,
                                 String shapeName, String task) {
        ResourceLocation id = parseId(rawId);
        if (id == null) { return Result.error("gui.the_end_game.etericon.editor.error.id"); }
        ResourceLocation chapter = chapterId == null || chapterId.isBlank() ? null : ResourceLocation.tryParse(chapterId);
        BookCatalog catalog = BookManager.getOrJavaOnly();
        if (chapter == null || catalog.chapter(chapter) == null) { return Result.error("gui.the_end_game.etericon.editor.error.chapter"); }
        if (catalog.entry(id) != null) { return Result.error("gui.the_end_game.etericon.editor.error.taken", id.toString()); }
        float clampedX = Math.max(-BookEntry.MAP_LIMIT, Math.min(BookEntry.MAP_LIMIT, x));
        float clampedY = Math.max(-BookEntry.MAP_LIMIT, Math.min(BookEntry.MAP_LIMIT, y));
        Component label = Component.literal(title == null || title.isBlank() ? id.getPath() : title.trim());
        BookEntry entry = BookEntry.builder(id)
                .chapter(chapter)
                .title(label)
                .shape(UnlockShape.byName(shapeName))
                .pos(clampedX, clampedY)
                .build();
        if (task != null) {
            entry = EntrySettings.apply(entry, catalog, "paste_task 0 " + task);
            if (entry == null) return Result.error("gui.the_end_game.etericon.editor.error.action");
        }
        Map<ResourceLocation, BookEntry> entries = new LinkedHashMap<>(catalog.entries());
        entries.put(id, entry);
        if (!save(player, catalog, new BookCatalog(catalog.chapters(), entries, catalog.pages()))) return Result.error("gui.the_end_game.etericon.editor.error.save");
        return Result.ok("gui.the_end_game.etericon.editor.created", id.toString());
    }

    public static Result addParent(ServerPlayer player, String entryId, String parentId) {
        ResourceLocation id = parseId(entryId);
        ResourceLocation parent = parseId(parentId);
        if (id == null || parent == null) { return Result.error("gui.the_end_game.etericon.editor.error.id"); }
        BookCatalog catalog = BookManager.getOrJavaOnly();
        BookEntry entry = catalog.entry(id);
        BookEntry parentEntry = catalog.entry(parent);
        if (entry == null) { return Result.error("gui.the_end_game.etericon.editor.error.missing", id.toString()); }
        if (parentEntry == null) { return Result.error("gui.the_end_game.etericon.editor.error.missing", parent.toString()); }
        if (MapEdits.reaches(catalog.entries(), parent, id)) { return Result.error("gui.the_end_game.etericon.editor.error.self"); }
        if (entry.requires().contains(parentEntry.id())) { return Result.error("gui.the_end_game.etericon.editor.error.has_parent", parentEntry.id().toString()); }
        List<ResourceLocation> requires = new ArrayList<>(entry.requires());
        requires.add(parentEntry.id());
        BookEntry updated = withRequires(entry, requires);
        if (!replace(player, catalog, updated)) { return Result.error("gui.the_end_game.etericon.editor.error.not_editable", id.toString()); }
        return Result.ok("gui.the_end_game.etericon.editor.parent_bound", parentEntry.id().toString(), id.toString());
    }

    public static Result clearParents(ServerPlayer player, String entryId) {
        ResourceLocation id = parseId(entryId);
        if (id == null) { return Result.error("gui.the_end_game.etericon.editor.error.id"); }
        BookCatalog catalog = BookManager.getOrJavaOnly();
        BookEntry entry = catalog.entry(id);
        if (entry == null) { return Result.error("gui.the_end_game.etericon.editor.error.missing", id.toString()); }
        if (entry.requires().isEmpty()) { return Result.error("gui.the_end_game.etericon.editor.error.no_parents"); }
        BookEntry updated = withRequires(entry, List.of());
        if (!replace(player, catalog, updated)) { return Result.error("gui.the_end_game.etericon.editor.error.not_editable", id.toString()); }
        return Result.ok("gui.the_end_game.etericon.editor.parents_cleared", id.toString());
    }

    public static Result removeParent(ServerPlayer player, String entryId, String parentId) {
        ResourceLocation id = parseId(entryId);
        ResourceLocation parent = parseId(parentId);
        if (id == null || parent == null) { return Result.error("gui.the_end_game.etericon.editor.error.id"); }
        BookCatalog catalog = BookManager.getOrJavaOnly();
        BookEntry entry = catalog.entry(id);
        if (entry == null) { return Result.error("gui.the_end_game.etericon.editor.error.missing", id.toString()); }
        if (!entry.requires().contains(parent)) { return Result.error("gui.the_end_game.etericon.editor.error.no_parents"); }
        List<ResourceLocation> requires = new ArrayList<>(entry.requires());
        requires.remove(parent);
        BookEntry updated = withRequires(entry, requires);
        if (!replace(player, catalog, updated)) { return Result.error("gui.the_end_game.etericon.editor.error.not_editable", id.toString()); }
        return Result.ok("gui.the_end_game.etericon.editor.parent_unbound", parent.toString(), id.toString());
    }

    public static Result mapAction(ServerPlayer player, String chapterId, String request) {
        BookCatalog catalog = BookManager.getOrJavaOnly();
        ResourceLocation id = parseId(chapterId);
        var invalid = Result.error("gui.the_end_game.etericon.editor.error.action");
        if (id == null || !id.toString().equals(chapterId) || catalog.chapter(id) == null) return invalid;
        String[] parts = request.split(" ", 4);
        if (parts.length != 4) return invalid;
        try {
            int x = Math.clamp(Integer.parseInt(parts[1]), -BookEntry.MAP_LIMIT, BookEntry.MAP_LIMIT);
            int y = Math.clamp(Integer.parseInt(parts[2]), -BookEntry.MAP_LIMIT, BookEntry.MAP_LIMIT);
            if (parts[0].equals("from_task")) {
                var values = parts[3].split(" ", 5);
                if (values.length < 4) return invalid;
                return create(player, values[3], values.length == 5 ? values[4] : "", chapterId, x, y, "circle",
                        values[0] + " " + values[1] + " " + values[2]);
            }
            if (parts[0].equals("paste")) {
                return batch(player, new MapEditPayload(BookManager.version(), MapEditPayload.Action.PASTE,
                        id, List.of(ResourceLocation.parse(parts[3])), List.of(), id, x, y));
            }
            if (parts[0].startsWith("chapter_")) {
                var next = ChapterEditor.manage(catalog, catalog.chapter(id), parts[0], parts[3]);
                if (next == null) return invalid;
                if (!save(player, catalog, next)) return Result.error("gui.the_end_game.etericon.editor.error.save");
                return Result.ok("gui.the_end_game.etericon.editor.updated", id.toString());
            }
            var chapter = ChapterEditor.edit(catalog, catalog.chapter(id), parts[0], x, y, parts[3]);
            if (chapter == null) return invalid;
            var chapters = new LinkedHashMap<>(catalog.chapters());
            chapters.put(id, chapter);
            if (!save(player, catalog, new BookCatalog(chapters, catalog.entries(), catalog.pages()))) return Result.error("gui.the_end_game.etericon.editor.error.save");
            return Result.ok("gui.the_end_game.etericon.editor.updated", id.toString());
        } catch (IllegalArgumentException | net.minecraft.ResourceLocationException ex) {
            return invalid;
        }
    }

    public static Result move(ServerPlayer player, String version, List<ResourceLocation> ids, int dx, int dy) {
        var entry = ids.isEmpty() ? null : BookManager.getOrJavaOnly().entry(ids.getFirst());
        if (entry == null) return Result.error("gui.the_end_game.etericon.editor.error.id");
        return batch(player, new MapEditPayload(version, MapEditPayload.Action.MOVE, entry.chapter(), ids, List.of(), null, dx, dy));
    }

    public static Result batch(ServerPlayer player, MapEditPayload edit) {
        String prefix = "gui.the_end_game.etericon.editor.";
        if (!BookManager.version().equals(edit.version())) return Result.error(prefix + "error.action");
        if (edit.action() == MapEditPayload.Action.UNDO || edit.action() == MapEditPayload.Action.REDO) {
            return EditorHistory.step(player, edit.action() == MapEditPayload.Action.REDO)
                    ? Result.ok(prefix + "history_ok") : Result.error(prefix + "history_empty");
        }
        var catalog = BookManager.getOrJavaOnly();
        var updated = MapEdits.prepare(catalog, edit, id -> isEditable(player, id));
        if (updated == null) return Result.error(prefix + "invalid_batch");
        if (!save(player, catalog, updated)) return Result.error(prefix + "error.save");
        return Result.ok(prefix + "updated", edit.entries().size() + edit.objects().size());
    }

    private static boolean save(ServerPlayer player, BookCatalog catalog, BookCatalog updated) {
        if (!EditorHistory.commit(player, catalog, updated, true)) return false;
        NetworkInit.broadcastCatalog();
        return true;
    }

    public static Result text(ServerPlayer player, String entryId, String request) {
        var catalog = BookManager.getOrJavaOnly();
        var id = parseId(entryId);
        var source = id == null ? null : catalog.entry(id);
        String[] parts = request.split("\n", -1);
        if (source == null || parts.length != 2 || !parts[1].isEmpty() && !parts[1].startsWith("+"))
            return Result.error("gui.the_end_game.etericon.editor.error.action");
        var name = parts[0].isBlank() ? source.title() : Component.literal(parts[0]);
        var tooltip = parts[1].isEmpty() ? source.tooltip() : Component.literal(parts[1].substring(1));
        var entry = new BookEntry(id, source.chapter(), name, tooltip, source.shape(), source.x(), source.y(),
                source.requires(), source.unlocks(), source.startUnlocked(), source.visibility(), source.icon(),
                source.pages(), source.availablePages(), source.openedPages(), source.stages(), source.hiddenUntil(),
                source.stagePages(), source.stageFill(), source.requiredStages(), source.appearance());
        if (!replace(player, catalog, entry)) return Result.error("gui.the_end_game.etericon.editor.error.save");
        return Result.ok("gui.the_end_game.etericon.editor.updated", id.toString());
    }

    public static Result configure(ServerPlayer player, String entryId, String request) {
        ResourceLocation id = parseId(entryId);
        BookCatalog catalog = BookManager.getOrJavaOnly();
        BookEntry entry = id == null ? null : catalog.entry(id);
        if (entry == null) { return Result.error("gui.the_end_game.etericon.editor.error.id"); }
        String[] parts = request.split(" ", 4);
        boolean removing = parts[0].equals("remove_stage");
        if (removing && (parts.length != 4 || !BookManager.version().equals(parts[3]))) {
            return Result.error("gui.the_end_game.etericon.editor.error.action");
        }
        BookEntry updated = EntrySettings.apply(entry, catalog, request);
        if (updated == null) { return Result.error("gui.the_end_game.etericon.editor.error.action"); }
        int removedStage = removing ? Integer.parseInt(parts[1]) : 0;
        if (!replace(player, catalog, updated, removedStage)) {
            return Result.error("gui.the_end_game.etericon.editor.error.not_editable", id.toString());
        }
        return Result.ok("gui.the_end_game.etericon.editor.updated", id.toString());
    }

    public static Result setTheory(ServerPlayer player, String entryId, String theoryId) {
        ResourceLocation id = parseId(entryId);
        if (id == null) { return Result.error("gui.the_end_game.etericon.editor.error.id"); }
        BookCatalog catalog = BookManager.getOrJavaOnly();
        BookEntry entry = catalog.entry(id);
        if (entry == null) { return Result.error("gui.the_end_game.etericon.editor.error.missing", id.toString()); }
        String raw = theoryId == null ? "" : theoryId.trim();
        ResourceLocation theory = raw.isEmpty() ? null : ResourceLocation.tryParse(raw);
        if (!raw.isEmpty() && theory == null) { return Result.error("gui.the_end_game.etericon.editor.error.id"); }
        List<UnlockCondition> unlocks = new ArrayList<>(entry.unlocks());
        boolean cleared;
        if (theory == null) {
            unlocks.removeIf(condition -> condition instanceof UnlockCondition.Theory);
            cleared = true;
        } else {
            UnlockCondition.Theory condition = new UnlockCondition.Theory(theory);
            cleared = unlocks.remove(condition);
            if (!cleared) { unlocks.add(condition); }
        }
        BookEntry updated = withUnlocks(entry, unlocks);
        if (!replace(player, catalog, updated)) { return Result.error("gui.the_end_game.etericon.editor.error.not_editable", id.toString()); }
        return cleared
                ? Result.ok("gui.the_end_game.etericon.editor.theory_cleared", id.toString())
                : Result.ok("gui.the_end_game.etericon.editor.theory_set", id.toString(), theory.toString());
    }

    public static Result delete(ServerPlayer player, String entryId) {
        ResourceLocation id = parseId(entryId);
        if (id == null) { return Result.error("gui.the_end_game.etericon.editor.error.id"); }
        BookCatalog catalog = BookManager.getOrJavaOnly();
        if (catalog.entry(id) == null) { return Result.error("gui.the_end_game.etericon.editor.error.missing", id.toString()); }
        if (!isEditable(player, id)) { return Result.error("gui.the_end_game.etericon.editor.error.not_editable", id.toString()); }
        var result = batch(player, new MapEditPayload(BookManager.version(), MapEditPayload.Action.DELETE,
                catalog.entry(id).chapter(), List.of(id), List.of(), null, 0, 0));
        if (!result.ok()) return result;
        return Result.ok("gui.the_end_game.etericon.editor.deleted", id.toString());
    }

    static BookEntry withRequires(BookEntry source, List<ResourceLocation> requires) {
        return new BookEntry(source.id(), source.chapter(), source.title(), source.tooltip(), source.shape(), source.x(), source.y(),
                requires, source.unlocks(), source.startUnlocked(), source.visibility(), source.icon(),
                source.pages(), source.availablePages(), source.openedPages(), source.stages(), source.hiddenUntil(), source.stagePages(), source.stageFill(), source.requiredStages(), source.appearance());
    }

    private static BookEntry withUnlocks(BookEntry source, List<UnlockCondition> unlocks) {
        return new BookEntry(source.id(), source.chapter(), source.title(), source.tooltip(), source.shape(), source.x(), source.y(),
                source.requires(), unlocks, source.startUnlocked(), source.visibility(), source.icon(),
                source.pages(), source.availablePages(), source.openedPages(), source.stages(), source.hiddenUntil(), source.stagePages(), source.stageFill(), source.requiredStages(), source.appearance());
    }

    static boolean replace(ServerPlayer player, BookCatalog catalog, BookEntry entry) {
        return replace(player, catalog, entry, 0);
    }

    private static boolean replace(ServerPlayer player, BookCatalog catalog, BookEntry entry, int removedStage) {
        if (!isEditable(player, entry.id())) { return false; }
        Map<ResourceLocation, BookEntry> entries = new LinkedHashMap<>(catalog.entries());
        entries.put(entry.id(), entry);
        if (!EditorHistory.commit(player, catalog, new BookCatalog(catalog.chapters(), entries, catalog.pages()), removedStage == 0)) return false;
        if (removedStage > 0) {
            for (ServerPlayer online : player.server.getPlayerList().getPlayers()) {
                EtericonApi.getProgress(online).onStageRemoved(entry, removedStage);
            }
        }
        NetworkInit.broadcastCatalog();
        return true;
    }

    /** Узел можно править, только если он лежит файлом — иначе это контент из кода/датапака. */
    static boolean isEditable(ServerPlayer player, ResourceLocation id) {
        for (Path directory : entryDirectories(player)) {
            if (Files.isRegularFile(directory.resolve(id.getPath() + ".json"))) { return true; }
        }
        return false;
    }

    static boolean isWorldDirectory(ServerPlayer player, Path directory) {
        return directory.equals(worldEntriesDirectory(player.server));
    }

    static List<Path> entryDirectories(ServerPlayer player) {
        List<Path> result = new ArrayList<>(2);
        Path world = worldEntriesDirectory(player.server);
        if (world != null) { result.add(world); }
        Path source = sourceEntriesDirectory();
        if (source != null) { result.add(source); }
        return result;
    }

    private static Path worldEntriesDirectory(MinecraftServer server) {
        try {
            Path worldPack = server.getWorldPath(LevelResource.DATAPACK_DIR).resolve(Main.MOD_ID);
            Path directory = worldPack.resolve("data").resolve(Main.MOD_ID).resolve(ENTRIES_DIR);
            Files.createDirectories(directory);
            writePackMeta(worldPack);
            return directory;
        } catch (Exception exception) {
            LOGGER.error("Unable to prepare Etericon editor world directory", exception);
            return null;
        }
    }

    private static Path sourceEntriesDirectory() {
        try {
            Path workingDirectory = Path.of(System.getProperty("user.dir")).toAbsolutePath();
            Path projectDirectory = "run".equals(workingDirectory.getFileName().toString()) && workingDirectory.getParent() != null ? workingDirectory.getParent() : workingDirectory;
            Path directory = projectDirectory.resolve("src").resolve("main").resolve("resources").resolve("data").resolve(Main.MOD_ID).resolve(ENTRIES_DIR);
            Files.createDirectories(directory);
            return directory;
        } catch (Exception exception) {
            return null;
        }
    }

    private static void writePackMeta(Path worldPack) throws IOException {
        Path meta = worldPack.resolve("pack.mcmeta");
        if (Files.exists(meta)) { return; }
        JsonObject root = new JsonObject();
        JsonObject pack = new JsonObject();
        pack.addProperty("pack_format", PACK_FORMAT);
        pack.addProperty("description", "The End Game etericon entries");
        root.add("pack", pack);
        Files.createDirectories(worldPack);
        Files.writeString(meta, GSON.toJson(root), StandardCharsets.UTF_8);
    }

    /** Принимает "custom_1", "the_end_game:custom_1"; пространство имён всегда своё. */
    static ResourceLocation parseId(String raw) {
        if (raw == null) { return null; }
        String text = raw.trim().toLowerCase(java.util.Locale.ROOT);
        if (text.isEmpty()) { return null; }
        int colon = text.indexOf(':');
        if (colon >= 0) { text = text.substring(colon + 1); }
        if (text.isEmpty() || text.length() > 96) { return null; }
        for (int index = 0; index < text.length(); index++) {
            char symbol = text.charAt(index);
            boolean allowed = symbol >= 'a' && symbol <= 'z' || symbol >= '0' && symbol <= '9' || symbol == '_' || symbol == '-' || symbol == '/' || symbol == '.';
            if (!allowed) { return null; }
        }
        if (text.startsWith("/") || text.endsWith("/") || text.contains("..")) { return null; }
        return ResourceLocation.tryBuild(Main.MOD_ID, text);
    }
}
