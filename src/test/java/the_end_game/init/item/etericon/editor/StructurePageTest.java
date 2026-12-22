package the_end_game.init.item.etericon.editor;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import the_end_game.init.item.etericon.book.BookContent;
import the_end_game.init.item.etericon.book.BookEntry;
import the_end_game.init.multiblock.Multiblock;
import the_end_game.init.multiblock.MultiblockRegistry;
import the_end_game.init.multiblock.StructurePayload;

import java.util.List;

public final class StructurePageTest {
    public static void run(RegistryFriendlyByteBuf buffer) {
        var id = ResourceLocation.parse("test:structure");
        var structure = new Multiblock(id, List.of(
                new Multiblock.BlockEntry(BlockPos.ZERO, Blocks.STONE.defaultBlockState(), null),
                new Multiblock.BlockEntry(BlockPos.ZERO.east(), Blocks.GLASS.defaultBlockState(), null)));
        MultiblockRegistry.register(structure);
        var payload = StructurePayload.of(structure);
        StructurePayload.CODEC.encode(buffer, payload);
        var decoded = StructurePayload.CODEC.decode(buffer);
        if (!payload.equals(decoded)) throw new AssertionError(payload + " != " + decoded);
        var glass = payload.parts().stream().filter(p -> p.state().is(Blocks.GLASS)).findFirst().orElseThrow();
        if (!glass.transform(Rotation.CLOCKWISE_90, Mirror.LEFT_RIGHT).pos().equals(BlockPos.ZERO.north()))
            throw new AssertionError("Projection orientation");
        var content = new BookContent.Multiblock(id, List.of(), java.util.Map.of(), '0');
        var json = content.toJson(buffer.registryAccess());
        if (json.has("layers") || !content.equals(BookContent.fromJson(json, buffer.registryAccess())))
            throw new AssertionError("Structure reference");
        var original = BookEntry.builder(id).chapter(id).build();
        if (EntrySettings.apply(original, null, "model_left 0 0 " + id) != null)
            throw new AssertionError("Removed model editor action");
    }
}
