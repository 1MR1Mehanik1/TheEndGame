package the_end_game.init.item.etericon.client.editor;

import net.minecraft.client.gui.GuiGraphics;

final class EditorTheme {
    static final int PANEL = 0xFF25272D;
    static final int BORDER = 0xFF656974;
    static final int FIELD = 0xFF121419;
    static final int TEXT = 0xFFF4F4F4;
    static final int TEXT_DIM = 0xFFB2B7C3;
    static final int DANGER = 0xFFFF8484;
    static final int HOVER = 0xFF414D64;
    static final int CHECK = 0xFF91DF77;
    static final int ACCENT = 0xFFFFDF75;
    static final int TOOLTIP = 0xFA111217;

    private EditorTheme() {}

    static void panel(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x + 2, y + 2, x + w + 2, y + h + 2, 0x69000000);
        g.fill(x, y, x + w, y + h, FIELD);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, PANEL);
        g.fill(x + 1, y + 1, x + w - 1, y + 2, BORDER);
        g.fill(x + 1, y + 2, x + 2, y + h - 1, 0xFF484B54);
    }

    static void button(GuiGraphics g, int x, int y, int w, int h, boolean hover, boolean active) {
        g.fill(x, y, x + w, y + h, hover ? 0xFFECF1FF : FIELD);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, hover ? 0xFF556786 : active ? HOVER : 0xFF41444C);
        g.fill(x + 1, y + 1, x + w - 1, y + 2, hover ? 0xFF889CC0 : BORDER);
        g.fill(x + 1, y + h - 2, x + w - 1, y + h - 1, active ? ACCENT : 0xFF2A2C33);
    }

    static void highlight(GuiGraphics g, int x, int y, int w, int h, boolean danger) {
        g.fill(x, y, x + w, y + h, danger ? 0xFF573236 : HOVER);
        g.fill(x, y, x + 1, y + h, danger ? DANGER : ACCENT);
    }

    static void icon(GuiGraphics g, String action, int x, int y, int color) {
        long bits = switch (action) {
            case "research", "larger" -> 0x0808087F080808L;
            case "smaller", "drop_child", "drop_parent" -> 0x0000007F000000L;
            case "copy", "copy_group", "copy_id" -> 0x3E223B29290F00L;
            case "resize" -> 0x07030509102040L;
            case "rotate", "reverse", "angle" -> 0x1C2241490F0204L;
            case "transfer", "front", "chapter_prev", "align_x" -> 0x081C2A49080808L;
            case "back", "chapter_next", "align_y" -> 0x080808492A1C08L;
            case "chapter", "chapter_group", "chapter_new" -> 0x36494949494936L;
            case "home" -> 0x081C2A49222A2EL;
            case "focus" -> 0x081C2A7F2A1C08L;
            case "progress", "validate", "complete", "complete_all", "complete_chapter" -> 0x00010244281000L;
            case "export" -> 0x08082A1C08417FL;
            case "paste", "paste_free" -> 0x1C774155415D7FL;
            case "text", "chapter_text" -> 0x7F49080808081CL;
            case "quick_icon", "replace_icon", "object", "background", "chapter_icon", "style" -> 0x7F41454953657FL;
            case "quick_shape", "quick_fill", "quick_visibility", "settings" -> 0x2A1C7741771C2AL;
            case "move" -> 0x081C2A7F2A1C08L;
            case "delete", "chapter_delete", "confirm_chapter", "delete_group", "remove", "confirm_delete" -> 0x1C7F222A2A221CL;
            case "deselect", "clear", "cancel_delete" -> 0x41221408142241L;
            default -> 0x1C141C083E2222L;
        };
        for (int row = 0; row < 7; row++) {
            int mask = (int) (bits >> (48 - row * 8));
            for (int col = 0; col < 7; col++) {
                if ((mask & (64 >> col)) != 0) g.fill(x + col, y + row, x + col + 1, y + row + 1, color);
            }
        }
    }
}
