package the_end_game.init.block.table_theories.gui;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import the_end_game.Main;
import the_end_game.handler.util.Handler;
import the_end_game.init.InitItem;

public class TableTheoriesScreen extends AbstractContainerScreen<TableTheoriesMenu> {
    private static final ResourceLocation TEXTURE = Handler.nameID("textures/other/gui/table_theories_gui.png");
    private static final int TEXTURE_WIDTH = 512;
    private static final int TEXTURE_HEIGHT = 512;

    private static final int PANEL_U = 0;
    private static final int PANEL_V = 0;
    private static final int PANEL_WIDTH = 210;
    private static final int PANEL_HEIGHT = 276;

    private final TheoryBoard board;
    private float fitScale = 1.0F;
    private int fitX;
    private int fitY;
    private boolean backgroundDrawn;

    public TableTheoriesScreen(TableTheoriesMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        board = new TheoryBoard(menu);
        this.imageWidth = 210;
        this.imageHeight = 276;
    }

    @Override protected void init() {
        super.init();
        float scaleX = (float)(this.width - 8) / this.imageWidth;
        float scaleY = (float)(this.height - 8) / this.imageHeight;
        this.fitScale = Math.min(1.0F, Math.min(scaleX, scaleY));
        this.fitX = Math.round((this.width - this.imageWidth * this.fitScale) / 2.0F);
        this.fitY = Math.round((this.height - this.imageHeight * this.fitScale) / 2.0F);
        this.leftPos = 0;
        this.topPos = 0;
    }

    @Override public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        int guiMouseX = this.toGuiX(mouseX);
        int guiMouseY = this.toGuiY(mouseY);

        this.renderTransparentBackground(graphics);
        this.backgroundDrawn = true;
        graphics.pose().pushPose();
        graphics.pose().translate(this.fitX, this.fitY, 0);
        graphics.pose().scale(this.fitScale, this.fitScale, 1);
        super.render(graphics, guiMouseX, guiMouseY, partialTick);
        graphics.pose().popPose();
        this.backgroundDrawn = false;

        this.renderTooltip(graphics, mouseX, mouseY);
        Component tip = board.tooltip(guiMouseX, guiMouseY);
        if (tip != null) graphics.renderTooltip(font, font.split(tip, 185), mouseX, mouseY);
        this.renderGhostTooltip(graphics, guiMouseX, guiMouseY, mouseX, mouseY);
    }

    @Override public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        if (this.backgroundDrawn) {
            this.renderBg(graphics, partialTick, mouseX, mouseY);
            return;
        }
        super.renderBackground(graphics, mouseX, mouseY, partialTick);
    }

    private int toGuiX(double screenX) { return (int)Math.floor((screenX - this.fitX) / this.fitScale); }
    private int toGuiY(double screenY) { return (int)Math.floor((screenY - this.fitY) / this.fitScale); }
    private boolean isGuiHovering(int x, int y, int width, int height, int mouseX, int mouseY) { return mouseX >= x - 1 && mouseX < x + width + 1 && mouseY >= y - 1 && mouseY < y + height + 1; }

    @Override public boolean mouseClicked(double mouseX, double mouseY, int button) { return board.click(toGuiX(mouseX), toGuiY(mouseY), button, false) || super.mouseClicked(this.toGuiX(mouseX), this.toGuiY(mouseY), button); }
    @Override public boolean mouseReleased(double mouseX, double mouseY, int button) { board.release(); return super.mouseReleased(this.toGuiX(mouseX), this.toGuiY(mouseY), button); }
    @Override public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) { return board.click(toGuiX(mouseX), toGuiY(mouseY), button, true) || super.mouseDragged(this.toGuiX(mouseX), this.toGuiY(mouseY), button, dragX / this.fitScale, dragY / this.fitScale); }

    @Override protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {}
    @Override protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.blit(TEXTURE, this.leftPos, this.topPos, PANEL_WIDTH, PANEL_HEIGHT, PANEL_U, PANEL_V, PANEL_WIDTH, PANEL_HEIGHT, TEXTURE_WIDTH, TEXTURE_HEIGHT);
        board.render(graphics, font, mouseX, mouseY);
        renderGhost(graphics, 0, new ItemStack(Items.PAPER));
        renderGhost(graphics, 1, new ItemStack(InitItem.INKWELL.get()));
        renderGhost(graphics, 2, new ItemStack(InitItem.WRITING_FEATHER.get()));
    }

    private void renderGhostTooltip(GuiGraphics graphics, int guiMouseX, int guiMouseY, int mouseX, int mouseY) {
        if (!this.menu.getCarried().isEmpty()) return;
        for (int slot = 0; slot < 3; slot++) {
            if (!this.menu.slots.get(slot).getItem().isEmpty()) continue;
            if (!this.isGuiHovering(this.menu.slots.get(slot).x, this.menu.slots.get(slot).y, 16, 16, guiMouseX, guiMouseY)) continue;
            ItemStack stack = switch (slot) {
                case 0 -> new ItemStack(Items.PAPER);
                case 1 -> new ItemStack(InitItem.INKWELL.get());
                default -> new ItemStack(InitItem.WRITING_FEATHER.get());
            };
            graphics.renderTooltip(this.font, stack, mouseX, mouseY);
            return;
        }
    }

    private void renderGhost(GuiGraphics graphics, int slot, ItemStack stack) {
        if (!this.menu.slots.get(slot).getItem().isEmpty()) return;
        int x = this.leftPos + this.menu.slots.get(slot).x;
        int y = this.topPos + this.menu.slots.get(slot).y;
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 0.35F);
        graphics.renderItem(stack, x, y);
        graphics.flush();
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
    }
}
