package the_end_game.init.item.etericon.network.editor;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import the_end_game.Main;

public record EditorCreateEntryPayload(String id, String title, String chapter, float x, float y, String shape) implements CustomPacketPayload {
    public static final Type<EditorCreateEntryPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Main.MOD_ID, "editor_create_entry"));

    public static final StreamCodec<FriendlyByteBuf, EditorCreateEntryPayload> STREAM_CODEC = StreamCodec.of(
            (buffer, payload) -> {
                buffer.writeUtf(payload.id, 128);
                buffer.writeUtf(payload.title, 256);
                buffer.writeUtf(payload.chapter, 128);
                buffer.writeFloat(payload.x);
                buffer.writeFloat(payload.y);
                buffer.writeUtf(payload.shape, 16);
            },
            buffer -> new EditorCreateEntryPayload(buffer.readUtf(128), buffer.readUtf(256), buffer.readUtf(128), buffer.readFloat(), buffer.readFloat(), buffer.readUtf(16))
    );

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
