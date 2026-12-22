package the_end_game.init.block.table_theories.gui;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import the_end_game.handler.util.Handler;

public record TheoryMove(int menuId, int seed, int index, boolean right) implements CustomPacketPayload {

    public static final Type<TheoryMove> TYPE = new Type<>(Handler.nameID("theory_move"));
    public static final StreamCodec<RegistryFriendlyByteBuf, TheoryMove> CODEC = StreamCodec.of(
            (buf, move) -> {
                buf.writeVarInt(move.menuId);
                buf.writeInt(move.seed);
                buf.writeVarInt(move.index);
                buf.writeBoolean(move.right);
            },
            buf -> new TheoryMove(buf.readVarInt(), buf.readInt(), buf.readVarInt(), buf.readBoolean()));

    @Override public Type<TheoryMove> type() { return TYPE; }

    public void handle(IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player && !player.isSpectator()
                    && player.containerMenu instanceof TableTheoriesMenu menu
                    && menu.containerId == menuId && menu.stillValid(player)) menu.play(player, this);
        });
    }
}
