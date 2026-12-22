package the_end_game.handler.util;

import com.google.gson.JsonArray;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.client.gui.font.providers.GlyphProviderDefinition;
import net.minecraft.network.chat.Component;

import javax.imageio.ImageIO;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

public final class RuneFontTest {
    private static final Path ASSETS = Path.of("src/main/resources/assets");

    private static JsonArray providers(String path) throws Exception {
        var list = JsonParser.parseString(Files.readString(ASSETS.resolve(path))).getAsJsonObject().getAsJsonArray("providers");
        for (var item : list) GlyphProviderDefinition.Conditional.CODEC.parse(JsonOps.INSTANCE, item).getOrThrow();
        return list;
    }

    private static String grid(JsonArray providers, int index) {
        StringBuilder values = new StringBuilder();
        var rows = providers.get(index).getAsJsonObject().getAsJsonArray("chars");
        if (rows.size() != 16) throw new AssertionError("Atlas rows");
        for (var row : rows) {
            if (row.getAsString().length() != 16) throw new AssertionError("Atlas columns");
            values.append(row.getAsString());
        }
        return values.toString();
    }

    public static void run() throws Exception {
        var font = providers("the_end_game/font/runes.json");
        var upper = grid(font, 0);
        var lower = grid(font, 1);
        var inline = grid(providers("minecraft/font/default.json"), 0);
        String alphabet = "АБВГДЕЁЖЗИЙКЛМНОПРСТУФХЦЧШЩЪЫЬЭЮЯ";
        if (!upper.startsWith(alphabet) || !lower.equals(upper.toLowerCase(Locale.ROOT))) throw new AssertionError("Alphabet");
        var image = ImageIO.read(ASSETS.resolve("the_end_game/textures/font/runes.png").toFile());
        for (int i = 0; i < 256; i++) {
            boolean visible = false;
            for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++)
                visible |= (image.getRGB(i % 16 * 16 + x, i / 16 * 16 + y) >>> 24) != 0;
            if (visible != (i < 33) || visible != (inline.charAt(i) != 0)) throw new AssertionError("Cell " + i);
            if (visible && (!RuneFont.expand("&$" + upper.charAt(i)).equals(inline.substring(i, i + 1))
                    || !RuneFont.expand("&$" + lower.charAt(i)).equals(inline.substring(i, i + 1))))
                throw new AssertionError("Mapping " + i);
        }
        String english = "ABCDEFGHIJKLMNOPQRSTUVWXYZ";
        String equivalents = "абцдефычяжклмнопёрстэвшхуз";
        for (int provider = 2; provider <= 3; provider++) {
            String letters = provider == 2 ? english : english.toLowerCase(Locale.ROOT);
            String atlas = grid(font, provider);
            if (atlas.chars().filter(c -> c != 0).count() != 26) throw new AssertionError("Latin atlas");
            for (int i = 0; i < letters.length(); i++) {
                int cell = lower.indexOf(equivalents.charAt(i));
                if (atlas.charAt(cell) != letters.charAt(i) || !RuneFont.expand("&$" + letters.charAt(i)).equals(inline.substring(cell, cell + 1)))
                    throw new AssertionError("Latin mapping " + i);
            }
        }
        String plain = "&а &{Привет} &a &7 &l &r §6 &$1 ";
        String raw = plain + "&${Ёж Я! Az} &$а &$Z &7";
        String expected = plain + inline.substring(6, 8) + " " + inline.charAt(32) + "! " + inline.charAt(0)
                + inline.charAt(8) + " " + inline.charAt(0) + " " + inline.charAt(8) + " &7";
        String typed = "";
        for (char c : raw.toCharArray()) {
            var change = RuneFont.insertion(typed, typed.length(), String.valueOf(c));
            typed = change == null ? typed + c : typed.substring(0, change.start()) + change.value();
        }
        if (!typed.equals(expected) || !RuneFont.expand(raw).equals(expected)) throw new AssertionError("Inline text");
        if (!RuneFont.expand("А &${тест").equals("А &${тест")) throw new AssertionError("Open marker");
        var pasted = RuneFont.insertion("&6&", 3, "${Ёж}");
        if (pasted == null || pasted.start() != 2 || !pasted.value().equals(inline.substring(6, 8)))
            throw new AssertionError("Split prefix");
        var original = Component.literal("Ёж");
        if (!RuneFont.apply(original).getStyle().getFont().equals(RuneFont.ID) || !original.getStyle().isEmpty())
            throw new AssertionError("Component style");
    }
}
