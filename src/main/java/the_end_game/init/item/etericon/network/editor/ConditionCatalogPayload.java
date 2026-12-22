package the_end_game.init.item.etericon.network.editor;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import the_end_game.handler.util.Handler;
import the_end_game.init.item.etericon.book.condition.ResearchConditions.Label;

import java.util.List;

public record ConditionCatalogPayload(List<Label> entries) implements CustomPacketPayload {
    private static volatile List<Label> clientEntries = List.of();
    public static final Type<ConditionCatalogPayload> TYPE = new Type<>(Handler.nameID("etericon_conditions"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ConditionCatalogPayload> CODEC = StreamCodec.of(
            (buf, payload) -> buf.writeCollection(payload.entries(), (out, label) -> {
                out.writeResourceLocation(label.id());
                out.writeBoolean(label.kill());
                out.writeUtf(label.title());
            }),
            buf -> new ConditionCatalogPayload(buf.readList(in -> new Label(in.readResourceLocation(), in.readBoolean(), in.readUtf()))));

    public static List<Label> clientEntries() { return clientEntries; }

    @Override public Type<ConditionCatalogPayload> type() { return TYPE; }

    public void handle(IPayloadContext context) {
        context.enqueueWork(() -> clientEntries = List.copyOf(entries));
    }
}
