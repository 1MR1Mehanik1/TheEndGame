package the_end_game.init.item.etericon.editor;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

public final class CatalogExport {
    private CatalogExport() {}

    public static Path save(Path directory, JsonObject catalog) throws IOException {
        Files.createDirectories(directory);
        var file = Files.createTempFile(directory, "etericon-", ".zip");
        var gson = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
        try (var zip = new ZipOutputStream(Files.newOutputStream(file))) {
            var meta = new JsonObject();
            var pack = new JsonObject();
            pack.addProperty("pack_format", 48);
            pack.addProperty("description", "Etericon");
            meta.add("pack", pack);
            write(zip, "pack.mcmeta", gson.toJson(meta));
            for (var section : List.of("chapters", "entries", "pages")) {
                for (var entry : catalog.getAsJsonObject(section).entrySet()) {
                    var id = ResourceLocation.parse(entry.getKey());
                    String name = "data/" + id.getNamespace() + "/etericon/" + section + "/" + id.getPath() + ".json";
                    if (!Path.of(name).normalize().toString().replace('\\', '/').equals(name)) throw new IOException("Invalid id " + id);
                    write(zip, name, gson.toJson(entry.getValue()));
                }
            }
        } catch (IOException | RuntimeException error) {
            Files.deleteIfExists(file);
            throw error;
        }
        return file;
    }

    private static void write(ZipOutputStream zip, String name, String content) throws IOException {
        zip.putNextEntry(new ZipEntry(name));
        zip.write(content.getBytes(StandardCharsets.UTF_8));
        zip.closeEntry();
    }
}
