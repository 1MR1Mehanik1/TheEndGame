package the_end_game.handler.witch_secret.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import the_end_game.Main;
import the_end_game.handler.witch_secret.trade.WitchTradeOffers;

public record WitchTradeOffersPayload(int containerId, WitchTradeOffers offers) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<WitchTradeOffersPayload> TYPE = new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Main.MOD_ID, "witch_trade_offers"));

    public static final StreamCodec<RegistryFriendlyByteBuf, WitchTradeOffersPayload> STREAM_CODEC = StreamCodec.of(
            (buffer, payload) -> {
                buffer.writeVarInt(payload.containerId());
                WitchTradeOffers.STREAM_CODEC.encode(buffer, payload.offers());
            },
            buffer -> new WitchTradeOffersPayload(buffer.readVarInt(), WitchTradeOffers.STREAM_CODEC.decode(buffer))
    );

    @Override public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
