package the_end_game.init;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import the_end_game.Main;
import the_end_game.init.item.etericon.book.BookProgress;
import the_end_game.init.player_variable.PlayerVariables;
import the_end_game.init.player_variable.PlayerVariablesCommands;

public final class InitPlayerVariables {
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, Main.MOD_ID);

    public static final DeferredHolder<AttachmentType<?>, AttachmentType<PlayerVariables>> PLAYER_VARIABLES = ATTACHMENTS.register("player_variables",
            () -> AttachmentType.builder(PlayerVariables::new).serialize(PlayerVariables.CODEC).copyOnDeath().build());
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<BookProgress>> ETERICON_PROGRESS = ATTACHMENTS.register("etericon_progress",
            () -> AttachmentType.builder(BookProgress::new).serialize(BookProgress.CODEC).copyOnDeath().build());

    public static void register(IEventBus modBus) {
        ATTACHMENTS.register(modBus);
        NeoForge.EVENT_BUS.addListener(PlayerVariablesCommands::onRegisterCommands);
    }
}
