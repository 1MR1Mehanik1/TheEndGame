package the_end_game.init.item.etericon.client.scene.extra;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import the_end_game.Main;
import the_end_game.init.item.etericon.book.BookElement;
import the_end_game.init.item.etericon.book.BookPage;
import the_end_game.init.item.etericon.client.ClientEtericonData;
import the_end_game.init.item.etericon.client.EtericonScreen;
import the_end_game.init.item.etericon.client.dev.DevSelection;
import the_end_game.init.item.etericon.client.render.EtericonAtlas;
import the_end_game.init.item.etericon.client.render.EtericonLayout;
import the_end_game.init.item.etericon.network.dev.SaveStructurePayload;

import java.util.List;

public final class ExtraScene {
    private static final ResourceLocation HELP_PAGE = ResourceLocation.fromNamespaceAndPath(Main.MOD_ID, "how_to_use");
    private static final int SETTINGS_ICON_U = 420;
    private static final int SETTINGS_ICON_V = 470;
    private static final int SETTINGS_ICON_HOVER_V = 458;
    private static final int SETTINGS_ICON_SIZE = 10;
    private final EtericonScreen screen;
    private EtericonScreen.Mode returnMode = EtericonScreen.Mode.BOOK;
    private ResourceLocation pageId;
    private boolean settingsOpen;
    private boolean devModeOpen;

    public ExtraScene(EtericonScreen screen) {
        this.screen = screen;
    }

    public void open(ResourceLocation id, EtericonScreen.Mode currentMode) {
        if (currentMode != EtericonScreen.Mode.EXTRA) {
            this.returnMode = currentMode == EtericonScreen.Mode.MAP ? EtericonScreen.Mode.MAP : EtericonScreen.Mode.BOOK;
        }
        this.pageId = id;
        this.settingsOpen = false;
        this.devModeOpen = false;
    }

    public void openDevMode(EtericonScreen.Mode currentMode) {
        if (currentMode != EtericonScreen.Mode.EXTRA) {
            this.returnMode = currentMode == EtericonScreen.Mode.MAP ? EtericonScreen.Mode.MAP : EtericonScreen.Mode.BOOK;
        }
        this.pageId = null;
        this.settingsOpen = false;
        this.devModeOpen = true;
    }

    public void setPage(ResourceLocation id) {
        this.pageId = id;
        this.settingsOpen = false;
        this.devModeOpen = false;
    }
    public ResourceLocation pageId() { return this.pageId; }
    public EtericonScreen.Mode returnMode() { return this.returnMode; }

    public void clear() {
        this.pageId = null;
        this.returnMode = EtericonScreen.Mode.BOOK;
        this.settingsOpen = false;
        this.devModeOpen = false;
    }

    public void drawBase(GuiGraphics graphics) {
        this.screen.setOverlayBase(true);
        if (this.returnMode == EtericonScreen.Mode.BOOK) { this.screen.drawBook(graphics); } else { this.screen.drawMap(graphics); }
        this.screen.setOverlayBase(false);
        this.screen.clearInteraction();
    }

    public void drawPage(GuiGraphics graphics) {
        graphics.pose().pushPose();
        graphics.pose().translate(0.0F, 0.0F, 300.0F);
        int pageWidth = EtericonLayout.SPECIAL_PAGE_WIDTH;
        int pageHeight = EtericonLayout.SPECIAL_PAGE_HEIGHT;
        int bookX = this.returnMode == EtericonScreen.Mode.BOOK ? 0 : this.screen.mapPaperX();
        int pageX = bookX + (EtericonScreen.MAP_PAPER_WIDTH - pageWidth) / 2;
        int pageY = EtericonLayout.SPECIAL_PAGE_Y;
        EtericonAtlas.drawSpecialPage(graphics, pageX, pageY, pageWidth, pageHeight);
        if (this.devModeOpen) {
            this.drawDevModePage(graphics, pageX, pageY, pageWidth);
            this.screen.drawBackButton(graphics, pageX + EtericonLayout.SPECIAL_PAGE_BACK_INSET + 2, pageY + EtericonLayout.SPECIAL_PAGE_BACK_INSET + 1, this.screen::closeExtra);
        } else if (this.settingsOpen) {
            this.drawDevMode(graphics, pageX, pageY);
            this.screen.drawBackButton(graphics, pageX + EtericonLayout.SPECIAL_PAGE_BACK_INSET + 2, pageY + EtericonLayout.SPECIAL_PAGE_BACK_INSET + 1, Component.translatable("gui.the_end_game.etericon.back_to_help"), this::closeSettings);
        } else {
            this.drawContent(graphics, pageX, pageY, pageWidth, pageHeight);
            if (HELP_PAGE.equals(this.pageId)) { this.drawSettingsIcon(graphics, pageX, pageY, pageWidth); }
            this.screen.drawBackButton(graphics, pageX + EtericonLayout.SPECIAL_PAGE_BACK_INSET + 2, pageY + EtericonLayout.SPECIAL_PAGE_BACK_INSET + 1, this.screen::closeExtra);
        }
        graphics.pose().popPose();
    }

    private void drawDevMode(GuiGraphics graphics, int pageX, int pageY) {
        if (!this.screen.devModeAvailable() || !this.screen.devModeUnlocked()) { return; }
        int x = pageX + 12;
        int y = pageY + 20;
        EtericonAtlas.drawAtlasIcon(graphics, 432, this.screen.devModeEnabled() ? 470 : 458, 11, 11, x, y, 10, 10);
        this.screen.drawScaledText(graphics, Component.literal("devmode"), x + 14, y + 1, 0.55F, 0xFF3B2A1A, false);
        this.screen.addClickable(x, y, 10, 10, this.screen::toggleDevMode);
        if (!this.screen.devModeEnabled()) { return; }
        int editorY = y + 13;
        EtericonAtlas.drawAtlasIcon(graphics, 432, this.screen.editorModeEnabled() ? 470 : 458, 11, 11, x, editorY, 10, 10);
        this.screen.drawScaledText(graphics, Component.translatable("gui.the_end_game.etericon.editor.mode"), x + 14, editorY + 1, 0.55F, 0xFF3B2A1A, false);
        this.screen.addClickable(x, editorY, 10, 10, this.screen::toggleEditorMode);
    }

    private void drawDevModePage(GuiGraphics graphics, int pageX, int pageY, int pageWidth) {
        int width = 123;
        int height = 23;
        int x = pageX + (pageWidth - width) / 2;
        int y = pageY + 26;
        this.drawDevButton(graphics, x, y, width, height, "coord1", () -> {
            DevSelection.start(1);
            this.screen.onClose();
        });
        this.drawCoord(graphics, x, y + height + 2, DevSelection.first());
        y += 44;
        this.drawDevButton(graphics, x, y, width, height, "coord2", () -> {
            DevSelection.start(2);
            this.screen.onClose();
        });
        this.drawCoord(graphics, x, y + height + 2, DevSelection.second());
        y += 34;
        int cancelWidth = 88;
        int cancelHeight = 18;
        this.drawDevButton(graphics, pageX + (pageWidth - cancelWidth) / 2, y, cancelWidth, cancelHeight, "cancel", DevSelection::clear);
        y += 30;
        this.drawDevButton(graphics, x, y, width, height, "save", () -> {
            BlockPos first = DevSelection.first();
            BlockPos second = DevSelection.second();
            if (first != null && second != null) {
                PacketDistributor.sendToServer(new SaveStructurePayload(first, second));
            }
        });
        if (DevSelection.first() == null || DevSelection.second() == null) {
            this.screen.drawCentered(graphics, Component.translatable("gui.the_end_game.etericon.dev.select_both"), pageX + pageWidth / 2, y + 27, 0.5F, 0xFF7A4A2A);
        }
    }

    private void drawDevButton(GuiGraphics graphics, int x, int y, int width, int height, String key, Runnable action) {
        boolean hovered = this.screen.isInside(this.screen.sceneMouseX(), this.screen.sceneMouseY(), x, y, width, height);
        EtericonAtlas.drawAtlasIcon(graphics, 409, 227, 123, 23, x, y, width, height);
        if (hovered) {
            graphics.fill(x + 1, y + 1, x + width - 1, y + height - 1, 0x22FFFFFF);
        }
        this.screen.drawCentered(graphics, Component.translatable("gui.the_end_game.etericon.dev." + key), x + width / 2 - 8, y + (height - 7) / 2, 0.58F, 0xFF3B2A1A);
        this.screen.addClickable(x, y, width, height, action);
    }

    private void drawCoord(GuiGraphics graphics, int x, int y, BlockPos position) {
        if (position == null) {
            return;
        }
        this.screen.drawScaledText(graphics, Component.translatable("gui.the_end_game.etericon.dev.coords", position.getX(), position.getY(), position.getZ()), x, y, 0.45F, 0xFF5A3A1A, false);
    }

    private void drawSettingsIcon(GuiGraphics graphics, int pageX, int pageY, int pageWidth) {
        int x = pageX + pageWidth - SETTINGS_ICON_SIZE - 6;
        int y = pageY + 6;
        boolean hovered = this.screen.isInside(this.screen.sceneMouseX(), this.screen.sceneMouseY(), x, y, SETTINGS_ICON_SIZE, SETTINGS_ICON_SIZE);
        if (hovered) { this.screen.setHoveredButtonTooltip(List.of(Component.translatable("gui.the_end_game.etericon.settings"))); }
        EtericonAtlas.drawAtlasIcon(graphics, SETTINGS_ICON_U, hovered ? SETTINGS_ICON_HOVER_V : SETTINGS_ICON_V, SETTINGS_ICON_SIZE, SETTINGS_ICON_SIZE, x, y, SETTINGS_ICON_SIZE, SETTINGS_ICON_SIZE);
        this.screen.addClickable(x, y, SETTINGS_ICON_SIZE, SETTINGS_ICON_SIZE, this::openSettings);
    }

    private void openSettings() {
        this.settingsOpen = true;
    }

    private void closeSettings() {
        this.settingsOpen = false;
    }

    private void drawContent(GuiGraphics graphics, int pageX, int pageY, int pageWidth, int pageHeight) {
        this.screen.drawScaledText(graphics, Component.translatable("gui.the_end_game.etericon.title"), pageX + 10, pageY + 18, 0.82F, 0xFF2A1A0E, false);
        int points = ClientEtericonData.progress().researchPoints();
        this.screen.drawScaledText(graphics, Component.translatable("gui.the_end_game.etericon.points", points), pageX + 10, pageY + 32, 0.5F, 0xFF5A3A1A, false);
        this.screen.drawScaledText(graphics, Component.translatable("gui.the_end_game.etericon.special.hint1"), pageX + 10, pageY + 42, 0.46F, 0xFF6A4A2A, false);
        this.screen.drawScaledText(graphics, Component.translatable("gui.the_end_game.etericon.special.hint2"), pageX + 10, pageY + 50, 0.46F, 0xFF6A4A2A, false);
        this.screen.drawStack(graphics, new ItemStack(the_end_game.init.InitItem.ETERICON.get()), pageX + 10, pageY + 60, 18);
        this.screen.drawScaledText(graphics, Component.translatable("gui.the_end_game.etericon.special.search"), pageX + 34, pageY + 62, 0.46F, 0xFF6A4A2A, false);
        BookPage page = this.pageId == null ? null : ClientEtericonData.catalog().page(this.pageId);
        if (page == null) {
            this.screen.drawScaledText(graphics, Component.translatable("gui.the_end_game.etericon.special.text"), pageX + 10, pageY + 82, 0.5F, 0xFF3B2A1A, false);
            return;
        }
        int contentY = pageY + 78;
        int contentHeight = pageHeight - 88;
        boolean twoColumns = !page.left().isEmpty() && !page.right().isEmpty();
        if (twoColumns) {
            int columnWidth = (pageWidth - 26) / 2;
            this.drawColumn(graphics, page.left(), pageX + 10, contentY, columnWidth, contentHeight);
            this.drawColumn(graphics, page.right(), pageX + 16 + columnWidth, contentY, columnWidth, contentHeight);
        } else if (!page.left().isEmpty()) {
            this.drawColumn(graphics, page.left(), pageX + 10, contentY, pageWidth - 20, contentHeight);
        } else {
            this.drawColumn(graphics, page.right(), pageX + 10, contentY, pageWidth - 20, contentHeight);
        }
    }

    private void drawColumn(GuiGraphics graphics, List<BookElement> elements, int x, int y, int width, int height) {
        if (elements.isEmpty()) { return; }
        this.screen.enableScissor(graphics, x, y, width, height);
        int cursor = 0;
        for (BookElement element : elements) {
            int elementX = element.x() == null ? 0 : element.x();
            int elementY = element.y() == null ? cursor : element.y();
            int availableWidth = Math.max(1, width - elementX);
            int elementHeight = this.screen.drawContent(graphics, element.content(), x + elementX, y + elementY, availableWidth, element.width(), element.height());
            cursor = Math.max(cursor, elementY + elementHeight + element.gap());
        }
        this.screen.disableScissor(graphics);
    }
}
