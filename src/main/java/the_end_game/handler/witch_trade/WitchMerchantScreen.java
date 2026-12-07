package the_end_game.handler.witch_trade;

import java.util.List;
import java.util.ArrayList;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundSelectTradePacket;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.joml.Quaternionf;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import the_end_game.Main;

public final class WitchMerchantScreen extends AbstractContainerScreen<WitchMerchantMenu> {
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(Main.MOD_ID, "textures/other/gui/villager.png");
    private static final ResourceLocation BUTTON = ResourceLocation.fromNamespaceAndPath(Main.MOD_ID, "textures/other/gui/button_villager.png");
    private static final ResourceLocation BUTTON_SELECTED = ResourceLocation.fromNamespaceAndPath(Main.MOD_ID, "textures/other/gui/button_villager_select.png");
    private static final ResourceLocation SCROLLER = ResourceLocation.fromNamespaceAndPath(Main.MOD_ID, "textures/other/gui/scroller.png");
    private static final ResourceLocation ORDERS = ResourceLocation.fromNamespaceAndPath(Main.MOD_ID, "textures/other/gui/orders.png");
    private static final ResourceLocation ORDER_ROW = ResourceLocation.fromNamespaceAndPath(Main.MOD_ID, "textures/other/gui/button_villager_long.png");
    private static final ResourceLocation ORDER_ROW_SELECTED = ResourceLocation.fromNamespaceAndPath(Main.MOD_ID, "textures/other/gui/button_villager_long_select.png");
    private static final ResourceLocation ACCEPT = ResourceLocation.fromNamespaceAndPath(Main.MOD_ID, "textures/other/gui/accept_button.png");
    private static final ResourceLocation ACCEPT_HIGHLIGHTED = ResourceLocation.fromNamespaceAndPath(Main.MOD_ID, "textures/other/gui/accept_button_highlighted.png");
    private static final ResourceLocation ACCEPT_INACTIVE = ResourceLocation.fromNamespaceAndPath(Main.MOD_ID, "textures/other/gui/accept_button_inactive.png");
    private static final ResourceLocation DECLINE = ResourceLocation.fromNamespaceAndPath(Main.MOD_ID, "textures/other/gui/decline_button.png");
    private static final ResourceLocation DECLINE_HIGHLIGHTED = ResourceLocation.fromNamespaceAndPath(Main.MOD_ID, "textures/other/gui/decline_button_highlighted.png");
    private static final ResourceLocation DECLINE_INACTIVE = ResourceLocation.fromNamespaceAndPath(Main.MOD_ID, "textures/other/gui/decline_button_inactive.png");
    private static final ResourceLocation TOGGLE_TRADE = ResourceLocation.fromNamespaceAndPath(Main.MOD_ID, "textures/other/gui/button_trade.png");
    private static final ResourceLocation TOGGLE_ORDER = ResourceLocation.fromNamespaceAndPath(Main.MOD_ID, "textures/other/gui/button_order.png");
    private static final ResourceLocation BAR_BACKGROUND = ResourceLocation.fromNamespaceAndPath(Main.MOD_ID, "textures/other/gui/reputation_bar_background.png");
    private static final ResourceLocation BAR_PROGRESS = ResourceLocation.fromNamespaceAndPath(Main.MOD_ID, "textures/other/gui/reputation_bar_progress.png");
    private static final ResourceLocation ARROW = ResourceLocation.withDefaultNamespace("container/villager/trade_arrow");
    private static final ResourceLocation ARROW_OUT_OF_STOCK = ResourceLocation.withDefaultNamespace("container/villager/trade_arrow_out_of_stock");
    private static final int VISIBLE = 7;
    private static final int ROW_HEIGHT = 20;
    private static final int ROW_WIDTH = 103;
    private static final int SCROLLER_X = 111;
    private static final int SCROLLER_HEIGHT = 12;
    private static final int TRACK_HEIGHT = 139;
    private static final int TOGGLE_WIDTH = 48;
    private static final int TOGGLE_HEIGHT = 16;
    private static final int TOGGLE_Y = -12;
    private static final int VILLAGER_WIDTH = 293;
    private static final int VILLAGER_HEIGHT = 173;
    private static final int ORDERS_WIDTH = 216;
    private static final int ORDERS_HEIGHT = 249;
    private static final int ORDER_COUNT = 6;
    private static final int ORDER_VISIBLE = 4;
    private static final int ORDER_EXTRA_SCROLL = ORDER_VISIBLE / 2;
    private static final int ORDER_X = 5;
    private static final int ORDER_Y = 17;
    private static final int ORDER_STEP = 38;
    private static final int ORDER_WIDTH = 192;
    private static final int ORDER_HEIGHT = 40;
    private static final int ORDER_BUTTON_X = 154;
    private static final int ORDER_BUTTON_WIDTH = 34;
    private static final int ORDER_BUTTON_HEIGHT = 17;
    private static final int ORDER_ACCEPT_Y = 2;
    private static final int ORDER_DECLINE_Y = 20;
    private static final int ORDER_SCROLLER_X = 200;
    private static final int ORDER_TRACK_Y = ORDER_Y + 1;
    private static final int ORDER_TRACK_HEIGHT = ORDER_VISIBLE * ORDER_STEP - 12;
    private static final int ORDER_CLIP_BOTTOM = ORDER_Y + ORDER_HEIGHT + (ORDER_VISIBLE - 1) * ORDER_STEP - 15;

    private final TradeButton[] buttons = new TradeButton[VISIBLE];
    private List<WitchOrderView> orders = List.of();
    private int shopItem;
    private int scrollOff;
    private boolean dragging;
    private boolean ordersOpen;
    private boolean orderDragging;
    private int orderScroll;
    private static final long HOVER_APPEAR_MS = 250L;
    private static final long HOVER_FILL_START_MS = 500L;
    private static final long HOVER_FILL_MS = 1000L;
    private static final long HOVER_DELAY_MS = 1500L;
    private List<Component> orderTooltip;
    private Component toggleTooltip;
    private Component reputationTooltip;
    private float toggleHover;
    private boolean toggleHoverLeft;
    private long toggleHoverLast;
    private boolean toggleHovering;
    private int orderHoverIndex = -1;
    private long orderHoverStart;
    private boolean reputationHovering;
    private long reputationHoverStart;
    private int lastMouseX = Integer.MIN_VALUE;
    private int lastMouseY = Integer.MIN_VALUE;

    public void setOrders(List<WitchOrderView> orders) {
        this.orders = List.copyOf(orders);
        this.orderScroll = Mth.clamp(this.orderScroll, 0, this.maxOrderScroll());
    }

    public WitchMerchantScreen(WitchMerchantMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.imageWidth = VILLAGER_WIDTH;
        this.imageHeight = VILLAGER_HEIGHT;
        this.inventoryLabelX = 124;
    }

    @Override
    protected void init() {
        super.init();
        for (int i = 0; i < VISIBLE; i++) {
            this.buttons[i] = this.addRenderableWidget(new TradeButton(this.leftPos + 5, this.topPos + 25 + i * ROW_HEIGHT, i));
            this.buttons[i].visible = !this.ordersOpen;
        }
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        if (this.ordersOpen) {
            graphics.blit(ORDERS, this.leftPos, this.topPos, ORDERS_WIDTH, ORDERS_HEIGHT, 0, 0, ORDERS_WIDTH, ORDERS_HEIGHT, ORDERS_WIDTH, ORDERS_HEIGHT);
        } else {
            graphics.blit(TEXTURE, this.leftPos, this.topPos, this.imageWidth, this.imageHeight, 0, 0, this.imageWidth, this.imageHeight, this.imageWidth, this.imageHeight);
        }
        ResourceLocation toggle = this.ordersOpen ? TOGGLE_ORDER : TOGGLE_TRADE;
        int toggleX = this.leftPos + 2;
        int toggleY = this.topPos + this.toggleY();
        graphics.blit(toggle, toggleX, toggleY, TOGGLE_WIDTH, TOGGLE_HEIGHT, 0, 0, 143, 48, 143, 48);
        this.updateToggleHover(mouseX, mouseY);
        if (this.toggleHover > 0.001F) {
            this.drawToggleHalf(graphics, toggle, this.toggleHoverLeft, toggleX, toggleY, 1.0F + 0.08F * this.toggleHover);
        }
    }

    private void updateToggleHover(int mouseX, int mouseY) {
        int x = this.leftPos + 2;
        int y = this.topPos + this.toggleY();
        boolean inToggle = mouseX >= x && mouseX < x + TOGGLE_WIDTH && mouseY >= y && mouseY < y + TOGGLE_HEIGHT;
        boolean leftHalf = mouseX < x + TOGGLE_WIDTH / 2;
        boolean activeHalf = leftHalf == this.ordersOpen;
        boolean hovered = inToggle && activeHalf;
        long now = System.currentTimeMillis();
        if (inToggle) {
            boolean halfChanged = !this.toggleHovering || this.toggleHoverLeft != leftHalf;
            this.toggleHoverLeft = leftHalf;
            if (halfChanged) {
                this.toggleHover = 0.0F;
            }
            this.toggleHovering = true;
            String key = leftHalf
                    ? (this.ordersOpen ? "gui.the_end_game.witch_trade.tab.trade.open" : "gui.the_end_game.witch_trade.tab.trade.current")
                    : (this.ordersOpen ? "gui.the_end_game.witch_trade.tab.orders.current" : "gui.the_end_game.witch_trade.tab.orders.open");
            this.toggleTooltip = Component.translatable(key);
        } else {
            this.toggleHovering = false;
        }
        float delta = this.toggleHoverLast == 0L ? 0.016F : Math.min(0.1F, (now - this.toggleHoverLast) / 1000.0F);
        this.toggleHoverLast = now;
        float target = hovered ? 1.0F : 0.0F;
        this.toggleHover += (target - this.toggleHover) * Math.min(1.0F, delta * 16.0F);
        if (Math.abs(target - this.toggleHover) < 0.002F) {
            this.toggleHover = target;
        }
    }

    private void drawToggleHalf(GuiGraphics graphics, ResourceLocation texture, boolean left, int x, int y, float scale) {
        float centerX = x + (left ? 12.0F : 36.0F);
        float centerY = y + 8.0F;
        graphics.pose().pushPose();
        graphics.pose().translate(centerX, centerY, 0.0F);
        graphics.pose().scale(scale, scale, 1.0F);
        graphics.pose().translate(-centerX, -centerY, 0.0F);
        graphics.blit(texture, x + (left ? 0 : 24), y, 24, 16, left ? 0 : 72, 0, 71, 48, 143, 48);
        graphics.pose().popPose();
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        long now = System.currentTimeMillis();
        boolean mouseMoved = this.lastMouseX != mouseX || this.lastMouseY != mouseY;
        this.lastMouseX = mouseX;
        this.lastMouseY = mouseY;
        if (mouseMoved) {
            this.orderHoverStart = now;
            this.reputationHoverStart = now;
        }
        this.toggleTooltip = null;
        this.reputationTooltip = null;
        if (this.ordersOpen) {
            for (TradeButton button : this.buttons) {
                button.visible = false;
            }
        }
        super.render(graphics, mouseX, mouseY, partialTick);
        if (this.ordersOpen) {
            this.renderOrders(graphics, mouseX, mouseY);
            this.renderTooltip(graphics, mouseX, mouseY);
            if (this.orderTooltip != null) {
                graphics.renderComponentTooltip(this.font, this.orderTooltip, mouseX, mouseY);
            }
            if (this.toggleTooltip != null) {
                graphics.renderTooltip(this.font, this.toggleTooltip, mouseX, mouseY);
            }
            return;
        }
        MerchantOffers offers = this.menu.getOffers();
        if (offers.isEmpty()) {
            return;
        }
        int left = this.leftPos;
        int top = this.topPos;
        this.renderScroller(graphics, left, top, offers.size());
        int hoveredRow = this.rowAt(mouseX, mouseY);
        for (int row = 0; row < VISIBLE; row++) {
            int index = this.scrollOff + row;
            if (index >= offers.size()) {
                this.buttons[row].visible = false;
                continue;
            }
            this.buttons[row].visible = true;
            int x = left + 5;
            int y = top + 26 + row * ROW_HEIGHT;
            MerchantOffer offer = offers.get(index);
            int itemY = y + 1;
            this.renderCost(graphics, offer.getCostA(), left + 6, itemY);
            this.renderCost(graphics, offer.getCostB(), left + 26, itemY);
            ItemCost third = this.menu.thirdCost(index);
            if (third != null) {
                this.renderCost(graphics, third.itemStack(), left + 46, itemY);
            }
            ResourceLocation arrow = offer.isOutOfStock() ? ARROW_OUT_OF_STOCK : ARROW;
            graphics.blitSprite(arrow, left + 69, y + 3, 0, 10, 9);
            this.renderCost(graphics, offer.getResult(), left + 84, itemY);
        }
        this.renderTradeTooltip(graphics, mouseX, mouseY, hoveredRow, offers);
        this.renderReputationBar(graphics, mouseX, mouseY);
        this.renderTooltip(graphics, mouseX, mouseY);
        if (this.reputationTooltip != null) {
            graphics.renderTooltip(this.font, this.reputationTooltip, mouseX, mouseY);
        }
        if (this.toggleTooltip != null) {
            graphics.renderTooltip(this.font, this.toggleTooltip, mouseX, mouseY);
        }
    }

    private void renderReputationBar(GuiGraphics graphics, int mouseX, int mouseY) {
        int x = this.leftPos + 135;
        int y = this.topPos + 6;
        graphics.blit(BAR_BACKGROUND, x, y, 151, 5, 0, 0, 151, 5, 151, 5);
        int reputation = Mth.clamp(this.menu.reputation(), -50, 100);
        if (reputation != 0) {
            int width = Math.max(1, Math.round((reputation > 0 ? 101.0F : 50.0F) * Math.abs(reputation) / (reputation > 0 ? 100.0F : 50.0F)));
            int sourceX = reputation > 0 ? 50 : 50 - width;
            graphics.blit(BAR_PROGRESS, x + sourceX, y, width, 5, sourceX, 0, width, 5, 151, 5);
        }
        boolean inside = mouseX >= x && mouseX < x + 151 && mouseY >= y && mouseY < y + 5;
        long now = System.currentTimeMillis();
        if (inside) {
            if (!this.reputationHovering) {
                this.reputationHovering = true;
                this.reputationHoverStart = now;
            }
            long elapsed = now - this.reputationHoverStart;
            if (elapsed >= HOVER_DELAY_MS) {
                this.reputationTooltip = Component.translatable("gui.the_end_game.witch_trade.reputation", reputation);
            } else {
                this.reputationTooltip = null;
                if (elapsed >= HOVER_APPEAR_MS) {
                    this.drawHoverProgressCircle(graphics, mouseX, mouseY, 8, hoverProgress(elapsed));
                }
            }
        } else {
            this.reputationHovering = false;
            this.reputationHoverStart = 0L;
            this.reputationTooltip = null;
        }
    }

    private void renderCost(GuiGraphics graphics, ItemStack stack, int x, int y) {
        if (stack.isEmpty()) {
            return;
        }
        graphics.renderFakeItem(stack, x, y);
        graphics.renderItemDecorations(this.font, stack, x, y);
    }

    private void renderScroller(GuiGraphics graphics, int left, int top, int size) {
        int max = size - VISIBLE;
        if (max <= 0) {
            this.drawScroller(graphics, left, top, 0);
            return;
        }
        int travel = TRACK_HEIGHT - SCROLLER_HEIGHT;
        int offset = this.scrollOff * travel / max;
        this.drawScroller(graphics, left, top, offset);
    }

    private void drawScroller(GuiGraphics graphics, int left, int top, int offset) {
        graphics.blit(SCROLLER, left + SCROLLER_X, top + 25 + offset, 6, SCROLLER_HEIGHT, 0, 0, 6, SCROLLER_HEIGHT, 6, SCROLLER_HEIGHT);
    }

    private void renderTradeTooltip(GuiGraphics graphics, int mouseX, int mouseY, int row, MerchantOffers offers) {
        if (row < 0) {
            return;
        }
        int index = this.scrollOff + row;
        if (index >= offers.size()) {
            return;
        }
        MerchantOffer offer = offers.get(index);
        int left = this.leftPos;
        int x = mouseX - left;
        ItemStack stack = null;
        if (x >= 6 && x < 22) {
            stack = offer.getCostA();
        } else if (x >= 26 && x < 42) {
            stack = offer.getCostB();
        } else if (x >= 46 && x < 62) {
            ItemCost third = this.menu.thirdCost(index);
            if (third != null) {
                stack = third.itemStack();
            }
        } else if (x >= 84 && x < 100) {
            stack = offer.getResult();
        }
        if (stack != null && !stack.isEmpty()) {
            graphics.renderTooltip(this.font, stack, mouseX, mouseY);
        }
    }

    private int rowAt(double mouseX, double mouseY) {
        int left = this.leftPos;
        int top = this.topPos;
        if (mouseX < left + 5 || mouseX >= left + 5 + ROW_WIDTH || mouseY < top + 25) {
            return -1;
        }
        int row = (int) ((mouseY - top - 25) / ROW_HEIGHT);
        return row >= 0 && row < VISIBLE ? row : -1;
    }

    private int maxScroll() {
        return Math.max(0, this.menu.getOffers().size() - VISIBLE);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (this.ordersOpen) {
            this.orderScroll = Mth.clamp(this.orderScroll - (int) Math.signum(scrollY), 0, this.maxOrderScroll());
            return true;
        }
        this.scrollOff = Mth.clamp(this.scrollOff - (int) Math.signum(scrollY), 0, this.maxScroll());
        return true;
    }

    private int maxOrderScroll() {
        return Math.max(0, this.orders.size() - ORDER_VISIBLE + ORDER_EXTRA_SCROLL);
    }

    private void renderOrders(GuiGraphics graphics, int mouseX, int mouseY) {
        this.orderTooltip = null;
        graphics.enableScissor(this.leftPos + ORDER_X, this.topPos + ORDER_Y,
                this.leftPos + ORDER_X + ORDER_WIDTH, this.topPos + ORDER_CLIP_BOTTOM);
        long now = System.currentTimeMillis();
        boolean hoveredAny = false;
        for (int row = 0; row < ORDER_VISIBLE; row++) {
            int index = this.orderScroll + row;
            if (index >= this.orders.size()) {
                break;
            }
            WitchOrderView order = this.orders.get(index);
            int x = this.leftPos + ORDER_X;
            int y = this.topPos + ORDER_Y + row * ORDER_STEP;
            boolean hovered = mouseX >= x && mouseX < x + ORDER_WIDTH && mouseY >= y && mouseY < y + ORDER_HEIGHT;
            graphics.blit(hovered ? ORDER_ROW_SELECTED : ORDER_ROW, x, y, ORDER_WIDTH, ORDER_HEIGHT, 0, 0, ORDER_WIDTH, ORDER_HEIGHT, ORDER_WIDTH, ORDER_HEIGHT);
            if (hovered) {
                hoveredAny = true;
                if (this.orderHoverIndex != index) {
                    this.orderHoverIndex = index;
                    this.orderHoverStart = now;
                }
                this.drawOrderHover(graphics, x, y);
                if (now - this.orderHoverStart >= HOVER_DELAY_MS) {
                    this.orderTooltip = this.buildOrderTooltip(order);
                }
            }
            Component title = Component.translatable("gui.the_end_game.witch_order.title", index + 1);
            this.drawScaledText(graphics, title.getString(), x + 10, y + 8, 0xFFE8D8B0, 0.82F);
            String reward = "+" + order.rewardReputation() + " +" + order.rewardExp() + "xp";
            int rewardWidth = Math.round(this.font.width(reward) * 0.82F);
            this.drawScaledText(graphics, reward, x + ORDER_BUTTON_X - 4 - rewardWidth, y + 8, 0xFFC890, 0.82F);
            String action = Component.translatable("gui.the_end_game.witch_order.action." + order.action()).getString() + ":";
            this.drawScaledText(graphics, action, x + 10, y + 21, 0xFFB8A888, 0.82F);
            int targetX = x + 10 + Math.round(this.font.width(action) * 0.82F) + 4;
            this.renderOrderTargets(graphics, order, targetX, y + 21);
            boolean canAccept = !order.accepted() && !order.locked();
            boolean canTurnIn = order.accepted() && !order.locked() && order.complete();
            boolean canDecline = order.accepted() && !order.locked();
            boolean acceptHovered = (canAccept || canTurnIn) && mouseX >= x + ORDER_BUTTON_X && mouseX < x + ORDER_BUTTON_X + ORDER_BUTTON_WIDTH
                    && mouseY >= y + ORDER_ACCEPT_Y && mouseY < y + ORDER_ACCEPT_Y + ORDER_BUTTON_HEIGHT;
            boolean declineHovered = canDecline && mouseX >= x + ORDER_BUTTON_X && mouseX < x + ORDER_BUTTON_X + ORDER_BUTTON_WIDTH
                    && mouseY >= y + ORDER_DECLINE_Y && mouseY < y + ORDER_DECLINE_Y + ORDER_BUTTON_HEIGHT;
            String acceptKey = canTurnIn ? "gui.the_end_game.witch_order.turn_in" : "gui.the_end_game.witch_order.accept";
            this.renderOrderButton(graphics, x + ORDER_BUTTON_X, y + ORDER_ACCEPT_Y, true, canAccept || canTurnIn, acceptHovered, acceptKey);
            this.renderOrderButton(graphics, x + ORDER_BUTTON_X, y + ORDER_DECLINE_Y, false, canDecline, declineHovered, "gui.the_end_game.witch_order.decline");
        }
        if (!hoveredAny) {
            this.orderHoverIndex = -1;
            this.orderHoverStart = 0L;
        } else {
            long elapsed = now - this.orderHoverStart;
            if (elapsed >= HOVER_APPEAR_MS && elapsed < HOVER_DELAY_MS) {
                this.drawHoverProgressCircle(graphics, mouseX, mouseY, 10, hoverProgress(elapsed));
            }
        }
        graphics.disableScissor();
        this.renderOrderScroller(graphics);
    }

    private static float hoverProgress(long elapsed) {
        return Mth.clamp((elapsed - HOVER_FILL_START_MS) / (float) HOVER_FILL_MS, 0.0F, 1.0F);
    }

    private void drawHoverProgressCircle(GuiGraphics graphics, int mouseX, int mouseY, int radius, float progress) {
        int fill = 0x55FFE8B0;
        int edge = 0xAAFFE8B0;
        int fillRadius = Math.max(0, Math.min(radius, Math.round(radius * Mth.clamp(progress, 0.0F, 1.0F))));
        if (fillRadius > 0) {
            for (int dy = -fillRadius; dy <= fillRadius; dy++) {
                int dx = (int) Math.sqrt(fillRadius * fillRadius - dy * dy);
                graphics.fill(mouseX - dx, mouseY + dy, mouseX + dx + 1, mouseY + dy + 1, fill);
            }
        }
        for (int angle = 0; angle < 360; angle += 6) {
            double rad = Math.toRadians(angle);
            int x = mouseX + (int) Math.round(Math.cos(rad) * radius);
            int y = mouseY + (int) Math.round(Math.sin(rad) * radius);
            graphics.fill(x, y, x + 1, y + 1, edge);
        }
    }

    private void drawOrderHover(GuiGraphics graphics, int x, int y) {
        int color = 0x66FFE8B0;
        graphics.fill(x, y, x + ORDER_WIDTH, y + 1, color);
        graphics.fill(x, y + ORDER_HEIGHT - 1, x + ORDER_WIDTH, y + ORDER_HEIGHT, color);
        graphics.fill(x, y, x + 1, y + ORDER_HEIGHT, color);
        graphics.fill(x + ORDER_WIDTH - 1, y, x + ORDER_WIDTH, y + ORDER_HEIGHT, color);
    }

    private List<Component> buildOrderTooltip(WitchOrderView order) {
        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable("gui.the_end_game.witch_order.title", order.index() + 1).withStyle(ChatFormatting.GOLD));
        lines.add(Component.translatable("gui.the_end_game.witch_order.tooltip.action",
                Component.translatable("gui.the_end_game.witch_order.action." + order.action())).withStyle(ChatFormatting.GRAY));
        for (int i = 0; i < order.targetIds().size(); i++) {
            int count = order.counts().get(i);
            int progress = Math.min(order.progresses().get(i), count);
            lines.add(Component.literal("• ").withStyle(ChatFormatting.DARK_GRAY)
                    .append(this.targetComponent(order.action(), order.targetIds().get(i)).copy().withStyle(ChatFormatting.WHITE))
                    .append(Component.literal(" " + progress + "/" + count).withStyle(ChatFormatting.GRAY)));
        }
        lines.add(Component.translatable("gui.the_end_game.witch_order.tooltip.reward",
                order.rewardReputation(), order.rewardExp()).withStyle(ChatFormatting.GREEN));
        if (order.locked()) {
            lines.add(Component.translatable("gui.the_end_game.witch_order.tooltip.locked",
                    this.formatTime(order.lockRemaining())).withStyle(ChatFormatting.RED));
        } else if (order.accepted()) {
            if (order.orderRemaining() > 0) {
                lines.add(Component.translatable("gui.the_end_game.witch_order.tooltip.time",
                        this.formatTime(order.orderRemaining())).withStyle(ChatFormatting.YELLOW));
            } else {
                lines.add(Component.translatable("gui.the_end_game.witch_order.tooltip.no_time").withStyle(ChatFormatting.GRAY));
            }
        } else if (order.holdRemaining() > 0) {
            lines.add(Component.translatable("gui.the_end_game.witch_order.tooltip.hold",
                    this.formatTime(order.holdRemaining())).withStyle(ChatFormatting.YELLOW));
        } else {
            lines.add(Component.translatable("gui.the_end_game.witch_order.tooltip.no_hold").withStyle(ChatFormatting.GRAY));
        }
        lines.add(Component.translatable("gui.the_end_game.witch_order.tooltip.hint").withStyle(ChatFormatting.DARK_GRAY));
        return lines;
    }

    private Component targetComponent(String action, String id) {
        ResourceLocation location = ResourceLocation.tryParse(id);
        if (location == null || location.getPath().equals("any")) {
            return Component.translatable("gui.the_end_game.witch_order.any");
        }
        if (this.isItemAction(action)) {
            ItemStack stack = new ItemStack(BuiltInRegistries.ITEM.get(location));
            if (!stack.isEmpty()) {
                return stack.getHoverName();
            }
        }
        if (this.isEntityAction(action)) {
            return BuiltInRegistries.ENTITY_TYPE.get(location).getDescription();
        }
        return Component.literal(location.getPath());
    }

    private void renderOrderScroller(GuiGraphics graphics) {
        int max = this.maxOrderScroll();
        if (max <= 0) {
            return;
        }
        int x = this.leftPos + ORDER_SCROLLER_X;
        int top = this.topPos + ORDER_TRACK_Y;
        int travel = ORDER_TRACK_HEIGHT - SCROLLER_HEIGHT;
        int offset = this.orderScroll * travel / max;
        graphics.blit(SCROLLER, x, top + offset, 6, SCROLLER_HEIGHT, 0, 0, 6, SCROLLER_HEIGHT, 6, SCROLLER_HEIGHT);
    }

    private int toggleY() {
        return this.ordersOpen ? TOGGLE_Y - 5 : TOGGLE_Y;
    }

    private String targetProgress(WitchOrderView order, int index) {
        int count = order.counts().get(index);
        int progress = order.progresses().get(index);
        String text = Math.min(progress, count) + "/" + count;
        long ticks = order.locked() ? order.lockRemaining() : order.accepted() ? order.orderRemaining() : order.holdRemaining();
        if (ticks > 0) {
            text += " " + this.formatTime(ticks);
        }
        return text;
    }

    private String targetDetails(WitchOrderView order, int index) {
        String id = order.targetIds().get(index);
        ResourceLocation location = ResourceLocation.tryParse(id);
        String name = location != null && location.getPath().equals("any")
                ? Component.translatable("gui.the_end_game.witch_order.any").getString()
                : id.substring(id.indexOf(':') + 1);
        int count = order.counts().get(index);
        int progress = order.progresses().get(index);
        long ticks = order.locked() ? order.lockRemaining() : order.accepted() ? order.orderRemaining() : order.holdRemaining();
        String time = ticks > 0 ? " " + this.formatTime(ticks) : "";
        return name + " " + Math.min(progress, count) + "/" + count + time;
    }

    private Component targetName(WitchOrderView order) {
        if (order.targetIds().isEmpty()) {
            return null;
        }
        ResourceLocation location = ResourceLocation.tryParse(order.targetIds().get(0));
        if (location == null || location.getPath().equals("any")) {
            return null;
        }
        if (this.isItemAction(order.action())) {
            ItemStack stack = new ItemStack(BuiltInRegistries.ITEM.get(location));
            return stack.isEmpty() ? null : stack.getHoverName();
        }
        if (this.isEntityAction(order.action())) {
            return BuiltInRegistries.ENTITY_TYPE.get(location).getDescription();
        }
        return null;
    }

    private String formatTime(long ticks) {
        int seconds = (int) (ticks / 20);
        return String.format("%02d:%02d", seconds / 60, seconds % 60);
    }

    private void drawScaledText(GuiGraphics graphics, String text, int x, int y, int color, float scale) {
        graphics.pose().pushPose();
        graphics.pose().translate(x, y, 0.0F);
        graphics.pose().scale(scale, scale, 1.0F);
        graphics.drawString(this.font, text, 0, 0, color, false);
        graphics.pose().popPose();
    }

    private void renderOrderTargets(GuiGraphics graphics, WitchOrderView order, int x, int y) {
        int count = order.targetIds().size();
        if (count == 0) {
            return;
        }
        int available = Math.max(8, this.leftPos + ORDER_X + ORDER_BUTTON_X - 4 - x);
        int[] starts = new int[count];
        int[] widths = new int[count];
        int total = 0;
        for (int i = 0; i < count; i++) {
            boolean visual = this.hasOrderTargetVisual(order, i);
            String text = visual ? this.targetProgress(order, i) : this.targetDetails(order, i);
            starts[i] = total;
            widths[i] = (visual ? 22 : 0) + Math.round(this.font.width(text) * 0.82F);
            total += widths[i] + 14;
        }
        int offset = total > available ? (int) ((System.currentTimeMillis() / 50L) % total) : 0;
        graphics.enableScissor(x, y - 4, x + available, y + 15);
        for (int pass = 0; pass < (total > available ? 2 : 1); pass++) {
            for (int i = 0; i < count; i++) {
                int segmentX = x + starts[i] - offset + pass * total;
                if (segmentX + widths[i] >= x && segmentX <= x + available) {
                    this.renderOrderTargetSegment(graphics, order, i, segmentX, y);
                }
            }
        }
        graphics.disableScissor();
    }

    private void renderOrderTargetSegment(GuiGraphics graphics, WitchOrderView order, int index, int x, int y) {
        boolean visual = this.hasOrderTargetVisual(order, index);
        String text = visual ? this.targetProgress(order, index) : this.targetDetails(order, index);
        if (visual) {
            this.renderOrderTarget(graphics, order, index, x, y);
        }
        this.drawScaledText(graphics, text, visual ? x + 22 : x, y, 0xFFB8A888, 0.82F);
    }

    private boolean hasOrderTargetVisual(WitchOrderView order, int index) {
        ResourceLocation location = ResourceLocation.tryParse(order.targetIds().get(index));
        return location != null && !location.getPath().equals("any")
                && (this.isItemAction(order.action()) || this.isEntityAction(order.action()));
    }

    private boolean renderOrderTarget(GuiGraphics graphics, WitchOrderView order, int index, int x, int y) {
        if (index < 0 || index >= order.targetIds().size()) {
            return false;
        }
        ResourceLocation location = ResourceLocation.tryParse(order.targetIds().get(index));
        if (location == null || location.getPath().equals("any")) {
            return false;
        }
        String action = order.action();
        if (this.isItemAction(action)) {
            return this.renderItemTarget(graphics, location, x, y);
        }
        if (this.isEntityAction(action)) {
            return this.renderEntityTarget(graphics, location, x, y);
        }
        return false;
    }

    private boolean isItemAction(String action) {
        return action.equals("item") || action.equals("fish") || action.equals("consume");
    }

    private boolean isEntityAction(String action) {
        return action.equals("kill") || action.equals("breed") || action.equals("tame") || action.equals("cure");
    }

    private boolean renderItemTarget(GuiGraphics graphics, ResourceLocation location, int x, int y) {
        ItemStack stack = new ItemStack(BuiltInRegistries.ITEM.get(location));
        if (stack.isEmpty()) {
            return false;
        }
        stack.setCount(1);
        graphics.renderItem(stack, x, y - 4);
        return true;
    }

    private boolean renderEntityTarget(GuiGraphics graphics, ResourceLocation location, int x, int y) {
        Level level = Minecraft.getInstance().level;
        if (level == null) {
            return false;
        }
        EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.get(location);
        Entity entity = type.create(level);
        if (entity == null) {
            return false;
        }
        entity.setYRot(210.0F);
        if (entity instanceof LivingEntity living) {
            living.yBodyRot = 210.0F;
            living.yBodyRotO = 210.0F;
            living.yHeadRot = 210.0F;
            living.yHeadRotO = 210.0F;
        }
        float height = Math.max(0.5F, entity.getBbHeight());
        float width = Math.max(0.5F, entity.getBbWidth());
        float scale = 14.0F / Math.max(height, width * 1.4F);
        EntityRenderDispatcher dispatcher = Minecraft.getInstance().getEntityRenderDispatcher();
        graphics.pose().pushPose();
        graphics.pose().translate(x + 8.0F, y + 2.0F, 50.0F);
        graphics.pose().scale(scale, scale, -scale);
        graphics.pose().translate(0.0F, height / 2.0F, 0.0F);
        graphics.pose().mulPose(new Quaternionf().rotateZ((float) Math.PI));
        graphics.pose().mulPose(new Quaternionf().rotateX((float) Math.toRadians(-30.0)));
        Lighting.setupForEntityInInventory();
        dispatcher.setRenderShadow(false);
        try {
            RenderSystem.runAsFancy(() -> dispatcher.render(entity, 0.0, 0.0, 0.0, 0.0F, 1.0F,
                    graphics.pose(), graphics.bufferSource(), 15728880));
            graphics.flush();
        } finally {
            dispatcher.setRenderShadow(true);
            graphics.pose().popPose();
            Lighting.setupFor3DItems();
        }
        return true;
    }

    private void renderOrderButton(GuiGraphics graphics, int x, int y, boolean accept, boolean active, boolean hovered, String labelKey) {
        ResourceLocation texture;
        if (active) {
            texture = accept ? (hovered ? ACCEPT_HIGHLIGHTED : ACCEPT) : (hovered ? DECLINE_HIGHLIGHTED : DECLINE);
        } else {
            texture = accept ? ACCEPT_INACTIVE : DECLINE_INACTIVE;
        }
        graphics.blit(texture, x, y, ORDER_BUTTON_WIDTH, ORDER_BUTTON_HEIGHT, 0, 0, ORDER_BUTTON_WIDTH, active ? ORDER_BUTTON_HEIGHT : 14, ORDER_BUTTON_WIDTH, active ? ORDER_BUTTON_HEIGHT : 14);
        Component label = Component.translatable(labelKey);
        int color = active ? 0xFFFFFF : 0xB8B8B8;
        int width = this.font.width(label);
        float scale = Math.min(0.85F, 30.0F / width);
        graphics.pose().pushPose();
        graphics.pose().translate(x + ORDER_BUTTON_WIDTH / 2.0F, y + (active ? 5.5F : 8.5F), 0.0F);
        graphics.pose().scale(scale, scale, 1.0F);
        graphics.drawString(this.font, label.getVisualOrderText(), -width / 2, -4.5F, color, false);
        graphics.pose().popPose();
    }

    private boolean clickOrderButtons(double mouseX, double mouseY) {
        for (int row = 0; row < ORDER_VISIBLE; row++) {
            int index = this.orderScroll + row;
            if (index >= this.orders.size()) {
                break;
            }
            WitchOrderView order = this.orders.get(index);
            int x = this.leftPos + ORDER_X;
            int y = this.topPos + ORDER_Y + row * ORDER_STEP;
            boolean inAccept = mouseX >= x + ORDER_BUTTON_X && mouseX < x + ORDER_BUTTON_X + ORDER_BUTTON_WIDTH
                    && mouseY >= y + ORDER_ACCEPT_Y && mouseY < y + ORDER_ACCEPT_Y + ORDER_BUTTON_HEIGHT;
            boolean inDecline = mouseX >= x + ORDER_BUTTON_X && mouseX < x + ORDER_BUTTON_X + ORDER_BUTTON_WIDTH
                    && mouseY >= y + ORDER_DECLINE_Y && mouseY < y + ORDER_DECLINE_Y + ORDER_BUTTON_HEIGHT;
            boolean canAccept = !order.accepted() && !order.locked();
            boolean canTurnIn = order.accepted() && !order.locked() && order.complete();
            if (inAccept && (canAccept || canTurnIn)) {
                WitchOrderNetwork.sendAction(this.menu.containerId, index, canTurnIn ? 2 : 0);
                return true;
            }
            if (inDecline && order.accepted() && !order.locked()) {
                WitchOrderNetwork.sendAction(this.menu.containerId, index, 1);
                return true;
            }
        }
        return false;
    }

    private boolean clickOrderScroller(double mouseX, double mouseY) {
        if (this.maxOrderScroll() <= 0) {
            return false;
        }
        int x = this.leftPos + ORDER_SCROLLER_X;
        int top = this.topPos + ORDER_TRACK_Y;
        if (mouseX >= x && mouseX < x + 6 && mouseY >= top && mouseY < top + ORDER_TRACK_HEIGHT) {
            this.orderDragging = true;
            this.dragOrderTo(mouseY);
            return true;
        }
        return false;
    }

    private void dragOrderTo(double mouseY) {
        int top = this.topPos + ORDER_TRACK_Y;
        float ratio = (float) (mouseY - top - SCROLLER_HEIGHT / 2.0F) / (ORDER_TRACK_HEIGHT - SCROLLER_HEIGHT);
        this.orderScroll = Mth.clamp((int) (ratio * this.maxOrderScroll() + 0.5F), 0, this.maxOrderScroll());
    }

    private void setOrdersOpen(boolean open) {
        this.ordersOpen = open;
        this.orderTooltip = null;
        this.orderHoverIndex = -1;
        this.orderHoverStart = 0L;
        this.reputationTooltip = null;
        this.reputationHovering = false;
        this.reputationHoverStart = 0L;
        this.toggleTooltip = null;
        this.toggleHovering = false;
        this.toggleHover = 0.0F;
        this.imageWidth = open ? ORDERS_WIDTH : VILLAGER_WIDTH;
        this.imageHeight = open ? ORDERS_HEIGHT : VILLAGER_HEIGHT;
        this.leftPos = (this.width - this.imageWidth) / 2;
        this.topPos = (this.height - this.imageHeight) / 2;
        this.menu.setOrdersLayout(open);
        this.menu.setTradeSlotsVisible(!open);
        for (int i = 0; i < this.buttons.length; i++) {
            TradeButton tradeButton = this.buttons[i];
            tradeButton.visible = !open;
            tradeButton.setX(this.leftPos + 5);
            tradeButton.setY(this.topPos + 25 + i * ROW_HEIGHT);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        this.dragging = false;
        this.orderDragging = false;
        int left = this.leftPos;
        int top = this.topPos;
        int toggleX = left + 2;
        int toggleY = top + this.toggleY();
        if (mouseX >= toggleX && mouseX < toggleX + TOGGLE_WIDTH
                && mouseY >= toggleY && mouseY < toggleY + TOGGLE_HEIGHT) {
            this.setOrdersOpen(!this.ordersOpen);
            return true;
        }
        if (this.ordersOpen) {
            if (this.clickOrderScroller(mouseX, mouseY)) {
                return true;
            }
            if (this.clickOrderButtons(mouseX, mouseY)) {
                return true;
            }
            return super.mouseClicked(mouseX, mouseY, button);
        }
        if (this.maxScroll() > 0 && mouseX >= left + SCROLLER_X && mouseX < left + SCROLLER_X + 6
                && mouseY >= top + 25 && mouseY <= top + 25 + TRACK_HEIGHT) {
            this.dragging = true;
            this.dragTo(mouseY);
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (this.ordersOpen && this.orderDragging) {
            this.dragOrderTo(mouseY);
            return true;
        }
        if (this.dragging) {
            this.dragTo(mouseY);
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    private void dragTo(double mouseY) {
        int top = this.topPos + 25;
        float ratio = (float) (mouseY - top - SCROLLER_HEIGHT / 2.0F) / (TRACK_HEIGHT - SCROLLER_HEIGHT);
        this.scrollOff = Mth.clamp((int) (ratio * this.maxScroll() + 0.5F), 0, this.maxScroll());
    }

    private void select(int index) {
        if (index < 0 || index >= this.menu.getOffers().size()) {
            return;
        }
        this.shopItem = index;
        this.menu.setSelectionHint(index);
        this.menu.tryMoveItems(index);
        if (this.minecraft != null && this.minecraft.getConnection() != null) {
            this.minecraft.getConnection().send(new ServerboundSelectTradePacket(index));
        }
    }

    private final class TradeButton extends Button {
        private final int row;

        private TradeButton(int x, int y, int row) {
            super(x, y, ROW_WIDTH, ROW_HEIGHT, CommonComponents.EMPTY, b -> select(scrollOff + row), DEFAULT_NARRATION);
            this.row = row;
        }

        @Override
        protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            ResourceLocation texture = scrollOff + this.row == shopItem ? BUTTON_SELECTED : BUTTON;
            graphics.blit(texture, this.getX(), this.getY(), ROW_WIDTH, ROW_HEIGHT, 0, 0, ROW_WIDTH, ROW_HEIGHT, ROW_WIDTH, ROW_HEIGHT);
        }
    }
}
