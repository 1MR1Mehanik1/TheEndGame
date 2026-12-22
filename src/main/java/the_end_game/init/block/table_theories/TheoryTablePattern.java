package the_end_game.init.block.table_theories;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import the_end_game.init.block.table.Table;
import the_end_game.init.multiblock.Multiblock;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

final class TheoryTablePattern {
    record Surface(BlockState state, List<ItemStack> items) {}
    record Match(BlockPos master, BlockPos extension, Direction facing) {}

    private record Part(BlockPos offset, BlockState state, CompoundTag data) {
        boolean matches(Surface surface) {
            if (surface == null || !surface.state().is(state.getBlock())) return false;
            BlockState actual = surface.state();
            if (state.hasProperty(Table.ROTATION)) actual = actual.setValue(Table.ROTATION, state.getValue(Table.ROTATION));
            return state.equals(actual) && hasItems(data, surface.items());
        }
    }

    static Match find(Multiblock structure, BlockPos clicked, Direction desired, Function<BlockPos, Surface> read) {
        if (structure.getMatchers().size() != 2) return null;
        for (Rotation rotation : Rotation.values()) {
            List<Part> parts = new ArrayList<>(2);
            structure.forEachBlock(BlockPos.ZERO, rotation, Mirror.NONE, (offset, state, data) -> {
                parts.add(new Part(offset, state, data));
                return true;
            });
            Part first = parts.getFirst();
            Part second = parts.getLast();
            BlockPos delta = second.offset().subtract(first.offset());
            if (delta.getY() != 0 || delta.distManhattan(BlockPos.ZERO) != 1) return null;
            Direction side = Direction.fromDelta(delta.getX(), 0, delta.getZ());
            for (int i = 0; i < 2; i++) {
                BlockPos a = i == 0 ? clicked : clicked.relative(side.getOpposite());
                BlockPos b = a.relative(side);
                if (!first.matches(read.apply(a)) || !second.matches(read.apply(b))) continue;
                Direction facing = side.getClockWise();
                boolean swap = facing.getOpposite() == desired || facing.getAxis() != desired.getAxis()
                        && entries(second.data()) > entries(first.data());
                return swap ? new Match(b, a, facing.getOpposite()) : new Match(a, b, facing);
            }
        }
        return null;
    }

    private static int entries(CompoundTag data) {
        return data == null ? 0 : data.getList("Entries", Tag.TAG_COMPOUND).size();
    }

    private static boolean hasItems(CompoundTag data, List<ItemStack> items) {
        if (data == null || !data.contains("Entries", Tag.TAG_LIST)) return false;
        var entries = data.getList("Entries", Tag.TAG_COMPOUND);
        Map<ResourceLocation, Integer> available = new HashMap<>();
        for (ItemStack item : items) {
            available.merge(BuiltInRegistries.ITEM.getKey(item.getItem()), item.getCount(), Integer::sum);
        }
        for (int i = 0; i < entries.size(); i++) {
            var entry = entries.getCompound(i);
            var item = entry.getCompound("Item");
            var id = ResourceLocation.tryParse(item.getString("id"));
            int count = entry.contains("Count") ? entry.getInt("Count") : item.getInt("count");
            if (id == null || count <= 0 || available.merge(id, -count, Integer::sum) < 0) return false;
        }
        return true;
    }
}
