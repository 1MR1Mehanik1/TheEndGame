package the_end_game.init.item.theory.research;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import the_end_game.init.InitItem;
import the_end_game.init.item.etericon.EtericonApi;
import the_end_game.init.item.etericon.book.BookManager;
import the_end_game.init.item.etericon.book.condition.EntryAccess;
import the_end_game.init.item.theory.PageTheory;

public final class TheoryAccess {
    private TheoryAccess() {}

    public static boolean allowed(ServerPlayer player, ResourceLocation id) {
        return EntryAccess.theoryReached(BookManager.getOrJavaOnly(), EtericonApi.getProgress(player), id);
    }

    static boolean canCreate(ServerPlayer player, ResourceLocation id, boolean notify) {
        var progress = EtericonApi.getProgress(player);
        if (progress.completedTheories().contains(id)) {
            if (!notify) return false;
            Component name = Component.translatableWithFallback(PageTheory.nameKey(id), id.getPath());
            player.displayClientMessage(Component.translatable("item.the_end_game.page_theory.known", name), true);
            return false;
        }
        if (!EntryAccess.needsTheory(BookManager.getOrJavaOnly(), progress, id)) {
            if (notify) deny(player);
            return false;
        }
        var inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (stack.is(InitItem.PAGE_THEORY.get()) && id.equals(stack.get(InitItem.DATA_THEORY_ID.get()))) {
                if (notify) player.displayClientMessage(Component.translatable("gui.the_end_game.theory.duplicate"), true);
                return false;
            }
        }
        return true;
    }

    public static void deny(ServerPlayer player) {
        int phrase = player.getRandom().nextInt(5);
        player.displayClientMessage(Component.translatable("gui.the_end_game.theory.locked." + phrase), true);
    }
}
