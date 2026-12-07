package the_end_game.handler.witch_trade;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.MerchantContainer;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.inventory.MerchantResultSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.Merchant;
import net.minecraft.world.item.trading.MerchantOffer;
import the_end_game.init.InitMenu;

public final class WitchMerchantMenu extends MerchantMenu {
    private static final int THIRD_SLOT = 39;

    private final Player player;
    private final Merchant merchant;
    private final SimpleContainer thirdContainer = new SimpleContainer(1);
    private final List<ItemStack> thirdCostItems = new ArrayList<>();
    private Slot thirdSlot;
    private int selectedOffer;
    private boolean thirdCostsKnown;
    private int reputation;

    public WitchMerchantMenu(int containerId, Inventory inventory) {
        super(containerId, inventory);
        this.player = inventory.player;
        this.merchant = null;
        this.repositionPaymentSlots();
        this.addThirdSlot();
        Slot old = this.slots.get(2);
        WitchResultSlot resultSlot = new WitchResultSlot(this.player, null, (MerchantContainer) old.container, 237);
        resultSlot.index = 2;
        this.slots.set(2, resultSlot);
        this.shiftPlayerSlots();
    }

    public WitchMerchantMenu(int containerId, Inventory inventory, Merchant merchant) {
        super(containerId, inventory, merchant);
        this.player = inventory.player;
        this.merchant = merchant;
        this.thirdCostsKnown = merchant instanceof WitchMerchant;
        this.repositionPaymentSlots();
        this.addThirdSlot();
        Slot old = this.slots.get(2);
        WitchResultSlot resultSlot = new WitchResultSlot(this.player, merchant, (MerchantContainer) old.container, 237);
        resultSlot.index = 2;
        this.slots.set(2, resultSlot);
        this.shiftPlayerSlots();
    }

    @Override
    public MenuType<?> getType() {
        return InitMenu.WITCH_MERCHANT.get();
    }

    private void repositionPaymentSlots() {
        Slot first = this.slots.get(0);
        Slot second = this.slots.get(1);
        Slot firstSlot = new Slot(first.container, first.getContainerSlot(), 133, 44);
        firstSlot.index = 0;
        Slot secondSlot = new Slot(second.container, second.getContainerSlot(), 156, 44);
        secondSlot.index = 1;
        this.slots.set(0, firstSlot);
        this.slots.set(1, secondSlot);
    }

    private void addThirdSlot() {
        this.thirdSlot = new Slot(this.thirdContainer, 0, 179, 44) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                ItemCost cost = thirdCost(selectedOffer);
                return cost == null || cost.test(stack);
            }
        };
        this.addSlot(this.thirdSlot);
        this.thirdSlot.index = 39;
    }

    private void shiftPlayerSlots() {
        for (int i = 3; i < 39; i++) {
            Slot slot = this.slots.get(i);
            Slot moved = new Slot(slot.container, slot.getContainerSlot(), slot.x + 17, slot.y + 7);
            moved.index = i;
            this.slots.set(i, moved);
        }
    }

    public WitchMerchant witchMerchant() {
        return this.merchant instanceof WitchMerchant witchMerchant ? witchMerchant : null;
    }

    public net.minecraft.world.entity.monster.Witch witchEntity() {
        WitchMerchant merchant = witchMerchant();
        return merchant == null ? null : merchant.witch();
    }

    public void setOrdersLayout(boolean orders) {
        for (int i = 3; i < 39; i++) {
            Slot slot = this.slots.get(i);
            int index = i - 3;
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

    public void setTradeSlotsVisible(boolean visible) {
        int firstX = visible ? 133 : -10000;
        int secondX = visible ? 156 : -10000;
        int resultX = visible ? 237 : -10000;
        int thirdX = visible ? 179 : -10000;
        Slot first = this.slots.get(0);
        Slot firstSlot = new Slot(first.container, first.getContainerSlot(), firstX, 44);
        firstSlot.index = 0;
        this.slots.set(0, firstSlot);
        Slot second = this.slots.get(1);
        Slot secondSlot = new Slot(second.container, second.getContainerSlot(), secondX, 44);
        secondSlot.index = 1;
        this.slots.set(1, secondSlot);
        Slot oldResult = this.slots.get(2);
        WitchResultSlot resultSlot = new WitchResultSlot(this.player, this.merchant, (MerchantContainer) oldResult.container, resultX);
        resultSlot.index = 2;
        this.slots.set(2, resultSlot);
        Slot third = new Slot(this.thirdContainer, 0, thirdX, 44) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                ItemCost cost = thirdCost(selectedOffer);
                return cost == null || cost.test(stack);
            }
        };
        third.index = THIRD_SLOT;
        this.thirdSlot = third;
        this.slots.set(THIRD_SLOT, third);
    }

    public void setThirdCosts(List<ItemStack> costs, int reputation) {
        this.thirdCostItems.clear();
        this.thirdCostItems.addAll(costs);
        this.thirdCostsKnown = true;
        this.reputation = reputation;
    }

    public int reputation() {
        return this.reputation;
    }

    @Override
    public void setSelectionHint(int index) {
        this.selectedOffer = index;
        super.setSelectionHint(index);
    }

    @Override
    public void tryMoveItems(int index) {
        this.selectedOffer = index;
        super.setSelectionHint(index);
        if (!(this.player instanceof ServerPlayer)) {
            return;
        }
        List<MerchantOffer> offers = this.getOffers();
        if (index < 0 || index >= offers.size()) {
            return;
        }
        MerchantOffer offer = offers.get(index);
        this.fillPaymentSlot(0, new ItemCost(offer.getCostA().getItem(), offer.getCostA().getCount()));
        offer.getItemCostB().ifPresent(cost -> this.fillPaymentSlot(1, cost));
        this.fillThirdSlot(index);
    }

    @Override
    public void slotsChanged(Container container) {
        super.slotsChanged(container);
        if (this.player instanceof ServerPlayer) {
            if (!this.hasAllCosts()) {
                int match = this.findMatchingOffer();
                if (match >= 0 && match != this.selectedOffer) {
                    this.selectedOffer = match;
                    super.setSelectionHint(match);
                }
            }
            this.broadcastChanges();
        }
    }

    private int findMatchingOffer() {
        List<MerchantOffer> offers = this.getOffers();
        for (int i = 0; i < offers.size(); i++) {
            if (this.matchesOffer(i)) {
                return i;
            }
        }
        return -1;
    }

    private boolean matchesOffer(int index) {
        List<MerchantOffer> offers = this.getOffers();
        if (index < 0 || index >= offers.size()) {
            return false;
        }
        MerchantOffer offer = offers.get(index);
        if (!this.matches(offer.getCostA(), this.slots.get(0).getItem())
                || !this.matches(offer.getCostB(), this.slots.get(1).getItem())) {
            return false;
        }
        ItemCost third = this.thirdCost(index);
        if (third == null) {
            return true;
        }
        ItemStack stack = this.thirdContainer.getItem(0);
        return third.test(stack) && stack.getCount() >= third.count();
    }

    public ItemCost thirdCost(int index) {
        if (this.merchant instanceof WitchMerchant witchMerchant) {
            return witchMerchant.thirdCost(index);
        }
        if (index >= 0 && index < this.thirdCostItems.size()) {
            ItemStack stack = this.thirdCostItems.get(index);
            if (!stack.isEmpty()) {
                return new ItemCost(stack.getItem(), stack.getCount());
            }
        }
        return null;
    }

    private boolean hasThirdCost() {
        if (!this.thirdCostsKnown) {
            return false;
        }
        ItemCost cost = thirdCost(this.selectedOffer);
        if (cost == null) {
            return true;
        }
        ItemStack stack = this.thirdContainer.getItem(0);
        return cost.test(stack) && stack.getCount() >= cost.count();
    }

    private boolean hasAllCosts() {
        List<MerchantOffer> offers = this.getOffers();
        if (this.selectedOffer < 0 || this.selectedOffer >= offers.size()) {
            return false;
        }
        MerchantOffer offer = offers.get(this.selectedOffer);
        return matches(offer.getCostA(), this.slots.get(0).getItem())
                && matches(offer.getCostB(), this.slots.get(1).getItem())
                && this.hasThirdCost();
    }

    private boolean matches(ItemStack required, ItemStack actual) {
        return required.isEmpty()
                || (!actual.isEmpty() && actual.is(required.getItem()) && actual.getCount() >= required.getCount());
    }

    private void fillPaymentSlot(int slotIndex, ItemCost cost) {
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
        for (int i = 3; i < 39 && need > 0; i++) {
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

    private void fillThirdSlot(int index) {
        ItemCost cost = thirdCost(index);
        if (cost == null) {
            this.returnThird();
            return;
        }
        ItemStack current = this.thirdContainer.getItem(0);
        if (!current.isEmpty() && !cost.test(current)) {
            this.returnThird();
            current = this.thirdContainer.getItem(0);
        }
        int target = this.thirdSlot.getMaxStackSize(cost.itemStack());
        int need = target - current.getCount();
        if (need < 0) {
            ItemStack excess = current.split(-need);
            this.player.getInventory().placeItemBackInInventory(excess);
            this.syncThirdSlot();
            return;
        }
        for (int i = 3; i < 39 && need > 0; i++) {
            ItemStack stack = this.slots.get(i).getItem();
            if (!stack.isEmpty() && cost.test(stack)) {
                int moved = Math.min(need, stack.getCount());
                ItemStack taken = stack.split(moved);
                if (current.isEmpty()) {
                    this.thirdContainer.setItem(0, taken);
                    current = taken;
                } else {
                    current.grow(moved);
                    this.thirdContainer.setChanged();
                }
                need -= moved;
                this.slots.get(i).setChanged();
            }
        }
        this.syncThirdSlot();
    }

    private void returnThird() {
        ItemStack stack = this.thirdContainer.removeItemNoUpdate(0);
        if (!stack.isEmpty()) {
            this.player.getInventory().placeItemBackInInventory(stack);
        }
        this.syncThirdSlot();
    }

    private void syncThirdSlot() {
        if (this.player instanceof ServerPlayer serverPlayer) {
            serverPlayer.connection.send(new ClientboundContainerSetSlotPacket(
                    this.containerId, this.incrementStateId(), THIRD_SLOT, this.thirdContainer.getItem(0)));
        }
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        if (player instanceof ServerPlayer) {
            this.returnThird();
        }
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (index == 2) {
            if (!this.hasAllCosts()) {
                return ItemStack.EMPTY;
            }
            Slot slot = this.slots.get(2);
            if (slot == null || !slot.hasItem()) {
                return ItemStack.EMPTY;
            }
            ItemStack result = slot.getItem().copy();
            ItemStack moving = result.copy();
            if (!this.moveItemStackTo(moving, 3, 39, true)) {
                return ItemStack.EMPTY;
            }
            int moved = result.getCount() - moving.getCount();
            if (moved <= 0) {
                return ItemStack.EMPTY;
            }
            ItemStack taken = slot.remove(moved);
            slot.onTake(player, taken);
            return taken;
        }
        if (index == THIRD_SLOT) {
            Slot slot = this.slots.get(index);
            if (slot == null || !slot.hasItem()) {
                return ItemStack.EMPTY;
            }
            ItemStack original = slot.getItem().copy();
            ItemStack moved = slot.getItem();
            if (!this.moveItemStackTo(moved, 3, 39, true)) {
                return ItemStack.EMPTY;
            }
            if (moved.isEmpty()) {
                slot.setByPlayer(ItemStack.EMPTY);
            } else {
                slot.setChanged();
            }
            return original;
        }
        return super.quickMoveStack(player, index);
    }

    private boolean hasStock() {
        List<MerchantOffer> offers = this.getOffers();
        if (this.selectedOffer < 0 || this.selectedOffer >= offers.size()) {
            return false;
        }
        return !offers.get(this.selectedOffer).isOutOfStock();
    }

    private final class WitchResultSlot extends MerchantResultSlot {
        private WitchResultSlot(Player player, Merchant merchant, MerchantContainer container, int x) {
            super(player, merchant, container, 2, x, 45);
        }

        @Override
        public ItemStack getItem() {
            return hasAllCosts() && hasStock() ? super.getItem() : ItemStack.EMPTY;
        }

        @Override
        public boolean mayPickup(Player player) {
            return super.mayPickup(player) && hasAllCosts() && hasStock();
        }

        @Override
        public void onTake(Player player, ItemStack stack) {
            if (WitchMerchantMenu.this.merchant == null) {
                return;
            }
            ItemCost cost = thirdCost(selectedOffer);
            super.onTake(player, stack);
            if (cost != null) {
                WitchMerchantMenu.this.thirdContainer.getItem(0).shrink(cost.count());
                WitchMerchantMenu.this.syncThirdSlot();
            }
        }
    }
}
