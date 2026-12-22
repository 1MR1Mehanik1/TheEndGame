package the_end_game.init.block.table_theories;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import the_end_game.Main;
import the_end_game.init.InitBlock;
import the_end_game.init.block.table.TableEntity;
import the_end_game.init.multiblock.Multiblock;
import the_end_game.init.multiblock.MultiblockRegistry;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class TheoryTableAssembly {
    private static final ResourceLocation PATTERN = ResourceLocation.fromNamespaceAndPath(Main.MOD_ID, "selection_1");

    private TheoryTableAssembly() {}

    public static boolean assemble(Level level, BlockPos clicked, Player player) {
        if (level.isClientSide || !(MultiblockRegistry.get(PATTERN) instanceof Multiblock structure)) return false;
        Map<BlockPos, TheoryTablePattern.Surface> surfaces = new HashMap<>();
        var match = TheoryTablePattern.find(structure, clicked, player.getDirection().getOpposite(),
                pos -> surfaces.computeIfAbsent(pos, key -> {
                    if (!level.isLoaded(key) || !level.mayInteract(player, key)
                            || !(level.getBlockEntity(key) instanceof TableEntity table)) return null;
                    return new TheoryTablePattern.Surface(table.getBlockState(), table.getDrops());
                }));
        if (match == null) return false;
        BlockPos master = match.master();
        BlockPos extension = match.extension();
        var primary = surfaces.get(master);
        var secondary = surfaces.get(extension);
        CompoundTag backup = level.getBlockEntity(extension).saveWithoutMetadata(level.registryAccess());
        BlockState result = InitBlock.TABLE_THEORIES.get().defaultBlockState().setValue(TableTheories.FACING, match.facing());
        if (!level.setBlock(extension, result.setValue(TableTheories.EXTENSION, true), Block.UPDATE_ALL)) return false;
        if (!level.setBlock(master, result, Block.UPDATE_ALL)) {
            if (level.setBlock(extension, secondary.state(), Block.UPDATE_ALL)
                    && level.getBlockEntity(extension) instanceof TableEntity restored) {
                restored.loadWithComponents(backup, level.registryAccess());
                restored.setChanged();
                level.sendBlockUpdated(extension, secondary.state(), secondary.state(), Block.UPDATE_CLIENTS);
            } else {
                for (ItemStack stack : secondary.items()) Block.popResource(level, extension, stack);
            }
            return false;
        }
        var target = level.getBlockEntity(master);
        for (var surface : List.of(primary, secondary)) {
            for (ItemStack stack : surface.items()) {
                if (target instanceof TableTheoriesEntity table && table.storeSupply(stack)) continue;
                Block.popResource(level, master, stack);
            }
        }
        return true;
    }

}
