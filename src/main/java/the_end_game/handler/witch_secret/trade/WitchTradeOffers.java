package the_end_game.handler.witch_secret.trade;

import java.util.ArrayList;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;

public final class WitchTradeOffers extends ArrayList<WitchTradeOffer> {
    public static final StreamCodec<RegistryFriendlyByteBuf, WitchTradeOffers> STREAM_CODEC = StreamCodec.of(
            (buffer, offers) -> {
                buffer.writeVarInt(offers.size());
                for (WitchTradeOffer offer : offers) { WitchTradeOffer.STREAM_CODEC.encode(buffer, offer); }
            },
            buffer -> {
                int size = buffer.readVarInt();
                WitchTradeOffers offers = new WitchTradeOffers();
                for (int i = 0; i < size; i++) { offers.add(WitchTradeOffer.STREAM_CODEC.decode(buffer)); }
                return offers;
            }
    );

    public WitchTradeOffers copy() {
        WitchTradeOffers copy = new WitchTradeOffers();
        for (WitchTradeOffer offer : this) { copy.add(offer.copy()); }
        return copy;
    }

    public WitchTradeOffers copyForNetwork() {
        WitchTradeOffers copy = new WitchTradeOffers();
        for (WitchTradeOffer offer : this) { copy.add(offer.copyForNetwork()); }
        return copy;
    }
}
