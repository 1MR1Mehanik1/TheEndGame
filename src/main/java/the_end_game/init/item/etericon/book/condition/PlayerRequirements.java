package the_end_game.init.item.etericon.book.condition;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import the_end_game.init.item.etericon.book.BookCatalog;
import the_end_game.init.item.etericon.book.BookProgress;
import the_end_game.init.item.etericon.book.UnlockCondition;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class PlayerRequirements {
    private PlayerRequirements() {}

    public static void refresh(ServerPlayer player, BookCatalog catalog, BookProgress progress) {
        Set<ResourceLocation> earned = new HashSet<>();
        for (ResourceLocation id : catalog.advancementIds()) {
            var goal = player.server.getAdvancements().get(id);
            if (goal != null && player.getAdvancements().getOrStartProgress(goal).isDone()) { earned.add(id); }
        }
        Map<ResourceLocation, Integer> items = new HashMap<>();
        for (ItemStack stack : player.getInventory().items) {
            if (!stack.isEmpty()) { items.merge(BuiltInRegistries.ITEM.getKey(stack.getItem()), stack.getCount(), Integer::sum); }
        }
        progress.updateRequirements(earned, items);
    }

    public static void consumeItems(ServerPlayer player, List<UnlockCondition> conditions) {
        for (UnlockCondition condition : conditions) {
            if (!(condition instanceof UnlockCondition.Item item)) { continue; }
            int remaining = item.count();
            for (ItemStack stack : player.getInventory().items) {
                if (stack.isEmpty() || !BuiltInRegistries.ITEM.getKey(stack.getItem()).equals(item.item())) { continue; }
                int taken = Math.min(remaining, stack.getCount());
                stack.shrink(taken);
                remaining -= taken;
                if (remaining == 0) { break; }
            }
            player.getInventory().setChanged();
        }
    }
}
