package the_end_game.init.item.etericon.network.dev;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import the_end_game.Main;

public record DevModePayload(boolean enabled) implements CustomPacketPayload {
    public static final Type<DevModePayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Main.MOD_ID, "dev_mode"));

    public static final StreamCodec<FriendlyByteBuf, DevModePayload> STREAM_CODEC = StreamCodec.of(
            (buffer, payload) -> buffer.writeBoolean(payload.enabled),
            buffer -> new DevModePayload(buffer.readBoolean())
    );

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
