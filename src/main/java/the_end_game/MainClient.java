package the_end_game;

import gcapi_model_animation.GCmaApiInitClient;
import gcapi_model_animation.api.IModelItemRenderProvider;
import gcapi_model_animation.api.IModeledObject;
import gcapi_model_animation.api.render.GCmaItemStackRenderer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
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
import the_end_game.handler.witch_secret.WitchMerchantScreen;
import the_end_game.init.block.table_theories.gui.TableTheoriesScreen;
import the_end_game.init.item.theory.PageTheory;

@Mod(value = Main.MOD_ID, dist = Dist.CLIENT)
@EventBusSubscriber(modid = Main.MOD_ID, value = Dist.CLIENT)
public class MainClient {
    public MainClient(ModContainer container) {}

    @SubscribeEvent public static void onClientSetup(FMLClientSetupEvent e) {
        e.enqueueWork(GCmaApiInitClient::init);
        e.enqueueWork(MainClient::registerItemProperties);
    }

    @SubscribeEvent public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers e) {
        InitBlock.regRenderBE(e);
    }
    @SubscribeEvent public static void onRegisterMenuScreens(RegisterMenuScreensEvent e) {
        e.register(InitMenu.TABLE_THEORIES.get(), TableTheoriesScreen::new);
        e.register(InitMenu.WITCH_MERCHANT.get(), WitchMerchantScreen::new);
    }

    private static final IClientItemExtensions GCMA_EXTENSIONS = new IClientItemExtensions() { @Override public BlockEntityWithoutLevelRenderer getCustomRenderer() { return GCmaItemStackRenderer.INSTANCE; } };
    @SubscribeEvent public static void onRegisterClientExtensions(RegisterClientExtensionsEvent e) {
        for (Item item : InitItem.getItems()) {
            // 1. Кастомный провайдер на самом предмете (например, GCmaItem с IModelItemRenderProvider)
            if (item instanceof IModelItemRenderProvider provider) {
                e.registerItem(provider.getClientExtensions(), item);
                continue;
            }

            // 2. Кастомный провайдер на блоке (TableTheories → TableTheoriesItemRenderer)
            if (item instanceof BlockItem bi && bi.getBlock() instanceof IModelItemRenderProvider provider) {
                e.registerItem(provider.getClientExtensions(), item);
                continue;
            }

            // 3. Generic: предмет реализует IModeledObject
            if (item instanceof IModeledObject) {
                e.registerItem(GCMA_EXTENSIONS, item);
                continue;
            }

            // 4. Generic: BlockItem, чей блок реализует IModeledObject
            if (item instanceof BlockItem bi && bi.getBlock() instanceof IModeledObject) {
                e.registerItem(GCMA_EXTENSIONS, item);
                continue;
            }
        }
    }

    private static void registerItemProperties() {
        ItemProperties.register(InitItem.PAGE_THEORY.get(), Handler.nameID("theory_completed"), (is, l, e, seed) -> PageTheory.isCompleted(is) ? 1.0F : 0.0F);
    }


    @SubscribeEvent public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof LocalPlayer player) || !DevSelection.isPicking()) { return; }
        DevSelection.pick(event.getPos());
        event.setCanceled(true);
        player.displayClientMessage(Component.translatable("gui.the_end_game.etericon.dev.picked", event.getPos().getX(), event.getPos().getY(), event.getPos().getZ()), true);
    }
}
