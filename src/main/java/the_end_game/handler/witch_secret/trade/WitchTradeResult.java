package the_end_game.handler.witch_secret.trade;

import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public record WitchTradeResult(Holder<Item> item, int count, DataComponentPatch components) {
    public static final StreamCodec<RegistryFriendlyByteBuf, WitchTradeResult> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.holderRegistry(Registries.ITEM), WitchTradeResult::item,
            ByteBufCodecs.VAR_INT, WitchTradeResult::count,
            DataComponentPatch.STREAM_CODEC, WitchTradeResult::components,
            WitchTradeResult::new
    );

    public ItemStack itemStack() { return new ItemStack(this.item, this.count, this.components); }
}
