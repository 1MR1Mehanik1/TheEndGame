package the_end_game.handler.witch_secret.trade;

import com.google.gson.JsonParser;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Items;
import java.util.HashSet;
import the_end_game.handler.witch_secret.trade.WitchTrades.ReputationRange;

import java.nio.file.Files;
import java.nio.file.Path;

public final class WitchRangeTest {
    public static void run() throws Exception {
        var loader = new WitchTrades();
        var source = ResourceLocation.parse("test:trades");
        var slot = loader.parseSlot(source, JsonParser.parseString("""
                {"options":[{"id":"minecraft:emerald","count":[2,4]},{"id":"minecraft:diamond","count":1}]}
                """).getAsJsonObject());
        var first = RandomSource.create(91);
        var reopened = RandomSource.create(91);
        var counts = new HashSet<Integer>();
        for (int i = 0; i < 128; i++) {
            var rolled = slot.roll(first);
            if (!rolled.equals(slot.roll(reopened))) throw new AssertionError("Inconsistent trade");
            if (rolled.item().value() != (rolled.count() == 1 ? Items.DIAMOND : Items.EMERALD))
                throw new AssertionError("Wrong trade option");
            counts.add(rolled.count());
        }
        if (!counts.equals(java.util.Set.of(1, 2, 3, 4))) throw new AssertionError("Count bounds");
        var fixed = loader.parseSlot(source, JsonParser.parseString("{'id':'minecraft:gold_ingot','count':5}").getAsJsonObject());
        if (fixed.roll(first).count() != 5) throw new AssertionError("Fixed trade");
        var path = Path.of("src/main/resources/data/the_end_game/witch_trades/default.json");
        var levels = JsonParser.parseString(Files.readString(path)).getAsJsonObject().getAsJsonArray("levels");
        for (var level : levels) {
            var json = level.getAsJsonObject();
            var range = ReputationRange.fromJson(json);
            if (!json.has("max_reputation") || !range.contains(range.min()) || !range.contains(range.max())
                    || range.contains(range.min() - 1) || range.contains(range.max() + 1))
                throw new AssertionError(range);
        }
        var legacy = ReputationRange.fromJson(JsonParser.parseString("{'min_reputation':0}").getAsJsonObject());
        var limited = ReputationRange.fromJson(JsonParser.parseString("{'min_reputation':0,'max_reputation':35}").getAsJsonObject());
        if (!legacy.contains(-50) || limited.contains(-1) || limited.contains(36)
                || limited.key().equals(new ReputationRange(0, 40).key())) throw new AssertionError("Trade ranges");
    }
}
