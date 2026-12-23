package the_end_game.init.item.etericon.network.editor;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import the_end_game.Main;

public record EditorEntryActionPayload(String action, String entryId, String parentId) implements CustomPacketPayload {
    public static final String TEXT = "text";
    public static final String MAP = "map";
    public static final String CONFIGURE = "configure";
    public static final String ADD_PARENT = "add_parent";
    public static final String REMOVE_PARENT = "remove_parent";
    public static final String CLEAR_PARENTS = "clear_parents";
    public static final String SET_THEORY = "set_theory";
    public static final String DELETE = "delete";

    public static final Type<EditorEntryActionPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Main.MOD_ID, "editor_entry_action"));

    public static final StreamCodec<FriendlyByteBuf, EditorEntryActionPayload> STREAM_CODEC = StreamCodec.of(
            (buffer, payload) -> {
                buffer.writeUtf(payload.action, 32);
                buffer.writeUtf(payload.entryId, 128);
                buffer.writeUtf(payload.parentId, 256);
            },
            buffer -> new EditorEntryActionPayload(buffer.readUtf(32), buffer.readUtf(128), buffer.readUtf(256))
    );

    public static EditorEntryActionPayload map(ResourceLocation chapter, String action, int x, int y, String value) {
        return new EditorEntryActionPayload(MAP, chapter.toString(), action + " " + x + " " + y + " " + value);
    }

    public static EditorEntryActionPayload addParent(String entryId, String parentId) {
        return new EditorEntryActionPayload(ADD_PARENT, entryId, parentId == null ? "" : parentId);
    }

    public static EditorEntryActionPayload clearParents(String entryId) {
        return new EditorEntryActionPayload(CLEAR_PARENTS, entryId, "");
    }

    public static EditorEntryActionPayload removeParent(String entryId, String parentId) {
        return new EditorEntryActionPayload(REMOVE_PARENT, entryId, parentId == null ? "" : parentId);
    }

    public static EditorEntryActionPayload setTheory(String entryId, String theoryId) {
        return new EditorEntryActionPayload(SET_THEORY, entryId, theoryId == null ? "" : theoryId);
    }

    public static EditorEntryActionPayload delete(String entryId) {
        return new EditorEntryActionPayload(DELETE, entryId, "");
    }

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
