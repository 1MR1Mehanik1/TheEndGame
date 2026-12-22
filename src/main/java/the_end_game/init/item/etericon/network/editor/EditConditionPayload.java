package the_end_game.init.item.etericon.network.editor;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import the_end_game.handler.util.Handler;

public record EditConditionPayload(ResourceLocation entry, String version, int stage, int index, int count,
                                   boolean kill, String data, int request) implements CustomPacketPayload {
    public static final Type<EditConditionPayload> TYPE = new Type<>(Handler.nameID("edit_condition"));
    public static final int LIMIT = 12000;
    public static final StreamCodec<RegistryFriendlyByteBuf, EditConditionPayload> CODEC = StreamCodec.of(
            (out, message) -> {
                out.writeResourceLocation(message.entry);
                out.writeUtf(message.version, 64);
                out.writeVarInt(message.stage);
                out.writeVarInt(message.index);
                out.writeVarInt(message.count);
                out.writeBoolean(message.kill);
                out.writeUtf(message.data, LIMIT);
                out.writeInt(message.request);
            },
            in -> new EditConditionPayload(in.readResourceLocation(), in.readUtf(64), in.readVarInt(), in.readVarInt(),
                    in.readVarInt(), in.readBoolean(), in.readUtf(LIMIT), in.readInt()));

    public EditConditionPayload reply(String result) {
        return new EditConditionPayload(entry, version, stage, index, count, kill, result, request);
    }

    @Override public Type<EditConditionPayload> type() { return TYPE; }
}
