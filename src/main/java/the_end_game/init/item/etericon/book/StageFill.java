package the_end_game.init.item.etericon.book;

import java.util.Locale;

public enum StageFill {
    BOTTOM_UP, TOP_DOWN, LEFT_RIGHT, RIGHT_LEFT,
    SHARDS, LINES, DIAGONAL, CLOCKWISE, SPIRAL, CHECKERBOARD, SPARKS;

    public String id() { return name().toLowerCase(Locale.ROOT); }

    public static StageFill byName(String name) {
        for (var fill : values()) if (fill.id().equals(name)) return fill;
        return BOTTOM_UP;
    }
}
