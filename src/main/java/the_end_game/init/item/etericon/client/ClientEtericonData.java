package the_end_game.init.item.etericon.client;

import the_end_game.init.item.etericon.book.BookCatalog;
import the_end_game.init.item.etericon.book.BookProgress;

public final class ClientEtericonData {
    private static BookCatalog catalog = BookCatalog.empty();
    private static BookProgress progress = new BookProgress();
    private static String version = "";
    private static boolean devMode;
    private static boolean editorMode;

    public static BookCatalog catalog() { return catalog; }
    public static BookProgress progress() { return progress; }
    public static String version() { return version; }
    public static boolean devMode() { return devMode; }
    public static boolean editorMode() { return editorMode; }

    public static void set(String versionValue, BookCatalog value, BookProgress progressValue) {
        version = versionValue;
        catalog = value;
        progress = progressValue;
    }

    public static void setCatalog(String versionValue, BookCatalog value) {
        version = versionValue;
        catalog = value;
    }

    public static void setProgress(BookProgress value) { progress = value; }
    public static void setDevMode(boolean value) { devMode = value; }
    public static void setEditorMode(boolean value) { editorMode = value; }
}
