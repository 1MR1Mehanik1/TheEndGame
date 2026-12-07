package the_end_game;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import the_end_game.handler.vanilla_3x3.Vanilla3x3Events;
import the_end_game.handler.witch_trade.WitchTradeNetwork;
import the_end_game.init.*;
import the_end_game.init.block.table.Table;
import the_end_game.init.item.theory.research.TheoryResearchInteraction;
import the_end_game.handler.witch_trade.WitchTrades;
import the_end_game.handler.witch_trade.WitchOrders;
import the_end_game.handler.witch_trade.WitchOrderNetwork;
import the_end_game.init.item.theory.research.TheoryResearch;
import the_end_game.init.multiblock.MultiblockReloadListener;

@Mod(Main.MOD_ID)
public class Main {
    public static final String MOD_ID = "the_end_game";

    public Main(IEventBus modBus, ModContainer container) {
        InitCreativeTabs.register(modBus);
        InitItem.register(modBus);
        InitEtericon.register(modBus);
        InitBlock.register(modBus);
        InitMenu.register(modBus);
        InitPlayerVariables.register(modBus);
        TheoryResearch.register();
        WitchTrades.register();
        WitchOrders.register();
        MultiblockReloadListener.register();

        Vanilla3x3Events.register(modBus);
        WitchTradeNetwork.register(modBus);
        WitchOrderNetwork.register(modBus);
        addEventBus();
    }

    private static void addEventBus() {
        NeoForge.EVENT_BUS.addListener(Table::onRightClickBlock);
        NeoForge.EVENT_BUS.addListener(TheoryResearchInteraction::onRightClickBlock);
        NeoForge.EVENT_BUS.addListener(TheoryResearchInteraction::onEntityInteract);
    }
}