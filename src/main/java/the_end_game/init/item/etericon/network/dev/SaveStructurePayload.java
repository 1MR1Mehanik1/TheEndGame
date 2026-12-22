package the_end_game.init.item.etericon.network.dev;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import the_end_game.Main;

public record SaveStructurePayload(BlockPos first, BlockPos second) implements CustomPacketPayload {
    public static final Type<SaveStructurePayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Main.MOD_ID, "save_structure"));

    public static final StreamCodec<FriendlyByteBuf, SaveStructurePayload> STREAM_CODEC = StreamCodec.of(
            (buffer, payload) -> {
                buffer.writeBlockPos(payload.first);
                buffer.writeBlockPos(payload.second);
            },
            buffer -> new SaveStructurePayload(buffer.readBlockPos(), buffer.readBlockPos())
    );

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
