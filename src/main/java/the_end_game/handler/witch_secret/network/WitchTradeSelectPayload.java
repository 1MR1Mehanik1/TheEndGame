package the_end_game.handler.witch_secret.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import the_end_game.Main;

public record WitchTradeSelectPayload(int containerId, int index) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<WitchTradeSelectPayload> TYPE = new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Main.MOD_ID, "witch_trade_select"));

    public static final StreamCodec<RegistryFriendlyByteBuf, WitchTradeSelectPayload> STREAM_CODEC = StreamCodec.of(
            (buffer, payload) -> {
                buffer.writeVarInt(payload.containerId());
                buffer.writeVarInt(payload.index());
            },
            buffer -> new WitchTradeSelectPayload(buffer.readVarInt(), buffer.readVarInt())
    );

    @Override public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
