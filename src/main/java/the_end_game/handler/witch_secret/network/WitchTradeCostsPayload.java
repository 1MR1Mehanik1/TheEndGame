package the_end_game.handler.witch_secret.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import the_end_game.Main;
import the_end_game.handler.witch_secret.trade.WitchTradeCost;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public record WitchTradeCostsPayload(int containerId, List<Optional<WitchTradeCost>> costs, int reputation) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<WitchTradeCostsPayload> TYPE = new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Main.MOD_ID, "witch_trade_costs"));

    public static final StreamCodec<RegistryFriendlyByteBuf, WitchTradeCostsPayload> STREAM_CODEC = StreamCodec.of(
            (buffer, payload) -> {
                buffer.writeVarInt(payload.containerId());
                buffer.writeVarInt(payload.costs().size());
                for (Optional<WitchTradeCost> cost : payload.costs()) { WitchTradeCost.OPTIONAL_STREAM_CODEC.encode(buffer, cost); }
                buffer.writeInt(payload.reputation());
            },
            buffer -> {
                int containerId = buffer.readVarInt();
                int size = buffer.readVarInt();
                List<Optional<WitchTradeCost>> costs = new ArrayList<>(size);
                for (int i = 0; i < size; i++) { costs.add(WitchTradeCost.OPTIONAL_STREAM_CODEC.decode(buffer)); }
                int reputation = buffer.readInt();
                return new WitchTradeCostsPayload(containerId, List.copyOf(costs), reputation);
            }
    );

    @Override public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
