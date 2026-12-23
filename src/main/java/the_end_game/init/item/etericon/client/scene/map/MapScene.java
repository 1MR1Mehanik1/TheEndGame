package the_end_game.init.item.etericon.client.scene.map;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import the_end_game.init.item.etericon.book.BookCatalog;
import the_end_game.init.item.etericon.book.BookChapter;
import the_end_game.init.item.etericon.book.ChapterLayout.Decoration;
import the_end_game.init.item.etericon.book.BookEntry;
import the_end_game.init.item.etericon.book.EntryVisibility;
import the_end_game.init.item.etericon.book.BookIcon;
import the_end_game.init.item.etericon.client.render.ItemIconRenderer;
import the_end_game.init.item.etericon.book.BookProgress;
import the_end_game.init.item.etericon.client.ClientEtericonData;
import the_end_game.init.item.etericon.client.editor.EntrySelection;
import the_end_game.init.item.etericon.client.EtericonScreen;
import the_end_game.init.item.etericon.client.render.EtericonAtlas;
import the_end_game.init.item.etericon.client.render.EtericonLayout;
import the_end_game.init.item.etericon.client.scene.map.render.CurveRenderer;
import the_end_game.init.item.etericon.client.scene.map.render.EntryItemRenderer;
import the_end_game.init.item.etericon.client.scene.map.render.EntryNodeLayer;
import the_end_game.init.item.etericon.client.scene.map.render.MapRenderLayers;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class MapScene {
    private final EntrySelection selection = new EntrySelection(this);
    public EntrySelection selection() { return selection; }
    private static final float SEARCH_TEXT_SCALE = 0.6F;
    private static final int SEARCH_TEXT_INSET = 14;
    private static final int SEARCH_TEXT_RIGHT_PADDING = 8;
    private static final int MAP_PAPER_Y = 0;
    private static final int MAP_VIEW_OFFSET_X = 14;
    private static final int MAP_VIEW_Y = 10;
    private static final int MAP_VIEW_WIDTH = 244;
    private static final int MAP_VIEW_HEIGHT = 158;

    private final EtericonScreen screen;
    private final EntryNodeLayer entryNodeLayer;
    private double panX;
    private double panY;
    private static final double MIN_ZOOM = 0.6;
    private static final double EDITOR_MIN_ZOOM = 0.25;
    private double zoom = 1.0;
    private boolean dragging;
    private double dragX;
    private double dragY;
    private int mapStripWidth = 58;
    private int mapPaperX = 58;
    private int mapPaperRight = 330;
    private int mapSceneWidth = 420;
    private int mapViewX = 68;
    private String layoutVersion = "";
    private boolean layoutReady;
    private List<List<BookmarkPlacement>> cachedBookmarkPages = List.of();
    private int bookmarkPage;
    private boolean bookmarkPageInitialized;
    private boolean searchOpen;
    private boolean searchFocused;
    private String searchQuery = "";
    private int searchCursor;
    private int searchAnchor;
    private int searchScroll;
    private int searchSelected;
    private boolean searchSelectionActive;

    public MapScene(EtericonScreen screen) {
        this.screen = screen;
        this.entryNodeLayer = new EntryNodeLayer(screen, this);
    }

    public int mapPaperX() { return this.mapPaperX; }
    public int mapPaperRight() { return this.mapPaperRight; }
    public int mapSceneWidth() { return this.mapSceneWidth; }
    public int mapViewX() { return this.mapViewX; }
    public int mapViewY() { return MAP_VIEW_Y; }
    public int mapViewWidth() { return MAP_VIEW_WIDTH; }
    public int mapViewHeight() { return MAP_VIEW_HEIGHT; }
    public double panX() { return this.panX; }
    public double panY() { return this.panY; }
    public double zoom() { return this.zoom; }
    public int bookmarkPage() { return this.bookmarkPage; }
    public boolean bookmarkPageInitialized() { return this.bookmarkPageInitialized; }
    public void setBookmarkPage(int value) { this.bookmarkPage = value; }
    public void setBookmarkPageInitialized(boolean value) { this.bookmarkPageInitialized = value; }
    public boolean searchOpen() { return this.searchOpen; }
    public boolean searchFocused() { return this.searchFocused; }
    public String searchQuery() { return this.searchQuery; }
    public int searchCursor() { return this.searchCursor; }
    public int searchSelected() { return this.searchSelected; }
    public boolean searchSelectionActive() { return this.searchSelectionActive; }

    public void resetView() {
        this.panX = 0.0;
        this.panY = 0.0;
        this.zoom = 1.0;
        this.bookmarkPageInitialized = false;
    }

    public void centerOn(BookEntry entry) {
        if (entry == null || !entry.chapter().equals(screen.chapterId())) return;
        panX = -entry.x() * zoom;
        panY = -entry.y() * zoom;
    }

    public void setView(double panX, double panY, double zoom, int bookmarkPage) {
        this.panX = panX;
        this.panY = panY;
        this.zoom = limitZoom(zoom);
        this.bookmarkPage = bookmarkPage;
    }

    public void startDrag(double mouseX, double mouseY) {
        this.dragging = true;
        this.dragX = mouseX;
        this.dragY = mouseY;
    }

    public void stopDrag() { this.dragging = false; }

    public boolean isDragging() { return this.dragging; }

    public void drag(double mouseX, double mouseY, float sceneScale) {
        if (!this.dragging) { return; }
        panX = moveAxis(panX, (mouseX - dragX) / sceneScale, 200);
        panY = moveAxis(panY, (mouseY - dragY) / sceneScale, 160);
        this.dragX = mouseX;
        this.dragY = mouseY;
    }

    private static double moveAxis(double offset, double delta, double limit) {
        return Math.clamp(offset + delta, Math.min(-limit, offset), Math.max(limit, offset));
    }

    private double limitZoom(double value) {
        return Math.clamp(value, screen.editorModeEnabled() ? EDITOR_MIN_ZOOM : MIN_ZOOM, 2.5);
    }

    public void scrollZoom(double mouseX, double mouseY, double scrollY) {
        if (scrollY == 0.0) return;
        zoomAt(mouseX, mouseY, limitZoom(zoom * (scrollY > 0 ? 1.15 : 1 / 1.15)));
    }

    private void zoomAt(double mouseX, double mouseY, double next) {
        if (next == zoom) return;
        double ratio = next / zoom;
        panX += (mouseX - mapPaperX - 136 - panX) * (1 - ratio);
        panY += (mouseY - MAP_PAPER_Y - 90 - panY) * (1 - ratio);
        zoom = next;
    }

    public void ensureLayout() {
        String version = ClientEtericonData.version();
        if (this.layoutReady && version.equals(this.layoutVersion)) { return; }
        this.layoutVersion = version;
        this.layoutReady = true;
        int stripWidth = 58;
        List<BookChapter> chapters = ClientEtericonData.catalog().sortedChapters();
        for (BookChapter chapter : chapters) {
            stripWidth = Math.max(stripWidth, EtericonAtlas.bookmarkWidth(chapter) + BookmarkLayout.DEFAULT.stripMargin());
        }
        this.mapStripWidth = stripWidth;
        this.mapPaperX = stripWidth;
        this.mapPaperRight = this.mapPaperX + EtericonAtlas.BOOK_WIDTH;
        this.mapSceneWidth = stripWidth * 2 + EtericonAtlas.BOOK_WIDTH;
        this.mapViewX = this.mapPaperX + MAP_VIEW_OFFSET_X;
        this.cachedBookmarkPages = this.buildBookmarkPages(chapters);
    }

    private List<List<BookmarkPlacement>> bookmarkPages() {
        this.ensureLayout();
        return this.cachedBookmarkPages;
    }

    public void draw(GuiGraphics graphics) {
        BookCatalog catalog = ClientEtericonData.catalog();
        BookChapter chapter = this.screen.chapterId() == null ? null : catalog.chapter(this.screen.chapterId());
        if (chapter == null || !screen.editorModeEnabled() && !chapter.isUnlocked(catalog, ClientEtericonData.progress())) {
            chapter = this.screen.firstUnlockedChapter();
            this.screen.setChapterId(chapter == null ? null : chapter.id());
        }
        List<List<BookmarkPlacement>> pages = this.bookmarkPages();
        if (!this.bookmarkPageInitialized) {
            this.bookmarkPage = this.pageForBookmark(pages, this.screen.chapterId());
            this.bookmarkPageInitialized = true;
        }
        this.bookmarkPage = Math.max(0, Math.min(Math.max(0, pages.size() - 1), this.bookmarkPage));
        List<BookmarkPlacement> placements = pages.isEmpty() ? List.of() : pages.get(this.bookmarkPage);
        MapRenderLayers.draw(this, graphics, chapter, placements, pages.size());
    }

    public void drawCover(GuiGraphics graphics) {
        EtericonAtlas.drawCoverFrame(graphics, this.mapPaperX, MAP_PAPER_Y);
    }

    public void drawField(GuiGraphics graphics, BookChapter chapter) {
        if (chapter == null) {
            this.screen.drawCentered(graphics, Component.translatable("gui.the_end_game.etericon.no_chapters"), this.mapPaperX + 126, MAP_PAPER_Y + 82, 0.7F, 0xFF7A5A3A);
            return;
        }
        BookCatalog catalog = ClientEtericonData.catalog();
        BookProgress progress = ClientEtericonData.progress();
        boolean editorMode = this.screen.editorModeEnabled();
        if (!editorMode && zoom < MIN_ZOOM) zoomAt(mapPaperX + 136, MAP_PAPER_Y + 90, MIN_ZOOM);
        boolean searchActive = this.searchOpen && !this.searchQuery.isBlank();
        List<BookEntry> entries = new ArrayList<>();
        for (BookEntry candidate : catalog.entriesFor(chapter.id())) {
            if (editorMode || candidate.isVisible(progress, catalog)) { entries.add(candidate); }
        }
        EtericonAtlas.drawMap(graphics, this.mapPaperX, MAP_PAPER_Y);
        if (entries.isEmpty() && chapter.layout().objects().isEmpty() && !editorMode && !searchActive) {
            this.screen.drawCentered(graphics, Component.translatable("gui.the_end_game.etericon.empty_map"), this.mapPaperX + 126, MAP_PAPER_Y + 82, 0.7F, 0xFF7A5A3A);
        }
        this.screen.enableScissor(graphics, this.mapViewX, MAP_VIEW_Y, MAP_VIEW_WIDTH, MAP_VIEW_HEIGHT);
        selection.sync(chapter.id(), editorMode);
        graphics.pose().pushPose();
        graphics.pose().translate(panX - Math.round(panX), panY - Math.round(panY), 0);
        var layout = chapter.layout();
        if (layout.background() != null) {
            EtericonAtlas.drawIcon(graphics, layout.background(),
                    (int) mapX(MAP_VIEW_OFFSET_X - 136), (int) mapY(MAP_VIEW_Y - MAP_PAPER_Y - 90),
                    (int) Math.round(MAP_VIEW_WIDTH * zoom), (int) Math.round(MAP_VIEW_HEIGHT * zoom));
        }
        for (var original : layout.objects()) {
            var object = screen.transformEditor().preview(original);
            int size = Math.max(1, (int) Math.round(object.size() * zoom));
            int left = (int) selection.x(object) - size / 2;
            int top = (int) selection.y(object) - size / 2;
            if (left + size < mapViewX || top + size < MAP_VIEW_Y || left > mapViewX + MAP_VIEW_WIDTH || top > MAP_VIEW_Y + MAP_VIEW_HEIGHT) continue;
            if (editorMode && selection.highlighted(object)) screen.drawBorder(graphics, left - 2, top - 2, size + 4, size + 4, 0xFF178CA3);
            var linked = object.link() == null ? null : catalog.entry(object.link());
            if (object.link() != null && !editorMode && (linked == null || !linked.isVisible(progress, catalog))) continue;
            var icon = linked == null ? object.icon() : linked.icon();
            graphics.pose().pushPose();
            if (object.rotation() != 0) {
                graphics.pose().rotateAround(com.mojang.math.Axis.ZP.rotationDegrees(object.rotation()),
                        left + size / 2F, top + size / 2F, 0);
            }
            if (icon instanceof BookIcon.ItemIcon item) {
                graphics.pose().pushPose();
                graphics.pose().translate(0, 0, 0.6F);
                graphics.pose().scale(1, 1, 0.5F / size);
                ItemIconRenderer.drawModel(graphics, item.stack(), left + size / 2F, top + size / 2F, size, size, 0);
                graphics.pose().popPose();
            } else {
                EtericonAtlas.drawFittedIcon(graphics, icon, left, top, size);
            }
            graphics.pose().popPose();
            if (linked != null) {
                screen.drawScaledText(graphics, Component.literal("↗"), left + size - 5, top + size - 5, 0.6F, 0xFFFFDD76, true);
                if (!screen.editorMenuOpen() && !isOverlayHovered() && inMapView(screen.sceneMouseX(), screen.sceneMouseY())
                        && screen.isInside(screen.sceneMouseX(), screen.sceneMouseY(), left, top, size, size)) {
                    screen.setHoveredEntry(linked);
                    screen.addClickable(left, top, size, size, () -> {
                        screen.openChapter(linked.chapter());
                        centerOn(linked);
                    });
                }
            }
        }
        MapRenderLayers.drawContent(this, graphics, chapter, entries, progress, searchActive, editorMode);
        graphics.pose().popPose();
        if (editorMode) selection.draw(graphics, screen);
        this.screen.disableScissor(graphics);
    }

    public void drawConnections(GuiGraphics graphics, BookChapter chapter, BookProgress progress, boolean searchActive, boolean editorMode) {
        BookCatalog catalog = ClientEtericonData.catalog();
        BookEntry hovered = editorMode && !this.screen.editorMenuOpen() && !isOverlayHovered()
                ? entryAt(this.screen.sceneMouseX(), this.screen.sceneMouseY()) : null;
        for (BookEntry entry : catalog.entriesFor(chapter.id())) {
            int box = nodeBoxSize(entry);
            boolean hint = !editorMode && !entry.isVisible(progress, catalog);
            if (hint && (searchActive || entry.visibility() != EntryVisibility.HIDDEN_WITH_LINE)) continue;
            for (ResourceLocation required : entry.requires()) {
                BookEntry parent = catalog.entry(required);
                if (parent == null || !parent.chapter().equals(chapter.id())) { continue; }
                if (!editorMode && !parent.isVisible(progress, catalog)) { continue; }
                if (searchActive && (!this.matchesSearch(parent) || !this.matchesSearch(entry))) { continue; }
                var line = entry.appearance().line(required);
                if (line.hidden()) continue;
                int parentBox = nodeBoxSize(parent);
                double x1 = (int) selection.x(parent) + (parentBox % 2) * 0.5;
                double y1 = (int) selection.y(parent) + (parentBox % 2) * 0.5;
                double x2 = (int) selection.x(entry) + (box % 2) * 0.5;
                double y2 = (int) selection.y(entry) + (box % 2) * 0.5;
                long seed = ((long) parent.id().hashCode() << 32) | Integer.toUnsignedLong(entry.id().hashCode());
                CurveRenderer.draw(graphics, x1, y1, x2, y2, Math.min(box, parentBox), this.zoom, seed, line.curve(),
                        progress.stateOf(parent), progress.stateOf(entry), parent == hovered || entry == hovered, hint);
            }
        }
    }

    public void drawNodes(GuiGraphics graphics, EntryItemRenderer items, List<BookEntry> entries, BookProgress progress, boolean searchActive, boolean editorMode) {
        this.entryNodeLayer.draw(graphics, items, entries, progress, searchActive, editorMode, this::matchesSearch);
    }

    public void drawControls(GuiGraphics graphics, int pageCount) {
        this.drawBookmarkPageArrows(graphics, pageCount);
        if (this.searchOpen && !this.screen.overlayBase()) { this.drawSearchBar(graphics); }
    }

    private boolean isOverlayHovered() {
        return this.screen.overlayBase() || this.isSearchHovered() || this.isStaticTabsHovered();
    }

    public boolean overlayHovered() { return this.isOverlayHovered(); }

    private boolean isSearchHovered() {
        if (!this.searchOpen) { return false; }
        int searchX = this.mapPaperX + (EtericonScreen.MAP_PAPER_WIDTH - EtericonLayout.SEARCH_WIDTH) / 2;
        if (this.screen.isInside(this.screen.sceneMouseX(), this.screen.sceneMouseY(), searchX, EtericonLayout.SEARCH_Y, EtericonLayout.SEARCH_WIDTH, EtericonLayout.SEARCH_HEIGHT)) {
            return true;
        }
        if (!this.searchFocused || this.searchQuery.isBlank()) { return false; }
        int visible = Math.min(5, this.searchResults().size());
        if (visible <= 0) { return false; }
        int listWidth = 140;
        int listX = searchX + (EtericonLayout.SEARCH_WIDTH - listWidth) / 2;
        int listY = EtericonLayout.SEARCH_Y + EtericonLayout.SEARCH_HEIGHT + 2;
        int listHeight = visible * 11 + 2;
        return this.screen.isInside(this.screen.sceneMouseX(), this.screen.sceneMouseY(), listX, listY, listWidth, listHeight);
    }

    private boolean isStaticTabsHovered() {
        int topX = this.mapPaperX + EtericonLayout.STATIC_TAB_TOP_INSET_X;
        int topY = -EtericonLayout.STATIC_TAB_HEIGHT + EtericonLayout.STATIC_TAB_TOP_INSET_Y;
        int topHeight = EtericonLayout.STATIC_TAB_HEIGHT - EtericonLayout.STATIC_TAB_TOP_INSET_Y;
        int bottomX = this.mapPaperRight - EtericonLayout.STATIC_TAB_WIDTH - EtericonLayout.STATIC_TAB_BOTTOM_INSET_X;
        int bottomY = EtericonAtlas.BOOK_HEIGHT;
        int bottomHeight = EtericonLayout.STATIC_TAB_HEIGHT - EtericonLayout.STATIC_TAB_BOTTOM_INSET_Y;
        return this.screen.isInside(this.screen.sceneMouseX(), this.screen.sceneMouseY(), topX, topY, EtericonLayout.STATIC_TAB_WIDTH, topHeight)
                || this.screen.isInside(this.screen.sceneMouseX(), this.screen.sceneMouseY(), bottomX, bottomY, EtericonLayout.STATIC_TAB_WIDTH, bottomHeight);
    }

    private boolean matchesSearch(BookEntry entry) {
        if (!this.searchOpen || this.searchQuery.isBlank()) { return true; }
        String query = this.searchQuery.toLowerCase(Locale.ROOT);
        return entry.title().getString().toLowerCase(Locale.ROOT).contains(query) || entry.id().toString().toLowerCase(Locale.ROOT).contains(query);
    }

    public void toggleSearch() {
        this.searchOpen = !this.searchOpen;
        this.searchFocused = false;
        this.searchCursor = 0;
        this.searchAnchor = 0;
        this.searchScroll = 0;
        this.searchSelected = 0;
        this.searchSelectionActive = false;
        if (!this.searchOpen) { this.searchQuery = ""; }
    }

    public void closeSearch() {
        this.searchOpen = false;
        this.searchFocused = false;
        this.searchQuery = "";
        this.searchCursor = 0;
        this.searchAnchor = 0;
        this.searchScroll = 0;
        this.searchSelected = 0;
        this.searchSelectionActive = false;
    }

    public void focusSearch() {
        this.searchFocused = true;
        this.searchCursor = this.searchQuery.length();
        this.searchAnchor = this.searchCursor;
    }

    public void unfocusSearch() { this.searchFocused = false; }

    public boolean keyPressed(int keyCode, int modifiers) {
        if (!this.searchOpen) { return false; }
        if (keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE) { this.closeSearch(); return true; }
        if (keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_ENTER) {
            if (this.searchFocused) { this.openSearchResult(); }
            return true;
        }
        if (!this.searchFocused) { return false; }
        boolean shift = (modifiers & org.lwjgl.glfw.GLFW.GLFW_MOD_SHIFT) != 0;
        boolean control = (modifiers & org.lwjgl.glfw.GLFW.GLFW_MOD_CONTROL) != 0;
        if (control && keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_A) {
            this.searchAnchor = 0;
            this.searchCursor = this.searchQuery.length();
            return true;
        }
        if (keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_BACKSPACE) {
            if (this.hasTextSelection()) {
                this.deleteTextSelection();
            } else if (this.searchCursor > 0) {
                int cursor = this.clampCursor(this.searchCursor);
                this.searchQuery = this.searchQuery.substring(0, cursor - 1) + this.searchQuery.substring(cursor);
                this.searchCursor = cursor - 1;
                this.searchAnchor = this.searchCursor;
            }
            this.searchSelected = 0;
            this.searchSelectionActive = false;
            return true;
        }
        if (keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_DELETE) {
            if (this.hasTextSelection()) {
                this.deleteTextSelection();
            } else {
                int cursor = this.clampCursor(this.searchCursor);
                if (cursor < this.searchQuery.length()) {
                    this.searchQuery = this.searchQuery.substring(0, cursor) + this.searchQuery.substring(cursor + 1);
                }
            }
            this.searchSelected = 0;
            this.searchSelectionActive = false;
            return true;
        }
        if (keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_UP) {
            this.searchSelected = Math.max(0, this.searchSelected - 1);
            this.searchSelectionActive = true;
            return true;
        }
        if (keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_DOWN) {
            int count = Math.min(5, this.searchResults().size());
            this.searchSelected = Math.min(Math.max(0, count - 1), this.searchSelected + 1);
            this.searchSelectionActive = true;
            return true;
        }
        if (keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_LEFT) {
            int cursor = this.clampCursor(this.searchCursor);
            this.searchCursor = control ? this.previousWord(cursor) : Math.max(0, cursor - 1);
            if (!shift) { this.searchAnchor = this.searchCursor; }
            return true;
        }
        if (keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_RIGHT) {
            int cursor = this.clampCursor(this.searchCursor);
            this.searchCursor = control ? this.nextWord(cursor) : Math.min(this.searchQuery.length(), cursor + 1);
            if (!shift) { this.searchAnchor = this.searchCursor; }
            return true;
        }
        if (keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_HOME) {
            this.searchCursor = 0;
            this.searchAnchor = 0;
            return true;
        }
        if (keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_END) {
            this.searchCursor = this.searchQuery.length();
            this.searchAnchor = this.searchCursor;
            return true;
        }
        return false;
    }

    public boolean charTyped(char codePoint) {
        if (!this.searchOpen || !this.searchFocused || Character.isISOControl(codePoint)) { return false; }
        if (this.hasTextSelection()) { this.deleteTextSelection(); }
        if (this.searchQuery.length() >= 120) { return true; }
        int cursor = this.clampCursor(this.searchCursor);
        this.searchQuery = this.searchQuery.substring(0, cursor) + codePoint + this.searchQuery.substring(cursor);
        this.searchCursor = cursor + 1;
        this.searchAnchor = this.searchCursor;
        this.searchSelected = 0;
        this.searchSelectionActive = false;
        return true;
    }

    private int clampCursor(int value) { return Math.max(0, Math.min(this.searchQuery.length(), value)); }

    private int selectionStart() { return Math.min(this.clampCursor(this.searchAnchor), this.clampCursor(this.searchCursor)); }

    private int selectionEnd() { return Math.max(this.clampCursor(this.searchAnchor), this.clampCursor(this.searchCursor)); }

    private boolean hasTextSelection() { return this.selectionStart() != this.selectionEnd(); }

    private void deleteTextSelection() {
        int start = this.selectionStart();
        int end = this.selectionEnd();
        if (start == end) { return; }
        this.searchQuery = this.searchQuery.substring(0, start) + this.searchQuery.substring(end);
        this.searchCursor = start;
        this.searchAnchor = start;
    }

    private int textPixelWidth(String text) { return (int) (this.screen.font().width(text) * SEARCH_TEXT_SCALE); }

    private int previousWord(int from) {
        int cursor = from;
        while (cursor > 0 && !isWordCharacter(this.searchQuery.charAt(cursor - 1))) { cursor--; }
        while (cursor > 0 && isWordCharacter(this.searchQuery.charAt(cursor - 1))) { cursor--; }
        return cursor;
    }

    private int nextWord(int from) {
        int cursor = from;
        while (cursor < this.searchQuery.length() && isWordCharacter(this.searchQuery.charAt(cursor))) { cursor++; }
        while (cursor < this.searchQuery.length() && !isWordCharacter(this.searchQuery.charAt(cursor))) { cursor++; }
        return cursor;
    }

    private boolean isWordCharacter(char value) { return Character.isLetterOrDigit(value) || value == '_'; }

    private void updateSearchScroll(int viewWidth) {
        int cursor = this.clampCursor(this.searchCursor);
        int cursorWidth = this.textPixelWidth(this.searchQuery.substring(0, cursor));
        int totalWidth = this.textPixelWidth(this.searchQuery);
        if (cursorWidth - this.searchScroll > viewWidth) { this.searchScroll = cursorWidth - viewWidth; }
        if (cursorWidth - this.searchScroll < 0) { this.searchScroll = cursorWidth; }
        this.searchScroll = Math.max(0, Math.min(Math.max(0, totalWidth - viewWidth), this.searchScroll));
    }

    public void navigateBookmark(int direction) {
        BookCatalog catalog = ClientEtericonData.catalog();
        List<List<BookmarkPlacement>> pages = this.bookmarkPages();
        if (pages.isEmpty()) { return; }
        this.bookmarkPage = Math.max(0, Math.min(pages.size() - 1, this.bookmarkPage));
        List<BookmarkPlacement> placements = pages.get(this.bookmarkPage);
        if (placements.isEmpty()) { return; }
        int current = -1;
        for (int index = 0; index < placements.size(); index++) {
            if (placements.get(index).chapter.id().equals(this.screen.chapterId())) { current = index; break; }
        }
        if (current < 0) { current = 0; }
        BookProgress progress = ClientEtericonData.progress();
        int index = current;
        while (true) {
            index += direction;
            if (index < 0 || index >= placements.size()) { return; }
            BookChapter chapter = placements.get(index).chapter;
            if (chapter.isUnlocked(catalog, progress)) {
                this.screen.openChapter(chapter.id());
                return;
            }
        }
    }

    public void navigateBookmarkPage(int direction) {
        BookCatalog catalog = ClientEtericonData.catalog();
        List<List<BookmarkPlacement>> pages = this.bookmarkPages();
        if (pages.isEmpty()) { return; }
        int page = Math.max(0, Math.min(pages.size() - 1, this.bookmarkPage + direction));
        if (page == this.bookmarkPage) { return; }
        this.bookmarkPage = page;
        this.bookmarkPageInitialized = true;
        List<BookmarkPlacement> placements = pages.get(page);
        if (!placements.isEmpty()) {
            BookProgress progress = ClientEtericonData.progress();
            for (BookmarkPlacement placement : placements) {
                if (placement.chapter.isUnlocked(catalog, progress)) {
                    this.screen.openChapter(placement.chapter.id());
                    this.bookmarkPage = page;
                    this.bookmarkPageInitialized = true;
                    return;
                }
            }
        }
    }

    public void drawTopTabs(GuiGraphics graphics) {
        int topX = this.mapPaperX + EtericonLayout.STATIC_TAB_TOP_INSET_X;
        int topY = -EtericonLayout.STATIC_TAB_HEIGHT + EtericonLayout.STATIC_TAB_TOP_INSET_Y;
        int topVisibleHeight = EtericonLayout.STATIC_TAB_HEIGHT - EtericonLayout.STATIC_TAB_TOP_INSET_Y;
        boolean topHovered = !this.screen.overlayBase() && this.screen.isInside(this.screen.sceneMouseX(), this.screen.sceneMouseY(), topX, topY, EtericonLayout.STATIC_TAB_WIDTH, topVisibleHeight);
        this.screen.drawStaticTab(graphics, 1, topX, topY, true, topHovered);
        if (topHovered) { this.screen.setHoveredButtonTooltip(List.of(Component.translatable("gui.the_end_game.etericon.search"))); }
        this.screen.addClickable(topX, topY, EtericonLayout.STATIC_TAB_WIDTH, topVisibleHeight, this.screen::toggleSearch);
    }

    public void drawBottomTabs(GuiGraphics graphics) {
        int bottomX = this.mapPaperRight - EtericonLayout.STATIC_TAB_WIDTH - EtericonLayout.STATIC_TAB_BOTTOM_INSET_X;
        int bottomY = EtericonAtlas.BOOK_HEIGHT - EtericonLayout.STATIC_TAB_BOTTOM_INSET_Y;
        int bottomVisibleY = EtericonAtlas.BOOK_HEIGHT;
        int bottomVisibleHeight = EtericonLayout.STATIC_TAB_HEIGHT - EtericonLayout.STATIC_TAB_BOTTOM_INSET_Y;
        boolean bottomHovered = !this.screen.overlayBase() && this.screen.isInside(this.screen.sceneMouseX(), this.screen.sceneMouseY(), bottomX, bottomVisibleY, EtericonLayout.STATIC_TAB_WIDTH, bottomVisibleHeight);
        this.screen.drawStaticTab(graphics, 1, bottomX, bottomY, false, bottomHovered);
        if (this.screen.devModeEnabled()) {
            int devModeX = bottomX + EtericonLayout.STATIC_TAB_WIDTH + 2;
            boolean devModeHovered = !this.screen.overlayBase() && this.screen.isInside(this.screen.sceneMouseX(), this.screen.sceneMouseY(), devModeX, bottomVisibleY, EtericonLayout.STATIC_TAB_WIDTH, bottomVisibleHeight);
            this.screen.drawDevModeTab(graphics, devModeX, bottomY, devModeHovered);
            this.screen.addClickable(devModeX, bottomVisibleY, EtericonLayout.STATIC_TAB_WIDTH, bottomVisibleHeight, this.screen::openDevModeScene);
        }
        if (bottomHovered) { this.screen.setHoveredButtonTooltip(List.of(Component.translatable("gui.the_end_game.etericon.help"))); }
        this.screen.addClickable(bottomX, bottomVisibleY, EtericonLayout.STATIC_TAB_WIDTH, bottomVisibleHeight, this.screen::toggleSpecial);
    }

    private void drawSearchBar(GuiGraphics graphics) {
        graphics.pose().pushPose();
        graphics.pose().translate(0.0F, 0.0F, 150.0F);

        int x = this.mapPaperX + (EtericonScreen.MAP_PAPER_WIDTH - EtericonLayout.SEARCH_WIDTH) / 2;
        int y = EtericonLayout.SEARCH_Y;
        EtericonAtlas.drawSearchBar(graphics, x, y);
        int textX = x + SEARCH_TEXT_INSET;
        int textWidth = EtericonLayout.SEARCH_WIDTH - SEARCH_TEXT_INSET - SEARCH_TEXT_RIGHT_PADDING;
        this.updateSearchScroll(textWidth);
        this.screen.enableScissor(graphics, textX, y + 1, textWidth, EtericonLayout.SEARCH_HEIGHT - 2);
        if (this.searchQuery.isEmpty()) {
            this.screen.drawScaledText(graphics, Component.translatable("gui.the_end_game.etericon.search"), textX, y + 5, SEARCH_TEXT_SCALE, 0xFF7A6A5A, false);
        } else {
            if (this.hasTextSelection()) {
                int selectionX = textX + this.textPixelWidth(this.searchQuery.substring(0, this.selectionStart())) - this.searchScroll;
                int selectionEndX = textX + this.textPixelWidth(this.searchQuery.substring(0, this.selectionEnd())) - this.searchScroll;
                graphics.fill(selectionX, y + 3, selectionEndX, y + 12, 0x553B2A1A);
            }
            this.screen.drawScaledText(graphics, Component.literal(this.searchQuery), textX - this.searchScroll, y + 5, SEARCH_TEXT_SCALE, 0xFF2A1A0E, false);
        }
        this.drawSearchCaret(graphics, textX, y, textWidth);
        this.screen.disableScissor(graphics);
        this.screen.addClickable(x, y, EtericonLayout.SEARCH_WIDTH, EtericonLayout.SEARCH_HEIGHT, this::focusSearch);
        if (!this.searchQuery.isBlank() && this.searchFocused) { this.drawSearchResults(graphics, x, y); }
        graphics.pose().popPose();
    }

    private void drawSearchCaret(GuiGraphics graphics, int textX, int y, int textWidth) {
        if (!this.searchFocused) { return; }
        if ((System.currentTimeMillis() / 450L) % 2L != 0L) { return; }
        int cursor = this.clampCursor(this.searchCursor);
        int caretX = textX + this.textPixelWidth(this.searchQuery.substring(0, cursor)) - this.searchScroll;
        caretX = Math.max(textX, Math.min(textX + textWidth - 1, caretX));
        graphics.fill(caretX, y + 4, caretX + 1, y + 11, 0xFF2A1A0E);
    }
    private void drawSearchResults(GuiGraphics graphics, int searchX, int searchY) {
        List<BookEntry> results = this.searchResults();
        if (results.isEmpty()) { return; }
        this.searchSelected = Math.max(0, Math.min(this.searchSelected, results.size() - 1));
        int rowHeight = 11;
        int visible = Math.min(5, results.size());
        int listWidth = 140;
        int listX = searchX + (EtericonLayout.SEARCH_WIDTH - listWidth) / 2;
        int listY = searchY + EtericonLayout.SEARCH_HEIGHT + 2;
        int listHeight = visible * rowHeight + 2;
        graphics.fill(listX, listY, listX + listWidth, listY + listHeight, 0xE8F3E3D0);
        this.screen.drawBorder(graphics, listX, listY, listWidth, listHeight, 0xFF3B2A1A);
        for (int index = 0; index < visible; index++) {
            BookEntry entry = results.get(index);
            int rowY = listY + 1 + index * rowHeight;
            boolean hovered = this.screen.isInside(this.screen.sceneMouseX(), this.screen.sceneMouseY(), listX + 1, rowY, listWidth - 2, rowHeight);
            boolean selected = this.searchSelectionActive && index == this.searchSelected;
            if (selected || hovered) { graphics.fill(listX + 1, rowY, listX + listWidth - 1, rowY + rowHeight, 0x553B2A1A); }
            int textY = rowY + (rowHeight - Math.round(9.0F * 0.55F)) / 2;
            this.screen.enableScissor(graphics, listX + 2, rowY, listWidth - 4, rowHeight);
            this.screen.drawScaledText(graphics, entry.title(), listX + 4, textY, 0.55F, 0xFF2A1A0E, false);
            this.screen.disableScissor(graphics);
            int rowIndex = index;
            this.screen.addClickable(listX + 1, rowY, listWidth - 2, rowHeight, () -> {
                this.searchSelected = rowIndex;
                this.searchSelectionActive = true;
                this.openSearchResult();
            });
        }
        if (results.size() > visible) {
            this.screen.drawScaledText(graphics, Component.literal("+" + (results.size() - visible)), listX + listWidth - 18, listY + listHeight + 2, 0.45F, 0xFF5A4A3A, false);
        }
    }
    private List<BookEntry> searchResults() {
        List<BookEntry> results = new ArrayList<>();
        if (this.searchQuery.isBlank()) { return results; }
        BookCatalog catalog = ClientEtericonData.catalog();
        BookProgress progress = ClientEtericonData.progress();
        for (BookChapter chapter : catalog.sortedChapters()) {
            if (!chapter.isUnlocked(catalog, progress)) { continue; }
            for (BookEntry entry : catalog.entriesFor(chapter.id())) {
                if (entry.isVisible(progress, catalog) && this.matchesSearch(entry)) { results.add(entry); }
            }
        }
        return results;
    }
    private void openSearchResult() {
        List<BookEntry> results = this.searchResults();
        if (results.isEmpty()) { return; }
        this.searchSelected = Math.max(0, Math.min(this.searchSelected, results.size() - 1));
        BookEntry entry = results.get(this.searchSelected);
        this.screen.prepareSearchResult(entry.chapter());
        List<List<BookmarkPlacement>> pages = this.bookmarkPages();
        this.bookmarkPage = this.pageForBookmark(pages, entry.chapter());
        this.bookmarkPageInitialized = true;
        this.screen.requestEntry(entry.id());
    }

    public void drawBookmarks(GuiGraphics graphics, List<BookmarkPlacement> placements) {
        BookCatalog catalog = ClientEtericonData.catalog();
        BookProgress progress = ClientEtericonData.progress();
        for (BookmarkPlacement placement : placements) {
            int baseHitX = placement.right ? this.mapPaperRight : placement.x;
            int baseHitWidth = placement.right ? placement.x + placement.width - this.mapPaperRight : this.mapPaperX - placement.x;
            if (baseHitWidth <= 0) { continue; }
            boolean baseHovered = !this.screen.overlayBase() && this.screen.isInside(this.screen.sceneMouseX(), this.screen.sceneMouseY(), baseHitX, placement.y, baseHitWidth, placement.height);
            boolean active = placement.chapter.id().equals(this.screen.chapterId());
            boolean unlocked = screen.editorModeEnabled() || placement.chapter.isUnlocked(catalog, progress);
            int offset = baseHovered ? BookmarkLayout.DEFAULT.hoverOffset() : 0;
            if (active) { offset = Math.max(offset, BookmarkLayout.DEFAULT.hoverOffset() + 4); }
            int drawX = placement.x + (placement.right ? offset : -offset);
            if (!unlocked) { RenderSystem.setShaderColor(0.45F, 0.45F, 0.45F, 1.0F); }
            EtericonAtlas.drawBookmark(graphics, placement.chapter, baseHovered, !placement.right, drawX, placement.y);
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
            if (!this.isOverlayHovered() && this.isBookmarkBackgroundHovered(placement, drawX)) { this.screen.setHoveredChapter(placement.chapter); }
            if (!unlocked) { continue; }
            int hitX = placement.right ? this.mapPaperRight : drawX;
            int hitWidth = placement.right ? drawX + placement.width - this.mapPaperRight : this.mapPaperX - drawX;
            if (hitWidth > 0) { this.screen.addClickable(hitX, placement.y, hitWidth, placement.height, () -> this.screen.openChapter(placement.chapter.id())); }
        }
    }

    private boolean isBookmarkBackgroundHovered(BookmarkPlacement placement, int drawX) {
        BookChapter chapter = placement.chapter;
        boolean mirrored = !placement.right;
        int mirrorWidth = EtericonAtlas.normalBookmarkWidth(chapter);
        int bookmarkWidth = EtericonAtlas.bookmarkContentWidth(chapter);
        int bookmarkHeight = EtericonAtlas.bookmarkContentHeight(chapter);
        int bookmarkX = BookmarkLayout.DEFAULT.bookmarkX();
        if (mirrored) { bookmarkX = mirrorWidth - bookmarkX - bookmarkWidth; }
        int bookmarkAbsX = drawX + bookmarkX;
        int bookmarkAbsY = placement.y + BookmarkLayout.DEFAULT.bookmarkY();
        int visibleX;
        int visibleEnd;
        if (placement.right) {
            visibleX = Math.max(bookmarkAbsX, this.mapPaperRight);
            visibleEnd = bookmarkAbsX + bookmarkWidth;
        } else {
            visibleX = bookmarkAbsX;
            visibleEnd = Math.min(bookmarkAbsX + bookmarkWidth, this.mapPaperX);
        }
        return !(visibleEnd <= visibleX) && this.screen.isInside(this.screen.sceneMouseX(), this.screen.sceneMouseY(), visibleX, bookmarkAbsY, visibleEnd - visibleX, bookmarkHeight);
    }

    private List<List<BookmarkPlacement>> buildBookmarkPages(List<BookChapter> chapters) {
        List<List<BookmarkPlacement>> pages = new ArrayList<>();
        List<BookmarkPlacement> page = new ArrayList<>();
        boolean right = false;
        int y = BookmarkLayout.DEFAULT.bookmarkTop();
        for (BookChapter chapter : chapters) {
            int width = EtericonAtlas.bookmarkWidth(chapter);
            int height = EtericonAtlas.bookmarkHeight(chapter);
            while (true) {
                if (!right) {
                    if (y + height <= BookmarkLayout.DEFAULT.bookmarkBottom()) {
                        page.add(new BookmarkPlacement(chapter, false, this.mapPaperX + BookmarkLayout.DEFAULT.paperOverlap() - width, y, width, height));
                        y += height + BookmarkLayout.DEFAULT.bookmarkGap();
                        break;
                    }
                    right = true;
                    y = BookmarkLayout.DEFAULT.bookmarkTop();
                }
                if (y + height <= BookmarkLayout.DEFAULT.bookmarkBottom()) {
                    page.add(new BookmarkPlacement(chapter, true, this.mapPaperRight - BookmarkLayout.DEFAULT.paperOverlap(), y, width, height));
                    y += height + BookmarkLayout.DEFAULT.bookmarkGap();
                    break;
                }
                pages.add(page);
                page = new ArrayList<>();
                right = false;
                y = BookmarkLayout.DEFAULT.bookmarkTop();
            }
        }
        if (!page.isEmpty()) { pages.add(page); }
        return pages;
    }

    private int pageForBookmark(List<List<BookmarkPlacement>> pages, ResourceLocation id) {
        for (int index = 0; index < pages.size(); index++) {
            for (BookmarkPlacement placement : pages.get(index)) {
                if (placement.chapter.id().equals(id)) { return index; }
            }
        }
        return 0;
    }

    private void drawBookmarkPageArrows(GuiGraphics graphics, int pageCount) {
        graphics.pose().pushPose();
        graphics.pose().translate(0.0F, 0.0F, this.screen.overlayBase() ? 60.0F : 150.0F);

        if (pageCount <= 1) {
            graphics.pose().popPose();
            return;
        }
        int centerX = this.mapPaperX + 136;
        int y = BookmarkLayout.DEFAULT.pageArrowY();
        int arrowWidth = BookmarkLayout.DEFAULT.pageArrowWidth();
        int arrowHeight = BookmarkLayout.DEFAULT.pageArrowHeight();
        if (this.bookmarkPage > 0) {
            int x = centerX + BookmarkLayout.DEFAULT.pageArrowOffsetLeft();
            boolean hovered = !this.isOverlayHovered() && this.screen.isInside(this.screen.sceneMouseX(), this.screen.sceneMouseY(), x, y, arrowWidth, arrowHeight);
            if (hovered) {
//                graphics.fill(x, y, x + arrowWidth, y + arrowHeight, 0x22FFFFFF);
                this.screen.setHoveredButtonTooltip(List.of(Component.translatable("gui.the_end_game.etericon.previous_page")));
            }
            EtericonAtlas.drawArrowLeft(graphics, x, y, hovered, true);
            this.screen.addClickable(x, y, arrowWidth, arrowHeight, () -> {
                if (this.bookmarkPage > 0) {
                    this.bookmarkPage--;
                    this.bookmarkPageInitialized = true;
                }
            });
        }
        if (this.bookmarkPage < pageCount - 1) {
            int x = centerX + BookmarkLayout.DEFAULT.pageArrowOffsetRight();
            boolean hovered = !this.isOverlayHovered() && this.screen.isInside(this.screen.sceneMouseX(), this.screen.sceneMouseY(), x, y, arrowWidth, arrowHeight);
            if (hovered) {
//                graphics.fill(x, y, x + arrowWidth, y + arrowHeight, 0x22FFFFFF);
                this.screen.setHoveredButtonTooltip(List.of(Component.translatable("gui.the_end_game.etericon.next_page")));
            }
            EtericonAtlas.drawArrowRight(graphics, x, y, hovered, true);
            this.screen.addClickable(x, y, arrowWidth, arrowHeight, () -> {
                if (this.bookmarkPage < pageCount - 1) {
                    this.bookmarkPage++;
                    this.bookmarkPageInitialized = true;
                }
            });
        }
        graphics.pose().popPose();
    }

    public double mapX(float x) { return mapPaperX + 136 + Math.round(x * zoom) + Math.round(panX); }
    public double mapY(float y) { return MAP_PAPER_Y + 90 + Math.round(y * zoom) + Math.round(panY); }

    /** Экранная координата сцены → координата карты (для редактора). */
    public double mapCoordX(int sceneX) { return (sceneX - this.mapPaperX - 136.0 - this.panX) / this.zoom; }

    public double mapCoordY(int sceneY) { return (sceneY - MAP_PAPER_Y - 90.0 - this.panY) / this.zoom; }

    /** Размер квадрата узла с учётом отдаления: иконка не должна «расти» при зуме. */
    public int nodeBoxSize(BookEntry entry) { return Math.max(4, (int) Math.round(screen.transformEditor().size(entry) * zoom)); }

    public int nodeBoxSize() { return Math.max(6, (int) Math.round(24.0 * this.zoom)); }

    /** Сетка редактора: шаг 16, крупные линии каждые 64 координаты карты. */
    private int grid = 16;

    public int grid() { return grid; }

    public void cycleGrid() {
        grid = switch (grid) {
            case 16 -> 8;
            case 8 -> 4;
            case 4 -> 0;
            default -> 16;
        };
    }

    public float snap(double value) {
        return grid == 0 || net.minecraft.client.gui.screens.Screen.hasShiftDown()
                ? (float) value : Math.round(value / grid) * grid;
    }

    public void drawEditorGrid(GuiGraphics graphics) {
        if (grid == 0) return;
        int left = this.mapViewX;
        int right = this.mapViewX + MAP_VIEW_WIDTH;
        int top = MAP_VIEW_Y;
        int bottom = MAP_VIEW_Y + MAP_VIEW_HEIGHT;
        int startX = (int) Math.floor(mapCoordX(left) / grid) * grid;
        int endX = (int) Math.ceil(mapCoordX(right) / grid) * grid;
        int startY = (int) Math.floor(mapCoordY(top) / grid) * grid;
        int endY = (int) Math.ceil(mapCoordY(bottom) / grid) * grid;
        for (int value = startX; value <= endX; value += grid) {
            int x = (int) Math.round(mapX(value));
            boolean major = value % 64 == 0;
            graphics.fill(x, top - 1, x + 1, bottom + 1, major ? 0x337B5733 : 0x1A7B5733);
        }
        for (int value = startY; value <= endY; value += grid) {
            int y = (int) Math.round(mapY(value));
            boolean major = value % 64 == 0;
            graphics.fill(left - 1, y, right + 1, y + 1, major ? 0x337B5733 : 0x1A7B5733);
        }
    }

    public boolean inMapView(int sceneX, int sceneY) {
        return this.screen.isInside(sceneX, sceneY, this.mapViewX, MAP_VIEW_Y, MAP_VIEW_WIDTH, MAP_VIEW_HEIGHT);
    }

    /** Узел под курсором (для контекстного меню и привязки родителя). */
    public Decoration objectAt(int x, int y) {
        if (screen.chapterId() == null || !inMapView(x, y)) return null;
        var chapter = ClientEtericonData.catalog().chapter(screen.chapterId());
        if (chapter == null) return null;
        for (var object : chapter.layout().objects().reversed()) {
            int size = Math.max(1, (int) Math.round(object.size() * zoom));
            int left = (int) selection.x(object) - size / 2;
            int top = (int) selection.y(object) - size / 2;
            double dx = x - left - size * 0.5;
            double dy = y - top - size * 0.5;
            double angle = Math.toRadians(object.rotation());
            double localX = dx * Math.cos(angle) + dy * Math.sin(angle);
            double localY = dy * Math.cos(angle) - dx * Math.sin(angle);
            if (Math.max(Math.abs(localX), Math.abs(localY)) <= size * 0.5) return object;
        }
        return null;
    }

    public BookEntry entryAt(int sceneX, int sceneY) {
        if (this.screen.chapterId() == null || !inMapView(sceneX, sceneY)) { return null; }
        BookCatalog catalog = ClientEtericonData.catalog();
        BookProgress progress = ClientEtericonData.progress();
        boolean editorMode = this.screen.editorModeEnabled();
        BookEntry found = null;
        for (BookEntry entry : catalog.entriesFor(this.screen.chapterId())) {
            if (!editorMode && !entry.isVisible(progress, catalog)) { continue; }
            int box = nodeBoxSize(entry);
            int centerX = (int) selection.x(entry);
            int centerY = (int) selection.y(entry);
            if (this.screen.isInside(sceneX, sceneY, centerX - box / 2, centerY - box / 2, box, box)) { found = entry; }
        }
        return found;
    }

    public record BookmarkPlacement(BookChapter chapter, boolean right, int x, int y, int width, int height) {}
}
