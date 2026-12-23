package the_end_game.init.item.etericon.network.editor;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import the_end_game.Main;

public record EditPagesPayload(ResourceLocation entry, String version, String data) implements CustomPacketPayload {
    public static final int LIMIT = 240000;
    public static final Type<EditPagesPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Main.MOD_ID, "editor_pages"));
    public static final StreamCodec<FriendlyByteBuf, EditPagesPayload> CODEC = StreamCodec.of(
            (out, p) -> {
                out.writeResourceLocation(p.entry);
                out.writeUtf(p.version, 128);
                out.writeUtf(p.data, LIMIT);
            },
            in -> new EditPagesPayload(in.readResourceLocation(), in.readUtf(128), in.readUtf(LIMIT)));

    @Override public Type<EditPagesPayload> type() { return TYPE; }
}
