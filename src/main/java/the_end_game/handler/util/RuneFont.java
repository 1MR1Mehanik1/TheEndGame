package the_end_game.handler.util;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import the_end_game.Main;

public final class RuneFont {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(Main.MOD_ID, "runes");
    private static final String LETTERS = "АБВГДЕЁЖЗИЙКЛМНОПРСТУФХЦЧШЩЪЫЬЭЮЯ";
    private static final String LATIN_RUNES = "АБЦДЕФЫЧЯЖКЛМНОПЁРСТЭВШХУЗ";
    private static final int FIRST = 0xE710;
    private static final String PREFIX = "&$";

    private RuneFont() {}

    public static MutableComponent apply(Component text) {
        return text.copy().withStyle(style -> style.withFont(ID));
    }

    public static MutableComponent text(String text) {
        return apply(Component.literal(text));
    }

    private static char glyph(char letter) {
        char upper = Character.toUpperCase(letter);
        if (upper >= 'A' && upper <= 'Z') upper = LATIN_RUNES.charAt(upper - 'A');
        int index = LETTERS.indexOf(upper);
        return index < 0 ? letter : (char) (FIRST + index);
    }

    public static String expand(String text) {
        if (!text.contains(PREFIX)) return text;
        StringBuilder result = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) {
            char current = text.charAt(i);
            int symbol = i + PREFIX.length();
            if (symbol < text.length() && text.startsWith(PREFIX, i)) {
                char next = text.charAt(symbol);
                if (next == '{') {
                    int end = text.indexOf('}', symbol + 1);
                    if (end < 0) return result.append(text, i, text.length()).toString();
                    for (int p = symbol + 1; p < end; p++) result.append(glyph(text.charAt(p)));
                    i = end;
                    continue;
                }
                char rune = glyph(next);
                if (rune != next) {
                    result.append(rune);
                    i = symbol;
                    continue;
                }
            }
            result.append(current);
        }
        return result.toString();
    }

    public record Insertion(int start, String value) {}

    public static Insertion insertion(String text, int cursor, String added) {
        if (added.isEmpty() || cursor < 0 || cursor > text.length()) return null;
        int start = cursor;
        if (text.startsWith(PREFIX, cursor - PREFIX.length())) start -= PREFIX.length();
        else if (cursor > 0 && text.charAt(cursor - 1) == '&' && added.startsWith("$")) start--;
        if (added.indexOf('}') >= 0) {
            int open = text.lastIndexOf(PREFIX + "{", cursor - PREFIX.length() - 1);
            if (open > text.lastIndexOf('}', cursor - 1)) start = open;
        }
        if (start == cursor && !added.contains(PREFIX)) return null;
        String source = text.substring(start, cursor) + added;
        String converted = expand(source);
        return converted.equals(source) ? null : new Insertion(start, converted);
    }
}
