package the_end_game.init.block.table_theories.gui;

import java.util.function.Predicate;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.component.CustomData;
import the_end_game.init.item.theory.research.TheoryResearchRegistry;
import the_end_game.init.item.theory.research.TheoryResearch;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.DataSlot;
import the_end_game.init.item.theory.research.TheoryAccess;
import net.minecraft.world.item.*;
import the_end_game.init.*;
import the_end_game.init.item.theory.PageTheory;
import the_end_game.init.block.table_theories.TableTheoriesEntity;

public class TableTheoriesMenu extends AbstractContainerMenu {
    public static final int BLOCK_SLOTS = 12;
    private static final int[] SLOT_X = {5, 26, 46, 5, 129, 149, 169, 188, 129, 149, 169, 188};
    private static final int[] SLOT_Y = {5, 5, 5, 24, 5, 5, 5, 5, 24, 24, 24, 24};
    private final Container container;
    private final Player viewer;
    private ItemStack checkedSheet = ItemStack.EMPTY;
    private final DataSlot restricted = DataSlot.standalone();

    public TableTheoriesMenu(int containerId, Inventory inventory) { this(containerId, inventory, new SimpleContainer(BLOCK_SLOTS)); }

    public TableTheoriesMenu(int containerId, Inventory inventory, Container container) {
        super(InitMenu.TABLE_THEORIES.get(), containerId);
        checkContainerSize(container, BLOCK_SLOTS);
        this.container = container;
        this.viewer = inventory.player;
        addDataSlot(restricted);
        if (container instanceof the_end_game.init.block.table_theories.TableTheoriesEntity table
                && table.getLevel() != null && !table.getLevel().isClientSide()) {
            ItemStack sheet = container.getItem(3);
            if (research(sheet) != null && !PageTheory.isCompleted(sheet)) {
                if (sheet.getCount() > 1) inventory.placeItemBackInInventory(sheet.split(sheet.getCount() - 1));
            }
        }

        for (int i = 0; i < 3; i++) {
            int slot = i;
            this.addSlot(new FilteredSlot(container, slot, SLOT_X[slot], SLOT_Y[slot],
                    stack -> TableTheoriesEntity.supplySlot(stack) == slot));
        }
        this.addSlot(new FilteredSlot(container, 3, SLOT_X[3], SLOT_Y[3], stack -> stack.getItem() instanceof PageTheory && stack.has(InitItem.DATA_THEORY_ID.get())) {
            @Override public int getMaxStackSize() { return 1; }
        });
        for (int i = 4; i < BLOCK_SLOTS; i++) this.addSlot(new Slot(container, i, SLOT_X[i], SLOT_Y[i]));

        for (int row = 0; row < 3; row++) { for (int col = 0; col < 9; col++) { this.addSlot(new Slot(inventory, col + row * 9 + 9, 25 + col * 18, 194 + row * 18)); } }
        for (int col = 0; col < 9; col++) this.addSlot(new Slot(inventory, col, 25 + col * 18, 252));
    }

    @Override public boolean stillValid(Player player) { return this.container.stillValid(player); }

    private static final String PUZZLE = "the_end_game:puzzle";

    private static TheoryResearch research(ItemStack sheet) {
        if (!(sheet.getItem() instanceof PageTheory)) return null;
        return TheoryResearchRegistry.get(sheet.get(InitItem.DATA_THEORY_ID.get()));
    }

    boolean ready() {
        return container.getItem(0).is(Items.PAPER) && container.getItem(1).is(InitItem.INKWELL.get())
                && container.getItem(1).getOrDefault(InitItem.DATA_INK.get(), 0) > 0
                && container.getItem(2).is(InitItem.WRITING_FEATHER.get());
    }

    TheoryPuzzle puzzle() {
        return load(container.getItem(3));
    }

    private static TheoryPuzzle load(ItemStack sheet) {
        CompoundTag tag = sheet.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getCompound(PUZZLE);
        if (tag.isEmpty()) return null;
        int game = tag.getInt("game");
        int level = tag.contains("difficulty") ? tag.getInt("difficulty") : tag.getInt("level") * 5;
        if (game < 0 || game >= TheoryPuzzle.Game.values().length || level < 0 || level > 10) return null;
        boolean legacy = !tag.contains("target");
        TheoryPuzzle p = TheoryPuzzle.restore(TheoryPuzzle.Game.values()[game], level, tag.getInt("seed"), legacy);
        if (!legacy) {
            int[] target = tag.getIntArray("target"), marks = tag.getIntArray("marks");
            if (target.length != p.target.length || marks.length != p.marks.length) return null;
            System.arraycopy(target, 0, p.target, 0, target.length);
            System.arraycopy(marks, 0, p.marks, 0, marks.length);
        }
        int[] cells = tag.getIntArray("cells");
        if (cells.length != p.cells.length) return null;
        System.arraycopy(cells, 0, p.cells, 0, cells.length);
        p.active = tag.getInt("active");
        p.mistakes = tag.getInt("mistakes");
        p.failed = tag.getBoolean("failed");
        p.paid = legacy || tag.getBoolean("paid");
        return p;
    }

    private static void save(ItemStack sheet, TheoryPuzzle p) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("game", p.game.ordinal());
        tag.putInt("difficulty", p.level);
        tag.putInt("seed", p.seed);
        tag.putIntArray("target", p.target);
        tag.putIntArray("marks", p.marks);
        tag.putIntArray("cells", p.cells);
        tag.putInt("active", p.active);
        tag.putInt("mistakes", p.mistakes);
        tag.putBoolean("paid", p.paid);
        CustomData.update(DataComponents.CUSTOM_DATA, sheet, data -> data.put(PUZZLE, tag));
    }

    boolean restricted() { return restricted.get() != 0; }

    @Override public void broadcastChanges() {
        if (viewer instanceof ServerPlayer player) {
            ItemStack sheet = container.getItem(3);
            boolean blocked = sheet.getItem() instanceof PageTheory
                    && !TheoryAccess.allowed(player, sheet.get(InitItem.DATA_THEORY_ID.get()));
            if (blocked && !restricted()) { TheoryAccess.deny(player); }
            restricted.set(blocked ? 1 : 0);
            if (blocked || sheet.isEmpty()) {
                checkedSheet = ItemStack.EMPTY;
            } else if (sheet != checkedSheet) {
                checkedSheet = sheet;
                if (prepare(sheet, player.getRandom())) { container.setItem(3, sheet); }
            }
        }
        super.broadcastChanges();
    }

    private static boolean prepare(ItemStack sheet, net.minecraft.util.RandomSource random) {
        var entry = research(sheet);
        if (sheet.getCount() != 1 || PageTheory.isCompleted(sheet) || entry == null) return false;
        TheoryPuzzle p = load(sheet);
        if (p != null && !p.failed) return false;
        var games = TheoryPuzzle.Game.values();
        save(sheet, p == null ? TheoryPuzzle.create(games[random.nextInt(games.length)], entry.rollDifficulty(random), random.nextInt())
                : p.retry(random.nextInt()));
        return true;
    }

    void play(ServerPlayer player, TheoryMove move) {
        ItemStack sheet = container.getItem(3);
        if (research(sheet) == null || PageTheory.isCompleted(sheet) || sheet.getCount() != 1 || !getCarried().isEmpty()) return;
        if (!TheoryAccess.allowed(player, sheet.get(InitItem.DATA_THEORY_ID.get()))) { return; }
        TheoryPuzzle p = puzzle();
        if (p == null || p.failed || p.seed != move.seed() || move.index() < 0 || move.index() >= p.cells.length) return;
        if (!p.paid && !ready()) return;
        int[] before = p.cells.clone();
        p.move(move.index(), move.right());
        if (java.util.Arrays.equals(before, p.cells)) return;
        if (!p.paid) {
            container.removeItem(0, 1);
            ItemStack ink = container.getItem(1);
            int left = ink.getOrDefault(InitItem.DATA_INK.get(), 0) - 1;
            if (left == 0) container.setItem(1, new ItemStack(Items.GLASS_BOTTLE));
            else ink.set(InitItem.DATA_INK.get(), left);
            ItemStack pen = container.getItem(2);
            pen.hurtAndBreak(1, player.serverLevel(), player, item -> {});
            if (pen.isEmpty()) container.setItem(2, ItemStack.EMPTY);
            p.paid = true;
        }
        if (p.failed) {
            player.displayClientMessage(net.minecraft.network.chat.Component.translatable("gui.the_end_game.theory.failed"), true);
            p = p.retry(player.getRandom().nextInt());
        } else if (p.won()) PageTheory.setCompleted(sheet, true);
        save(sheet, p);
        container.setItem(3, sheet);
        broadcastChanges();
    }

    @Override public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = this.slots.get(index);
        if (slot == null || !slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();

        if (index < BLOCK_SLOTS) { if (!this.moveItemStackTo(stack, BLOCK_SLOTS, this.slots.size(), true)) return ItemStack.EMPTY; }
        else if (stack.getItem() instanceof PageTheory) {
            if (getSlot(3).hasItem() || !getSlot(3).mayPlace(stack)) return ItemStack.EMPTY;
            getSlot(3).setByPlayer(stack.split(1));
        } else if (!this.moveItemStackTo(stack, 0, BLOCK_SLOTS, false)) { return ItemStack.EMPTY; }

        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();

        return copy;
    }

    private static class FilteredSlot extends Slot {
        private final Predicate<ItemStack> filter;

        FilteredSlot(Container container, int slot, int x, int y, Predicate<ItemStack> filter) {
            super(container, slot, x, y);
            this.filter = filter;
        }

        @Override public boolean mayPlace(ItemStack stack) { return this.filter.test(stack); }
    }
}
