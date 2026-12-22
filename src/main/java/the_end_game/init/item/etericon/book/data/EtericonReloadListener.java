package the_end_game.init.item.etericon.book.data;

import net.minecraft.core.HolderLookup;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import the_end_game.init.NetworkInit;
import the_end_game.init.item.etericon.book.BookCatalog;
import the_end_game.init.item.etericon.book.BookManager;

public final class EtericonReloadListener extends SimplePreparableReloadListener<BookCatalog> {
    private final HolderLookup.Provider provider;

    public EtericonReloadListener(HolderLookup.Provider provider) { this.provider = provider; }

    @Override protected BookCatalog prepare(ResourceManager resourceManager, ProfilerFiller profiler) {
        return BookJson.load(resourceManager, this.provider);
    }

    @Override protected void apply(BookCatalog catalog, ResourceManager resourceManager, ProfilerFiller profiler) {
        BookManager.set(catalog);
        NetworkInit.broadcastCatalog();
    }
}
