package the_end_game.handler.witch_trade;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import the_end_game.Main;

public record WitchTradeCostsPayload(int containerId, List<ItemStack> costs, int reputation) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<WitchTradeCostsPayload> TYPE = new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Main.MOD_ID, "witch_trade_costs"));

    public static final StreamCodec<RegistryFriendlyByteBuf, WitchTradeCostsPayload> STREAM_CODEC = StreamCodec.of(
            (buffer, payload) -> {
                buffer.writeVarInt(payload.containerId());
                buffer.writeVarInt(payload.costs().size());
                for (ItemStack stack : payload.costs()) {
                    ItemStack.OPTIONAL_STREAM_CODEC.encode(buffer, stack);
                }
                buffer.writeInt(payload.reputation());
            },
            buffer -> {
                int containerId = buffer.readVarInt();
                int size = buffer.readVarInt();
                List<ItemStack> costs = new ArrayList<>(size);
                for (int i = 0; i < size; i++) {
                    costs.add(ItemStack.OPTIONAL_STREAM_CODEC.decode(buffer));
                }
                int reputation = buffer.readInt();
                return new WitchTradeCostsPayload(containerId, List.copyOf(costs), reputation);
            }
    );

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
