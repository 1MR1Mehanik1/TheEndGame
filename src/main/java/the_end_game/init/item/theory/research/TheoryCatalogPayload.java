package the_end_game.init.item.theory.research;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import the_end_game.handler.util.Handler;
import the_end_game.init.item.theory.research.TheoryResearchRegistry.Research;

import java.util.List;

public record TheoryCatalogPayload(List<Research> entries) implements CustomPacketPayload {
    public static final Type<TheoryCatalogPayload> TYPE = new Type<>(Handler.nameID("theory_catalog"));
    public static final StreamCodec<RegistryFriendlyByteBuf, TheoryCatalogPayload> CODEC = StreamCodec.of(
            (buf, payload) -> buf.writeCollection(payload.entries(), (out, entry) -> {
                out.writeResourceLocation(entry.id());
                out.writeFloat(entry.chance());
                out.writeVarInt(entry.minDifficulty());
                out.writeVarInt(entry.maxDifficulty());
                out.writeBoolean(entry.block());
                out.writeNullable(entry.icon(), (b, id) -> b.writeResourceLocation(id));
            }),
            buf -> new TheoryCatalogPayload(buf.readList(in -> new Research(in.readResourceLocation(), in.readFloat(),
                    in.readVarInt(), in.readVarInt(), in.readBoolean(), in.readNullable(b -> b.readResourceLocation())))));

    @Override public Type<TheoryCatalogPayload> type() { return TYPE; }

    public void handle(IPayloadContext context) {
        context.enqueueWork(() -> TheoryResearchRegistry.updateClient(entries));
    }
}
