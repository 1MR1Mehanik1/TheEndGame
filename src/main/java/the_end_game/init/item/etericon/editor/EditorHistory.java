package the_end_game.init.item.etericon.editor;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.mojang.logging.LogUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import the_end_game.init.NetworkInit;
import the_end_game.init.item.etericon.book.BookCatalog;
import the_end_game.init.item.etericon.book.BookManager;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

final class EditorHistory {
    private static final Gson JSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Map<MinecraftServer, EditorHistory> HISTORIES = new WeakHashMap<>();
    private final Deque<Change> undo = new ArrayDeque<>();
    private final Deque<Change> redo = new ArrayDeque<>();

    record FileEdit(Path path, byte[] before, byte[] after) {
        byte[] read() throws IOException { return Files.exists(path) ? Files.readAllBytes(path) : null; }

        void write(boolean forward) throws IOException {
            byte[] content = forward ? after : before;
            if (content == null) Files.deleteIfExists(path);
            else {
                Files.createDirectories(path.getParent());
                Files.write(path, content);
            }
        }
    }

    record Change(UUID author, BookCatalog before, BookCatalog after, List<FileEdit> files) {
        boolean apply(boolean forward) {
            var pending = new ArrayDeque<FileEdit>();
            try {
                for (var file : files) {
                    if (!Arrays.equals(file.read(), forward ? file.before : file.after)) return false;
                }
                for (var file : files) {
                    pending.push(file);
                    file.write(forward);
                }
            } catch (IOException failure) {
                for (var file : pending) {
                    try { file.write(!forward); }
                    catch (IOException rollback) { failure.addSuppressed(rollback); }
                }
                LogUtils.getLogger().error("Cannot save Etericon changes", failure);
                return false;
            }
            return true;
        }
    }

    private static void collect(List<FileEdit> files, List<Path> roots, String folder, ResourceLocation id,
                                String json, boolean existingEntry) throws IOException {
        if (!id.equals(EtericonEditor.parseId(id.toString()))) throw new IOException("Invalid editor id " + id);
        byte[] after = json == null ? null : json.getBytes(StandardCharsets.UTF_8);
        boolean found = false;
        for (var root : roots) {
            Path path = root.resolveSibling(folder).resolve(id.getPath() + ".json");
            byte[] before = Files.exists(path) ? Files.readAllBytes(path) : null;
            if (before != null && !existingEntry && folder.equals("entries")) throw new IOException("Entry already exists " + id);
            if (before != null) found = true;
            if (!Arrays.equals(before, after)) files.add(new FileEdit(path, before, after));
        }
        if (existingEntry && !found) throw new IOException("No editable file for " + id);
    }

    static boolean commit(ServerPlayer player, BookCatalog before, BookCatalog after, boolean reversible) {
        var roots = EtericonEditor.entryDirectories(player);
        if (roots.isEmpty() || !EtericonEditor.isWorldDirectory(player, roots.getFirst())) return false;
        var files = new ArrayList<FileEdit>();
        try {
            var ids = new LinkedHashSet<>(before.entries().keySet());
            ids.addAll(after.entries().keySet());
            for (var id : ids) {
                var old = before.entry(id);
                var next = after.entry(id);
                if (old == next) continue;
                collect(files, roots, "entries", id, next == null ? null : JSON.toJson(next.toJson(player.registryAccess())), old != null);
            }
            for (var id : before.chapters().keySet()) {
                if (after.chapter(id) == null) collect(files, roots, "chapters", id, null, true);
            }
            for (var chapter : after.chapters().values()) {
                if (before.chapter(chapter.id()) == null) {
                    for (var root : roots) {
                        if (Files.exists(root.resolveSibling("chapters").resolve(chapter.id().getPath() + ".json")))
                            throw new IOException("Chapter already exists " + chapter.id());
                    }
                }
                if (before.chapter(chapter.id()) == chapter) continue;
                collect(files, roots, "chapters", chapter.id(), JSON.toJson(chapter.toJson(player.registryAccess())), false);
            }
        } catch (IOException ex) {
            LogUtils.getLogger().error("Cannot prepare Etericon changes", ex);
            return false;
        }
        if (files.isEmpty()) return true;
        var change = new Change(player.getUUID(), before, after, List.copyOf(files));
        if (!change.apply(true)) return false;
        BookManager.set(after);
        var history = HISTORIES.computeIfAbsent(player.server, ignored -> new EditorHistory());
        history.redo.clear();
        if (!reversible || !history.undo.isEmpty() && history.undo.peek().after != before) history.undo.clear();
        if (reversible) {
            history.undo.push(change);
            if (history.undo.size() > 32) history.undo.removeLast();
        }
        return true;
    }

    static boolean step(ServerPlayer player, boolean forward) {
        var history = HISTORIES.get(player.server);
        if (history == null) return false;
        var source = forward ? history.redo : history.undo;
        var change = source.peek();
        if (change == null || !change.author.equals(player.getUUID())
                || BookManager.get() != (forward ? change.before : change.after) || !change.apply(forward)) return false;
        BookManager.set(forward ? change.after : change.before);
        (forward ? history.undo : history.redo).push(source.pop());
        NetworkInit.broadcastCatalog();
        return true;
    }
}
