package the_end_game.init.multiblock;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import the_end_game.handler.util.Handler;
import the_end_game.init.block.table.Table;

import java.util.*;

public record StructurePayload(ResourceLocation id, List<Part> parts) implements CustomPacketPayload {
    public record Part(BlockPos pos, BlockState state, List<Item> items) {
        public Part transform(Rotation rotation, Mirror mirror) {
            BlockPos offset = mirror == Mirror.LEFT_RIGHT ? new BlockPos(-pos.getX(), pos.getY(), pos.getZ()) : pos;
            return new Part(offset.rotate(rotation), state.mirror(mirror).rotate(rotation), items);
        }
    }

    private static final Map<ResourceLocation, StructurePayload> CLIENT = new TreeMap<>();
    public static final Type<StructurePayload> TYPE = new Type<>(Handler.nameID("etericon_structure"));
    public static final StreamCodec<RegistryFriendlyByteBuf, StructurePayload> CODEC = StreamCodec.of(
            (buf, payload) -> {
                buf.writeNullable(payload.id, (out, id) -> out.writeResourceLocation(id));
                Map<BlockState, Integer> palette = new LinkedHashMap<>();
                for (Part part : payload.parts) palette.computeIfAbsent(part.state, key -> palette.size());
                buf.writeCollection(palette.keySet(), (out, state) -> out.writeNbt(NbtUtils.writeBlockState(state)));
                buf.writeCollection(payload.parts, (out, part) -> {
                    out.writeVarInt(part.pos.getX());
                    out.writeVarInt(part.pos.getY());
                    out.writeVarInt(part.pos.getZ());
                    out.writeVarInt(palette.get(part.state));
                    out.writeCollection(part.items, (b, item) -> b.writeVarInt(BuiltInRegistries.ITEM.getId(item)));
                });
            },
            buf -> {
                ResourceLocation id = buf.readNullable(in -> in.readResourceLocation());
                var palette = buf.readList(in -> NbtUtils.readBlockState(BuiltInRegistries.BLOCK.asLookup(), in.readNbt()));
                return new StructurePayload(id, buf.readList(in -> new Part(
                        new BlockPos(in.readVarInt(), in.readVarInt(), in.readVarInt()), palette.get(in.readVarInt()),
                        in.readList(b -> BuiltInRegistries.ITEM.byId(b.readVarInt())))));
            });

    public static StructurePayload of(Multiblock structure) {
        List<Part> parts = new ArrayList<>();
        structure.forEachBlock(BlockPos.ZERO, Rotation.NONE, Mirror.NONE, (pos, state, nbt) -> {
            if (state == null || state.isAir()) return true;
            List<Item> items = new ArrayList<>();
            if (state.getBlock() instanceof Table && nbt != null) {
                var entries = nbt.getList("Entries", Tag.TAG_COMPOUND);
                for (int i = 0; i < Math.min(6, entries.size()); i++) {
                    var id = ResourceLocation.tryParse(entries.getCompound(i).getCompound("Item").getString("id"));
                    if (id != null) BuiltInRegistries.ITEM.getOptional(id).ifPresent(items::add);
                }
            }
            parts.add(new Part(pos.immutable(), state, List.copyOf(items)));
            return true;
        });
        return new StructurePayload(structure.getName(), List.copyOf(parts));
    }

    public static void sync(OnDatapackSyncEvent event) {
        var players = event.getRelevantPlayers().toList();
        if (players.isEmpty()) return;
        var reset = new StructurePayload(null, List.of());
        players.forEach(player -> PacketDistributor.sendToPlayer(player, reset));
        for (var entry : MultiblockRegistry.all().values()) {
            if (entry instanceof Multiblock structure) {
                var payload = of(structure);
                players.forEach(player -> PacketDistributor.sendToPlayer(player, payload));
            }
        }
    }

    public static Map<ResourceLocation, StructurePayload> models() { return Collections.unmodifiableMap(CLIENT); }

    public void handle(IPayloadContext context) {
        context.enqueueWork(() -> {
            if (id == null) CLIENT.clear();
            else CLIENT.put(id, this);
        });
    }

    @Override public Type<StructurePayload> type() { return TYPE; }
}
