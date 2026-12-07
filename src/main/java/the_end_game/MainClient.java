package the_end_game;

import gcapi_model_animation.GCApiInitClient;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import the_end_game.handler.util.Handler;
import the_end_game.init.item.etericon.client.DevSelection;
import the_end_game.init.*;
import the_end_game.handler.witch_trade.WitchMerchantScreen;
import the_end_game.init.block.table.*;
import the_end_game.init.block.table_theories.*;
import the_end_game.init.block.table_theories.gui.TableTheoriesScreen;
import the_end_game.init.item.theory.PageTheory;

@Mod(value = Main.MOD_ID, dist = Dist.CLIENT)
@EventBusSubscriber(modid = Main.MOD_ID, value = Dist.CLIENT)
public class MainClient {
    public MainClient(ModContainer container) {}

    @SubscribeEvent public static void onClientSetup(FMLClientSetupEvent e) {
        e.enqueueWork(GCApiInitClient::init);
        e.enqueueWork(MainClient::registerItemProperties);
    }

    @SubscribeEvent public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers e) { InitBlock.regRenderBE(e); }

    @SubscribeEvent public static void onRegisterMenuScreens(RegisterMenuScreensEvent e) {
        e.register(InitMenu.TABLE_THEORIES.get(), TableTheoriesScreen::new);
        e.register(InitMenu.WITCH_MERCHANT.get(), WitchMerchantScreen::new);
    }

    @SubscribeEvent public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof LocalPlayer player) || !DevSelection.isPicking()) { return; }
        DevSelection.pick(event.getPos());
        event.setCanceled(true);
        player.displayClientMessage(Component.translatable("gui.the_end_game.etericon.dev.picked", event.getPos().getX(), event.getPos().getY(), event.getPos().getZ()), true);
    }

    @SubscribeEvent public static void onRegisterClientExtensions(RegisterClientExtensionsEvent e) {
        e.registerItem(new IClientItemExtensions() { @Override public BlockEntityWithoutLevelRenderer getCustomRenderer() { return TableItemRenderer.INSTANCE; } }, InitBlock.TABLE.get().asItem());
        e.registerItem(new IClientItemExtensions() { @Override public BlockEntityWithoutLevelRenderer getCustomRenderer() { return TableTheoriesItemRenderer.INSTANCE; } }, InitBlock.TABLE_THEORIES.get().asItem());
    }

    private static void registerItemProperties() {
        ItemProperties.register(InitItem.PAGE_THEORY.get(), Handler.nameID("theory_completed"), (is, l, e, seed) -> PageTheory.isCompleted(is) ? 1.0F : 0.0F);
    }
}
