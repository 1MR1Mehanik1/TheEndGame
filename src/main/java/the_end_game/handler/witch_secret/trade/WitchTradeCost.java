package the_end_game.handler.witch_secret.trade;

import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentPredicate;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public record WitchTradeCost(Holder<Item> item, int count, DataComponentPredicate components) {
    public static final StreamCodec<RegistryFriendlyByteBuf, WitchTradeCost> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.holderRegistry(Registries.ITEM), WitchTradeCost::item,
            ByteBufCodecs.VAR_INT, WitchTradeCost::count,
            DataComponentPredicate.STREAM_CODEC, WitchTradeCost::components,
            WitchTradeCost::new
    );
    public static final StreamCodec<RegistryFriendlyByteBuf, Optional<WitchTradeCost>> OPTIONAL_STREAM_CODEC = STREAM_CODEC.apply(ByteBufCodecs::optional);

    public ItemStack itemStack() { return new ItemStack(this.item, this.count, this.components.asPatch()); }
    public boolean test(ItemStack stack) { return stack.is(this.item) && this.components.test(stack); }
    public WitchTradeCost withCount(int count) { return new WitchTradeCost(this.item, count, this.components); }
}
