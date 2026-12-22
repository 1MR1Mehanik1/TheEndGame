package the_end_game.init.item.etericon.client.render;

import the_end_game.init.item.etericon.book.BookIcon;

public final class EtericonLayout {
    public static final int STATIC_TAB_WIDTH = 14;
    public static final int STATIC_TAB_HEIGHT = 32;
    public static final int STATIC_TAB_TOP_INSET_X = 38;
    public static final int STATIC_TAB_TOP_INSET_Y = 16;
    public static final int STATIC_TAB_BOTTOM_INSET_X = 38;
    public static final int STATIC_TAB_BOTTOM_INSET_Y = 18;

    public static final int SEARCH_WIDTH = 102;
    public static final int SEARCH_HEIGHT = 18;
    public static final int SEARCH_Y = 6;

    public static final int SPECIAL_PAGE_WIDTH = 172;
    public static final int SPECIAL_PAGE_HEIGHT = 215;
    public static final int SPECIAL_PAGE_Y = Math.floorDiv(EtericonAtlas.BOOK_HEIGHT - SPECIAL_PAGE_HEIGHT, 2);
    public static final int SPECIAL_PAGE_BACK_INSET = -2;

    public static final int NODE_ICON_MAX = BookIcon.NODE_ICON_MAX;
    public static final int BOOKMARK_ICON_MAX = 14;

    public static final float TARGET_GUI_SCALE = 4.0F;
    public static final int SCENE_TOP_OVERHANG = 20;
    public static final int SCENE_BOTTOM_OVERHANG = 20;
    public static final int SCENE_HEIGHT = 180 + SCENE_TOP_OVERHANG + SCENE_BOTTOM_OVERHANG;
}
