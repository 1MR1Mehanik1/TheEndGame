package the_end_game.init.item.etericon.network.editor;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import the_end_game.Main;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public record MapEditPayload(String version, Action action, ResourceLocation chapter, List<ResourceLocation> entries,
                             List<UUID> objects, ResourceLocation target, int x, int y) implements CustomPacketPayload {
    public enum Action {
        MOVE, PASTE, PASTE_FREE, DELETE, ADD_PARENT, DROP_PARENT, ADD_CHILD, DROP_CHILD, UNDO, REDO, RESIZE, ROTATE, TOGGLE_LINE, CLEAR_CURVE, ALIGN_X, ALIGN_Y, STYLE, TRANSFER, SET_SIZE, SET_ANGLE
    }

    public static final Type<MapEditPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Main.MOD_ID, "editor_batch"));
    public static final StreamCodec<FriendlyByteBuf, MapEditPayload> CODEC = StreamCodec.of(
            (out, edit) -> {
                out.writeUtf(edit.version, 128);
                out.writeEnum(edit.action);
                out.writeResourceLocation(edit.chapter);
                out.writeCollection(edit.entries, (b, id) -> b.writeUtf(id.toString(), 128));
                out.writeCollection(edit.objects, (b, id) -> b.writeUUID(id));
                out.writeNullable(edit.target, FriendlyByteBuf::writeResourceLocation);
                out.writeVarInt(edit.x);
                out.writeVarInt(edit.y);
            },
            in -> new MapEditPayload(in.readUtf(128), in.readEnum(Action.class), in.readResourceLocation(),
                    in.readCollection(FriendlyByteBuf.limitValue(ArrayList::new, 1024), b -> ResourceLocation.parse(b.readUtf(128))),
                    in.readCollection(FriendlyByteBuf.limitValue(ArrayList::new, 1024), b -> b.readUUID()),
                    in.readNullable(FriendlyByteBuf::readResourceLocation), in.readVarInt(), in.readVarInt()));

    @Override public Type<MapEditPayload> type() { return TYPE; }
}
