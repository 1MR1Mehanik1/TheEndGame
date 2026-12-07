package the_end_game.init.item.theory;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import the_end_game.init.InitItem;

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

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        ResourceLocation id = stack.get(InitItem.DATA_THEORY_ID.get());
        if (id != null) { tooltip.add(Component.translatable("item.the_end_game.page_theory.id", id.toString()).withStyle(ChatFormatting.GRAY)); }
        if (isCompleted(stack)) { tooltip.add(Component.translatable("item.the_end_game.page_theory.completed").withStyle(ChatFormatting.GREEN)); }
    }
}
