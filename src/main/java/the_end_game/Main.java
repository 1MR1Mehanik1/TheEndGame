package the_end_game;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import the_end_game.handler.vanilla_3x3.Vanilla3x3Events;
import the_end_game.init.*;
import the_end_game.init.block.table.Table;
import the_end_game.init.block.table_theories.TableTheories;
import the_end_game.init.research.ResearchInteraction;
import the_end_game.init.research.Researches;
import the_end_game.trade.WitchEvents;
import the_end_game.trade.WitchTradeHandler;
import the_end_game.trade.WitchTrades;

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
        Researches.register();
        WitchTrades.register();

        Vanilla3x3Events.register(modBus);
        addEventBus();
    }

    private static void addEventBus() {
        NeoForge.EVENT_BUS.addListener(Table::onRightClickBlock);
        NeoForge.EVENT_BUS.addListener(TableTheories::onRightClickBlock);
        NeoForge.EVENT_BUS.addListener(ResearchInteraction::onRightClickBlock);
        NeoForge.EVENT_BUS.addListener(ResearchInteraction::onEntityInteract);
        NeoForge.EVENT_BUS.addListener(WitchTradeHandler::onEntityInteract);
        NeoForge.EVENT_BUS.addListener(WitchEvents::onChangeTarget);
        NeoForge.EVENT_BUS.addListener(WitchEvents::onIncomingDamage);
        NeoForge.EVENT_BUS.addListener(WitchEvents::onTick);
        NeoForge.EVENT_BUS.addListener(WitchEvents::onDeath);
    }
}