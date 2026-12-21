package the_end_game.handler.witch_secret;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Witch;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import the_end_game.handler.witch_secret.trade.WitchMerchant;
import the_end_game.handler.witch_secret.trade.WitchTradeCost;
import the_end_game.handler.witch_secret.trade.WitchTradeOffer;
import the_end_game.handler.witch_secret.trade.WitchTradeOffers;
import the_end_game.init.InitMenu;

public final class WitchMerchantMenu extends AbstractContainerMenu {
    private static final int INGREDIENT_SLOTS = 3;
    private static final int RESULT_SLOT = 3;

    private static final int INVENTORY_START = 4;
    private static final int INVENTORY_END = 31;
    private static final int HOTBAR_START = 31;
    private static final int HOTBAR_END = 40;

    private static final int TRADE_Y = 44;
    private static final int RESULT_Y = 45;
    private static final int[] PAYMENT_X = {133, 156, 179};
    private static final int RESULT_X = 237;

    private final Player player;
    private final WitchMerchant merchant;
    private final SimpleContainer paymentContainer = new SimpleContainer(INGREDIENT_SLOTS);
    private final SimpleContainer resultContainer = new SimpleContainer(1);
    private final List<Optional<WitchTradeCost>> thirdCostItems = new ArrayList<>();
    private WitchTradeOffers offers = new WitchTradeOffers();
    private boolean tradeSlotsVisible = true;
    private int selectedOffer;
    private boolean thirdCostsKnown;
    private int reputation;
    private Vec3 dropPos;

    public WitchMerchantMenu(int containerId, Inventory inventory) { this(containerId, inventory, null); }
    public WitchMerchantMenu(int containerId, Inventory inventory, WitchMerchant merchant) {
        super(InitMenu.WITCH_MERCHANT.get(), containerId);
        this.player = inventory.player;
        this.merchant = merchant;
        this.thirdCostsKnown = merchant != null;

        for (int i = 0; i < INGREDIENT_SLOTS; i++) { this.addSlot(new WitchPaymentSlot(this.paymentContainer, i, PAYMENT_X[i], TRADE_Y)); }
        this.addSlot(new WitchResultSlot(this.resultContainer, 0, RESULT_X));

        for (int row = 0; row < 3; row++) { for (int col = 0; col < 9; col++) { this.addSlot(new Slot(inventory, col + row * 9 + 9, 125 + col * 18, 91 + row * 18)); } }
        for (int col = 0; col < 9; col++) { this.addSlot(new Slot(inventory, col, 125 + col * 18, 149)); }
    }

    public WitchTradeOffers getOffers() { return this.merchant != null ? this.merchant.getOffers() : this.offers; }
    public void setOffers(WitchTradeOffers offers) { this.offers = offers; }

    @Override public boolean stillValid(Player player) { return this.merchant == null ? player == this.player : this.merchant.getTradingPlayer() == player; }
    @Override public boolean canTakeItemForPickAll(ItemStack stack, Slot slot) { return false; }

    public WitchMerchant witchMerchant() { return this.merchant; }
    public Witch witchEntity() { return this.merchant == null ? null : this.merchant.witch(); }

    public void setOrdersLayout(boolean orders) {
        for (int i = INVENTORY_START; i < HOTBAR_END; i++) {
            Slot slot = this.slots.get(i);
            int index = i - INVENTORY_START;
            int x;
            int y;
            if (index < 27) {
                x = (orders ? 27 : 125) + (index % 9) * 18;
                y = (orders ? 164 : 91) + (index / 9) * 18;
            } else {
                x = (orders ? 27 : 125) + (index - 27) * 18;
                y = orders ? 222 : 149;
            }
            Slot moved = new Slot(slot.container, slot.getContainerSlot(), x, y);
            moved.index = i;
            this.slots.set(i, moved);
        }
    }

    public void setTradeSlotsVisible(boolean visible) { this.tradeSlotsVisible = visible; }

    public void setThirdCosts(List<Optional<WitchTradeCost>> costs, int reputation) {
        this.thirdCostItems.clear();
        this.thirdCostItems.addAll(costs);
        this.thirdCostsKnown = true;
        this.reputation = reputation;
    }

    public int reputation() { return this.reputation; }

    public void setSelectionHint(int index) { this.selectedOffer = index; }

    public void tryMoveItems(int index) {
        this.selectedOffer = index;
        if (!(this.player instanceof ServerPlayer)) { return; }
        List<WitchTradeOffer> offers = this.getOffers();
        if (index < 0 || index >= offers.size()) { return; }
        for (int i = 0; i < INGREDIENT_SLOTS; i++) { this.clearSlot(i); }
        List<WitchTradeCost> costs = this.requiredCosts(index);
        for (int i = 0; i < costs.size(); i++) { this.fillPaymentSlot(i, costs.get(i)); }
        this.broadcastFullState();
    }

    public WitchTradeCost thirdCost(int index) {
        if (this.merchant != null) { return this.merchant.thirdCost(index); }
        if (index >= 0 && index < this.thirdCostItems.size()) { return this.thirdCostItems.get(index).orElse(null); }
        return null;
    }

    private boolean hasAllCosts() {
        if (!this.thirdCostsKnown) { return false; }
        List<WitchTradeOffer> offers = this.getOffers();
        if (this.selectedOffer < 0 || this.selectedOffer >= offers.size()) { return false; }
        return offers.get(this.selectedOffer).matches(this.paymentStacks());
    }

    private List<WitchTradeCost> requiredCosts(int index) {
        List<WitchTradeOffer> offers = this.getOffers();
        if (index < 0 || index >= offers.size()) { return List.of(); }
        WitchTradeOffer offer = offers.get(index);
        List<WitchTradeCost> costs = new ArrayList<>(INGREDIENT_SLOTS);
        WitchTradeCost first = offer.cost(0);
        if (first != null) { costs.add(first); }
        WitchTradeCost second = offer.cost(1);
        if (second != null) { costs.add(second); }
        WitchTradeCost third = this.thirdCost(index);
        if (third != null) { costs.add(third); }
        return costs;
    }

    private int[] matchSlots(int index) {
        List<WitchTradeOffer> offers = this.getOffers();
        if (index < 0 || index >= offers.size()) { return null; }
        return offers.get(index).matchSlots(this.paymentStacks());
    }

    private ItemStack[] paymentStacks() {
        ItemStack[] stacks = new ItemStack[INGREDIENT_SLOTS];
        for (int i = 0; i < INGREDIENT_SLOTS; i++) { stacks[i] = this.slots.get(i).getItem(); }
        return stacks;
    }

    private void clearSlot(int slotIndex) {
        Slot slot = this.slots.get(slotIndex);
        ItemStack stack = slot.remove(slot.getMaxStackSize());
        if (!stack.isEmpty()) { this.player.getInventory().placeItemBackInInventory(stack); }
    }

    private void fillPaymentSlot(int slotIndex, WitchTradeCost cost) {
        Slot slot = this.slots.get(slotIndex);
        ItemStack current = slot.getItem();
        if (!current.isEmpty() && !cost.test(current)) {
            this.player.getInventory().placeItemBackInInventory(slot.remove(slot.getMaxStackSize()));
            current = slot.getItem();
        }
        int target = slot.getMaxStackSize(cost.itemStack());
        int need = target - current.getCount();
        if (need < 0) {
            ItemStack excess = current.split(-need);
            this.player.getInventory().placeItemBackInInventory(excess);
            slot.setChanged();
            return;
        }
        for (int i = INVENTORY_START; i < HOTBAR_END && need > 0; i++) {
            ItemStack stack = this.slots.get(i).getItem();
            if (!stack.isEmpty() && cost.test(stack)) {
                int moved = Math.min(need, stack.getCount());
                ItemStack taken = stack.split(moved);
                if (current.isEmpty()) {
                    slot.set(taken);
                    current = taken;
                } else {
                    current.grow(moved);
                    slot.setChanged();
                }
                need -= moved;
                this.slots.get(i).setChanged();
            }
        }
    }

    @Override public void removed(Player player) {
        if (this.dropPos != null && player instanceof ServerPlayer serverPlayer) {
            for (int i = 0; i < INGREDIENT_SLOTS; i++) { this.returnOrDrop(serverPlayer, this.slots.get(i).remove(this.slots.get(i).getMaxStackSize())); }
            this.dropPos = null;
            super.removed(player);
            this.clearTradingPlayer();
            this.returnPaymentSlots(player);
            return;
        }
        super.removed(player);
        this.clearTradingPlayer();
        this.returnPaymentSlots(player);
    }

    private void clearTradingPlayer() {
        if (this.merchant != null) { this.merchant.setTradingPlayer(null); }
    }

    private void returnPaymentSlots(Player player) {
        if (player.level().isClientSide) { return; }
        if (!player.isAlive() || player instanceof ServerPlayer serverPlayer && serverPlayer.hasDisconnected()) {
            for (int i = 0; i < INGREDIENT_SLOTS; i++) {
                ItemStack stack = this.paymentContainer.removeItemNoUpdate(i);
                if (!stack.isEmpty()) { player.drop(stack, false); }
            }
        } else if (player instanceof ServerPlayer) {
            for (int i = 0; i < INGREDIENT_SLOTS; i++) {
                player.getInventory().placeItemBackInInventory(this.paymentContainer.removeItemNoUpdate(i));
            }
        }
    }

    public void setDropPos(Vec3 dropPos) { this.dropPos = dropPos; }
    private void returnOrDrop(ServerPlayer player, ItemStack stack) {
        if (stack.isEmpty()) { return; }
        if (!player.getInventory().add(stack)) { player.level().addFreshEntity(new ItemEntity(player.level(), this.dropPos.x, this.dropPos.y, this.dropPos.z, stack)); }
    }

    @Override public ItemStack quickMoveStack(Player player, int index) {
        if (index == RESULT_SLOT) {
            if (!this.hasAllCosts()) { return ItemStack.EMPTY; }
            Slot slot = this.slots.get(RESULT_SLOT);
            if (slot == null || !slot.hasItem()) { return ItemStack.EMPTY; }
            ItemStack result = slot.getItem().copy();
            if (this.inventorySpace(result) < result.getCount()) { return ItemStack.EMPTY; }
            ItemStack taken = slot.remove(result.getCount());
            this.moveItemStackTo(taken.copy(), INVENTORY_START, HOTBAR_END, true);
            slot.onTake(player, taken);
            return taken;
        }
        if (index >= INVENTORY_START && index < HOTBAR_END) {
            ItemStack moved = this.quickMoveToPayments(this.slots.get(index).getItem());
            if (!moved.isEmpty()) { return moved; }
        }
        return this.quickMoveVanilla(player, index);
    }

    private ItemStack quickMoveVanilla(Player player, int index) {
        ItemStack itemstack = ItemStack.EMPTY;
        Slot slot = this.slots.get(index);
        if (slot != null && slot.hasItem()) {
            ItemStack itemstack1 = slot.getItem();
            itemstack = itemstack1.copy();
            if (index < INGREDIENT_SLOTS) { if (!this.moveItemStackTo(itemstack1, INVENTORY_START, HOTBAR_END, false)) { return ItemStack.EMPTY; } }
            else if (index >= INVENTORY_START && index < INVENTORY_END) { if (!this.moveItemStackTo(itemstack1, HOTBAR_START, HOTBAR_END, false)) { return ItemStack.EMPTY; } }
            else if (index >= HOTBAR_START && index < HOTBAR_END && !this.moveItemStackTo(itemstack1, INVENTORY_START, INVENTORY_END, false)) { return ItemStack.EMPTY; }
            if (itemstack1.isEmpty()) { slot.setByPlayer(ItemStack.EMPTY); } else { slot.setChanged(); }
            if (itemstack1.getCount() == itemstack.getCount()) { return ItemStack.EMPTY; }
            slot.onTake(player, itemstack1);
        }
        return itemstack;
    }

    private int inventorySpace(ItemStack stack) {
        int space = 0;
        for (int i = INVENTORY_START; i < HOTBAR_END; i++) {
            ItemStack slot = this.slots.get(i).getItem();
            if (slot.isEmpty()) { space += stack.getMaxStackSize(); }
            else if (ItemStack.isSameItemSameComponents(slot, stack)) { space += Math.max(0, slot.getMaxStackSize() - slot.getCount()); }
        }
        return space;
    }

    private ItemStack quickMoveToPayments(ItemStack stack) {
        if (stack.isEmpty()) { return ItemStack.EMPTY; }
        List<WitchTradeCost> costs = this.requiredCosts(this.selectedOffer);
        if (costs.isEmpty()) { return ItemStack.EMPTY; }
        ItemStack original = stack.copy();
        for (int costIndex = 0; costIndex < costs.size(); costIndex++) {
            WitchTradeCost cost = costs.get(costIndex);
            if (!cost.test(stack)) { continue; }
            Slot slot = this.slots.get(costIndex);
            ItemStack current = slot.getItem();
            if (!current.isEmpty() && !current.is(stack.getItem())) { continue; }
            int space = slot.getMaxStackSize(stack) - current.getCount();
            if (space <= 0) { continue; }
            int moved = Math.min(space, stack.getCount());
            ItemStack taken = stack.split(moved);
            if (current.isEmpty()) {
                slot.set(taken);
            } else {
                current.grow(moved);
                slot.setChanged();
            }
            return original;
        }
        return ItemStack.EMPTY;
    }

    private boolean hasStock() {
        List<WitchTradeOffer> offers = this.getOffers();
        if (this.selectedOffer < 0 || this.selectedOffer >= offers.size()) { return false; }
        return !offers.get(this.selectedOffer).isOutOfStock();
    }

    private ItemStack pendingResult() {
        if (!this.hasAllCosts() || !this.hasStock()) { return ItemStack.EMPTY; }
        return this.getOffers().get(this.selectedOffer).assemble();
    }

    private void consume(int slotIndex, int count) {
        Slot slot = this.slots.get(slotIndex);
        ItemStack stack = slot.getItem();
        stack.shrink(count);
        if (stack.isEmpty()) { slot.set(ItemStack.EMPTY); }
        slot.setChanged();
    }

    private final class WitchPaymentSlot extends Slot {
        private WitchPaymentSlot(SimpleContainer container, int slot, int x, int y) { super(container, slot, x, y); }

        @Override public boolean isActive() { return tradeSlotsVisible; }
        @Override public boolean mayPickup(Player player) { return tradeSlotsVisible && super.mayPickup(player); }
        @Override public boolean mayPlace(ItemStack stack) { return tradeSlotsVisible && super.mayPlace(stack); }
    }

    private final class WitchResultSlot extends Slot {
        private WitchResultSlot(SimpleContainer container, int slot, int x) { super(container, slot, x, RESULT_Y); }

        @Override public boolean isActive() { return tradeSlotsVisible; }
        @Override public boolean mayPlace(ItemStack stack) { return false; }
        @Override public ItemStack getItem() { return pendingResult(); }
        @Override public boolean mayPickup(Player player) { return tradeSlotsVisible && WitchMerchantMenu.this.merchant != null && hasAllCosts() && hasStock(); }
        @Override public ItemStack remove(int amount) { return pendingResult(); }
        @Override public void onTake(Player player, ItemStack stack) {
            if (WitchMerchantMenu.this.merchant == null || stack.isEmpty()) { return; }
            List<WitchTradeCost> costs = requiredCosts(selectedOffer);
            int[] assignment = matchSlots(selectedOffer);
            if (assignment == null) { return; }
            for (int i = 0; i < costs.size(); i++) { consume(assignment[i], costs.get(i).count()); }
            stack.onCraftedBy(player.level(), player, stack.getCount());
            player.awardStat(Stats.TRADED_WITH_VILLAGER);
            WitchMerchantMenu.this.merchant.notifyTrade(WitchMerchantMenu.this.getOffers().get(WitchMerchantMenu.this.selectedOffer));
        }
    }
}
