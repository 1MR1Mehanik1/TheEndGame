package the_end_game.init.item.theory.research;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import io.netty.buffer.Unpooled;
import net.minecraft.SharedConstants;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.neoforged.fml.loading.LoadingModList;
import the_end_game.init.item.theory.research.TheoryResearchRegistry.RankedTheory;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

public final class TheoryResearchSelfTest {
    public static void main(String[] args) throws Exception {
        SharedConstants.tryDetectVersion();
        LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of());
        Bootstrap.bootStrap();
        the_end_game.init.block.table_theories.TheoryTablePatternTest.run();
        the_end_game.handler.util.RuneFontTest.run();
        the_end_game.handler.witch_secret.trade.WitchRangeTest.run();
        var registries = VanillaRegistries.createLookup();
        var ops = registries.createSerializationContext(JsonOps.INSTANCE);
        the_end_game.init.item.etericon.book.condition.ResearchConditionsTest.run(registries);
        the_end_game.init.item.etericon.client.editor.ConditionDraftTest.run(registries);
        for (String id : new String[]{"zombie", "test_block"}) {
            var json = Files.readString(Path.of("src/main/resources/data/the_end_game/theories", id + ".json"));
            var rule = TheoryResearch.CODEC.parse(ops, JsonParser.parseString(json)).getOrThrow();
            if (rule.entity().isPresent() != id.equals("zombie")) throw new AssertionError(id);
        }
        var mob = TheoryResearch.CODEC.parse(ops, JsonParser.parseString("""
                {"entity":{"type":"minecraft:zombie","effects":{"minecraft:weakness":{"duration":{"min":100}}}},
                 "location":{"dimension":"minecraft:overworld","biomes":"minecraft:plains","position":{"y":{"min":60,"max":90}}}}
                """)).getOrThrow();
        var height = TheoryResearch.CODEC.encodeStart(ops, mob).getOrThrow().getAsJsonObject()
                .getAsJsonObject("location").getAsJsonObject("position").getAsJsonObject("y");
        if (height.get("min").getAsInt() != 60 || height.get("max").getAsInt() != 90
                || mob.entity().orElseThrow().effects().isEmpty()) throw new AssertionError("Target conditions");
        var block = TheoryResearch.CODEC.parse(ops, JsonParser.parseString("""
                {"block":{"blocks":"minecraft:oak_log","state":{"axis":"y"}},"location":{"can_see_sky":true},
                 "player":{"flags":{"is_sneaking":true}}}
                """)).getOrThrow();
        if (block.block().orElseThrow().properties().isEmpty() || block.player().isEmpty()) throw new AssertionError("Block conditions");
        var definitions = List.of(
                "{'entity':{'type':'minecraft:zombie'},'priority':100}",
                "{'entity':{'type':'minecraft:zombie','effects':{'minecraft:weakness':{}}},'priority':10}",
                "{'entity':{'type':'minecraft:zombie','effects':{'minecraft:weakness':{}}},'location':{'position':{'y':{'min':60,'max':90}}}}",
                "{'entity':{'type':'minecraft:zombie','effects':{'minecraft:weakness':{}}},'location':{'biomes':['minecraft:plains','minecraft:swamp']},'priority':1}",
                "{'block':{'blocks':'minecraft:oak_log'},'priority':100}",
                "{'block':{'blocks':'minecraft:oak_log','state':{'axis':'y'}}}");
        int[] counts = {0, 1, 2, 2, 0, 1};
        RankedTheory previous = null;
        for (int i = 0; i < definitions.size(); i++) {
            var rule = TheoryResearch.CODEC.parse(ops, JsonParser.parseString(definitions.get(i))).getOrThrow();
            var data = TheoryResearch.CODEC.encodeStart(ops, rule).getOrThrow().getAsJsonObject();
            int count = TheoryResearchRegistry.conditionCount(data);
            if (count != counts[i]) throw new AssertionError(data + " counted " + count);
            var current = new RankedTheory(ResourceLocation.parse("test:rule_" + i), rule, count);
            if (previous != null && i != 4 && RankedTheory.ORDER.compare(current, previous) >= 0)
                throw new AssertionError("Wrong order for " + data);
            previous = current;
        }
        var catalog = new TheoryCatalogPayload(List.of(
                TheoryResearchRegistry.Research.preview(ResourceLocation.parse("test:mob"), mob),
                TheoryResearchRegistry.Research.preview(ResourceLocation.parse("test:block"), block)));
        var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY));
        try {
            TheoryCatalogPayload.CODEC.encode(buffer, catalog);
            if (!catalog.equals(TheoryCatalogPayload.CODEC.decode(buffer))) throw new AssertionError("Catalog sync");
            the_end_game.init.item.etericon.editor.ConditionEditTest.run(buffer);
            the_end_game.init.item.etericon.editor.StructurePageTest.run(buffer);
        } finally {
            buffer.release();
        }
        for (String invalid : new String[]{"{}", "{'block':{}}", "{'entity':{'type':'minecraft:zombie'},'chance':2}",
                "{'block':{'blocks':'minecraft:stone'},'min_difficulty':7,'max_difficulty':2}",
                "{'block':{'blocks':'minecraft:stone'},'entity':{'type':'minecraft:zombie'}}"}) {
            if (TheoryResearch.CODEC.parse(ops, JsonParser.parseString(invalid)).isSuccess()) throw new AssertionError(invalid);
        }
        System.out.println("Theory definitions passed");
    }
}
