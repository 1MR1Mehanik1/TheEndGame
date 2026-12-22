package the_end_game.init;

import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import the_end_game.init.item.etericon.book.condition.ResearchConditions;
import the_end_game.init.item.etericon.book.data.EtericonReloadListener;
import the_end_game.init.item.etericon.demo.EtericonDemo;
import the_end_game.init.item.etericon.event.EtericonProgressEvents;

public final class InitEtericon {
    public static void register() {
        NeoForge.EVENT_BUS.addListener(InitEtericon::onAddReloadListener);
        NeoForge.EVENT_BUS.addListener(EtericonProgressEvents::onCrafted);
        NeoForge.EVENT_BUS.addListener(EtericonProgressEvents::onDeath);
        NeoForge.EVENT_BUS.addListener(EtericonProgressEvents::onStudyMob);
        NeoForge.EVENT_BUS.addListener(ResearchConditions::sync);
        EtericonDemo.register();
    }

    private static void onAddReloadListener(AddReloadListenerEvent event) {
        event.addListener(new EtericonReloadListener(event.getRegistryAccess()));
        event.addListener(new ResearchConditions(event.getRegistryAccess()));
    }
}
