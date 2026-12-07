package the_end_game.handler.witch_trade;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import the_end_game.Main;

public record WitchOrderActionPayload(int containerId, int index, int action) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<WitchOrderActionPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Main.MOD_ID, "witch_order_action"));

    public static final StreamCodec<RegistryFriendlyByteBuf, WitchOrderActionPayload> STREAM_CODEC = StreamCodec.of(
            (buffer, payload) -> {
                buffer.writeVarInt(payload.containerId());
                buffer.writeVarInt(payload.index());
                buffer.writeVarInt(payload.action());
            },
            buffer -> new WitchOrderActionPayload(buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt())
    );

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
