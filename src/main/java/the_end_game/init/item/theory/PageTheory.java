package the_end_game.init.item.theory;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import the_end_game.init.InitItem;
import the_end_game.init.item.etericon.EtericonApi;
import the_end_game.init.item.theory.research.TheoryAccess;

import java.util.List;

public class PageTheory extends Item {
    public PageTheory(Properties properties) { super(properties); }

    public static boolean isCompleted(ItemStack stack) { return stack.getOrDefault(InitItem.DATA_THEORY_COMPLETED.get(), false); }
    public static void setCompleted(ItemStack stack, boolean completed) {
        if (completed) { stack.set(InitItem.DATA_THEORY_COMPLETED.get(), true); }
        else { stack.remove(InitItem.DATA_THEORY_COMPLETED.get()); }
    }

    public static String nameKey(ResourceLocation id) { return "theory." + id.getNamespace() + "." + id.getPath(); }
    @Override public Component getName(ItemStack stack) {
        ResourceLocation id = stack.get(InitItem.DATA_THEORY_ID.get());
        if (id == null) return super.getName(stack);
        return Component.translatableWithFallback(nameKey(id), super.getName(stack).getString());
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        ResourceLocation id = stack.get(InitItem.DATA_THEORY_ID.get());
        if (id == null || !isCompleted(stack)) { return InteractionResultHolder.pass(stack); }

        if (player instanceof ServerPlayer serverPlayer) {
            if (!TheoryAccess.allowed(serverPlayer, id)) {
                TheoryAccess.deny(serverPlayer);
                return InteractionResultHolder.fail(stack);
            }
            Component name = Component.translatableWithFallback(nameKey(id), id.getPath());
            if (EtericonApi.getProgress(serverPlayer).completedTheories().contains(id)) {
                player.displayClientMessage(Component.translatable("item.the_end_game.page_theory.known", name), true);
            } else {
                EtericonApi.completeTheory(serverPlayer, id);
                stack.consume(1, player);
                player.displayClientMessage(Component.translatable("item.the_end_game.page_theory.learned", name), true);
            }
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        ResourceLocation id = stack.get(InitItem.DATA_THEORY_ID.get());
        if (id != null) { tooltip.add(Component.translatable("item.the_end_game.page_theory.id", id.toString()).withStyle(ChatFormatting.GRAY)); }
        if (id != null && isCompleted(stack)) { tooltip.add(Component.translatable("item.the_end_game.page_theory.completed").withStyle(ChatFormatting.GREEN)); }
    }
}
