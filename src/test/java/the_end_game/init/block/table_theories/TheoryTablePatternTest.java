package the_end_game.init.block.table_theories;

import com.google.gson.JsonParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import the_end_game.init.multiblock.MultiblockReloadListener;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

public final class TheoryTablePatternTest {
    public static void run() throws Exception {
        var path = Path.of("src/main/resources/data/the_end_game/multiblock/selection_1.json");
        var json = JsonParser.parseString(Files.readString(path)).getAsJsonObject();
        var blocks = json.getAsJsonArray("blocks");
        for (var block : blocks) block.getAsJsonObject().addProperty("state", "minecraft:crafting_table");
        var entries = blocks.get(1).getAsJsonObject().getAsJsonObject("nbt").getAsJsonArray("Entries");
        for (var element : entries) {
            var item = element.getAsJsonObject().getAsJsonObject("Item");
            switch (item.get("id").getAsString()) {
                case "the_end_game:writing_feather" -> item.addProperty("id", "minecraft:feather");
                case "the_end_game:inkwell" -> item.addProperty("id", "minecraft:ink_sac");
            }
        }
        var id = ResourceLocation.parse("the_end_game:selection_1");
        var structure = MultiblockReloadListener.parse(id, json);
        var origin = new BlockPos(25, 68, -14);
        var state = Blocks.CRAFTING_TABLE.defaultBlockState();
        var paper = new ItemStack(Items.PAPER);
        var ink = new ItemStack(Items.INK_SAC);
        var feather = new ItemStack(Items.FEATHER);
        var empty = new TheoryTablePattern.Surface(state, List.of());
        var loaded = new TheoryTablePattern.Surface(state, List.of(ink, paper, feather));
        for (Direction side : Direction.Plane.HORIZONTAL) {
            var other = origin.relative(side);
            var pair = Map.of(origin, empty, other, loaded);
            for (var clicked : pair.keySet()) {
                for (var facing : List.of(side.getClockWise(), side.getCounterClockWise())) {
                    var match = TheoryTablePattern.find(structure, clicked, facing, pair::get);
                    if (match == null || match.facing() != facing || !match.master().relative(facing.getCounterClockWise()).equals(match.extension()))
                        throw new AssertionError("Wrong orientation " + side + " " + clicked);
                }
            }
        }
        var incomplete = new TheoryTablePattern.Surface(state, List.of(ink, feather));
        var split = Map.of(origin, incomplete, origin.south(), new TheoryTablePattern.Surface(state, List.of(paper)));
        if (TheoryTablePattern.find(structure, origin, Direction.EAST, split::get) != null)
            throw new AssertionError("Items on different tables");
        var nearby = Map.of(origin, empty, origin.south(), incomplete, origin.north(), loaded);
        var match = TheoryTablePattern.find(structure, origin, Direction.EAST, nearby::get);
        if (match == null || !match.master().equals(origin) || !match.extension().equals(origin.north()))
            throw new AssertionError("Wrong neighbor");
        entries.get(0).getAsJsonObject().addProperty("Count", 2);
        var changed = MultiblockReloadListener.parse(id, json);
        if (TheoryTablePattern.find(changed, origin, Direction.EAST, nearby::get) != null)
            throw new AssertionError("Count ignored");
        entries.remove(0);
        var withoutPaper = MultiblockReloadListener.parse(id, json);
        if (TheoryTablePattern.find(withoutPaper, origin, Direction.EAST, split::get) == null)
            throw new AssertionError("Removed ingredient still required");
    }
}
