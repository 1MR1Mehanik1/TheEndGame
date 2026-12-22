package the_end_game.init.item.etericon.network.editor;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import the_end_game.Main;

import java.util.ArrayList;
import java.util.List;

public record MoveEntriesPayload(String version, List<ResourceLocation> ids, int dx, int dy) implements CustomPacketPayload {
    public static final Type<MoveEntriesPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Main.MOD_ID, "editor_move_entries"));
    public static final StreamCodec<FriendlyByteBuf, MoveEntriesPayload> CODEC = StreamCodec.of(
            (buffer, payload) -> {
                buffer.writeUtf(payload.version, 128);
                buffer.writeCollection(payload.ids, (out, id) -> out.writeUtf(id.toString(), 128));
                buffer.writeVarInt(payload.dx);
                buffer.writeVarInt(payload.dy);
            },
            buffer -> new MoveEntriesPayload(buffer.readUtf(128),
                    buffer.readCollection(FriendlyByteBuf.limitValue(ArrayList::new, 1024), in -> ResourceLocation.parse(in.readUtf(128))),
                    buffer.readVarInt(), buffer.readVarInt()));

    @Override public Type<MoveEntriesPayload> type() { return TYPE; }
}
