package the_end_game.init.item.etericon.editor;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.mojang.logging.LogUtils;
import net.minecraft.core.HolderLookup;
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
        Map<ResourceLocation, BookEntry> entries = new LinkedHashMap<>(catalog.entries());
        entries.put(id, entry);
        if (!writeEntry(player, entry)) { return Result.error("gui.the_end_game.etericon.editor.error.save"); }
        apply(player, new BookCatalog(catalog.chapters(), entries, catalog.pages()));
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
        if (entry.id().equals(parentEntry.id())) { return Result.error("gui.the_end_game.etericon.editor.error.self"); }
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
            if (parts[0].equals("paste")) {
                var source = catalog.entry(ResourceLocation.parse(parts[3]));
                if (source == null) return invalid;
                String path = source.id().getPath();
                String prefix = path.substring(0, Math.min(80, path.length())) + "_copy";
                ResourceLocation copyId = parseId(prefix);
                for (int n = 2; copyId != null && (catalog.entry(copyId) != null || isEditable(player, copyId)); n++) {
                    copyId = parseId(prefix + n);
                }
                if (copyId == null) return invalid;
                var copy = new BookEntry(copyId, id, source.title(), source.tooltip(), source.shape(), x, y,
                        source.requires(), source.unlocks(), source.startUnlocked(), source.visibility(), source.icon(),
                        source.pages(), source.availablePages(), source.openedPages(), source.stages(), source.hiddenUntil(),
                        source.stagePages(), source.stageFill(), source.requiredStages());
                if (!writeEntry(player, copy)) return Result.error("gui.the_end_game.etericon.editor.error.save");
                var entries = new LinkedHashMap<>(catalog.entries());
                entries.put(copyId, copy);
                apply(player, new BookCatalog(catalog.chapters(), entries, catalog.pages()));
                return Result.ok("gui.the_end_game.etericon.editor.created", copyId.toString());
            }
            var chapter = ChapterEditor.edit(catalog, catalog.chapter(id), parts[0], x, y, parts[3]);
            if (chapter == null) return invalid;
            String json = GSON.toJson(chapter.toJson(player.server.registryAccess()));
            if (!writeData(player, id, "chapters", json)) return Result.error("gui.the_end_game.etericon.editor.error.save");
            var chapters = new LinkedHashMap<>(catalog.chapters());
            chapters.put(id, chapter);
            apply(player, new BookCatalog(chapters, catalog.entries(), catalog.pages()));
            return Result.ok("gui.the_end_game.etericon.editor.updated", id.toString());
        } catch (IllegalArgumentException | net.minecraft.ResourceLocationException ex) {
            return invalid;
        }
    }

    public static Result move(ServerPlayer player, String version, List<ResourceLocation> ids, int dx, int dy) {
        var invalid = Result.error("gui.the_end_game.etericon.editor.error.action");
        if (!BookManager.version().equals(version) || ids.isEmpty() || ids.size() > 1024
                || Math.abs((long) dx) > 100000 || Math.abs((long) dy) > 100000) return invalid;
        BookCatalog catalog = BookManager.getOrJavaOnly();
        var entries = new LinkedHashMap<>(catalog.entries());
        ResourceLocation chapter = null;
        for (var id : ids) {
            var entry = catalog.entry(id);
            if (entry == null || !id.equals(parseId(id.toString())) || entries.get(id) != entry) return invalid;
            if (chapter != null && !chapter.equals(entry.chapter())) return invalid;
            chapter = entry.chapter();
            if (!isEditable(player, id)) return Result.error("gui.the_end_game.etericon.editor.error.not_editable", id.toString());
            entries.put(id, entry.moved(dx, dy));
        }
        List<ResourceLocation> written = new ArrayList<>();
        for (var id : ids) {
            written.add(id);
            if (!writeEntry(player, entries.get(id))) {
                for (var saved : written) writeEntry(player, catalog.entry(saved));
                return invalid;
            }
        }
        apply(player, new BookCatalog(catalog.chapters(), entries, catalog.pages()));
        return Result.ok("gui.the_end_game.etericon.editor.updated", ids.size());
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
        Map<ResourceLocation, BookEntry> entries = new LinkedHashMap<>(catalog.entries());
        entries.remove(id);
        apply(player, new BookCatalog(catalog.chapters(), entries, catalog.pages()));
        deleteFile(player, id);
        return Result.ok("gui.the_end_game.etericon.editor.deleted", id.toString());
    }

    private static BookEntry withRequires(BookEntry source, List<ResourceLocation> requires) {
        return new BookEntry(source.id(), source.chapter(), source.title(), source.tooltip(), source.shape(), source.x(), source.y(),
                requires, source.unlocks(), source.startUnlocked(), source.visibility(), source.icon(),
                source.pages(), source.availablePages(), source.openedPages(), source.stages(), source.hiddenUntil(), source.stagePages(), source.stageFill(), source.requiredStages());
    }

    private static BookEntry withUnlocks(BookEntry source, List<UnlockCondition> unlocks) {
        return new BookEntry(source.id(), source.chapter(), source.title(), source.tooltip(), source.shape(), source.x(), source.y(),
                source.requires(), unlocks, source.startUnlocked(), source.visibility(), source.icon(),
                source.pages(), source.availablePages(), source.openedPages(), source.stages(), source.hiddenUntil(), source.stagePages(), source.stageFill(), source.requiredStages());
    }

    static boolean replace(ServerPlayer player, BookCatalog catalog, BookEntry entry) {
        return replace(player, catalog, entry, 0);
    }

    private static boolean replace(ServerPlayer player, BookCatalog catalog, BookEntry entry, int removedStage) {
        if (!isEditable(player, entry.id())) { return false; }
        if (!writeEntry(player, entry)) { return false; }
        if (removedStage > 0) {
            for (ServerPlayer online : player.server.getPlayerList().getPlayers()) {
                EtericonApi.getProgress(online).onStageRemoved(entry, removedStage);
            }
        }
        Map<ResourceLocation, BookEntry> entries = new LinkedHashMap<>(catalog.entries());
        entries.put(entry.id(), entry);
        apply(player, new BookCatalog(catalog.chapters(), entries, catalog.pages()));
        return true;
    }

    private static void apply(ServerPlayer player, BookCatalog catalog) {
        BookManager.set(catalog);
        NetworkInit.broadcastCatalog();
    }

    /** Узел можно править, только если он лежит файлом — иначе это контент из кода/датапака. */
    static boolean isEditable(ServerPlayer player, ResourceLocation id) {
        for (Path directory : entryDirectories(player)) {
            if (Files.isRegularFile(directory.resolve(id.getPath() + ".json"))) { return true; }
        }
        return false;
    }

    private static boolean writeEntry(ServerPlayer player, BookEntry entry) {
        HolderLookup.Provider provider = player.server.registryAccess();
        String json = GSON.toJson(entry.toJson(provider));
        return writeData(player, entry.id(), "entries", json);
    }

    private static boolean writeData(ServerPlayer player, ResourceLocation id, String folder, String json) {
        boolean world = false;
        for (Path directory : entryDirectories(player)) {
            Path file = directory.resolveSibling(folder).resolve(id.getPath() + ".json");
            try {
                Files.createDirectories(file.getParent());
                Files.writeString(file, json, StandardCharsets.UTF_8);
                if (isWorldDirectory(player, directory)) { world = true; }
            } catch (IOException exception) {
                LOGGER.error("Unable to save Etericon {} to {}", id, file, exception);
            }
        }
        return world;
    }

    private static void deleteFile(ServerPlayer player, ResourceLocation id) {
        for (Path directory : entryDirectories(player)) {
            Path file = directory.resolve(id.getPath() + ".json");
            try {
                Files.deleteIfExists(file);
            } catch (IOException exception) {
                LOGGER.error("Unable to delete Etericon entry file {}", file, exception);
            }
        }
    }

    private static boolean isWorldDirectory(ServerPlayer player, Path directory) {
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
