package the_end_game.handler.witch_trade;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class WitchTradeNetwork {
    public static void register(IEventBus bus) {
        bus.addListener(WitchTradeNetwork::onRegisterPayloads);
    }

    private static void onRegisterPayloads(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");
        registrar.playToClient(WitchTradeCostsPayload.TYPE, WitchTradeCostsPayload.STREAM_CODEC, WitchTradeNetwork::handleCosts);
    }

    public static void send(ServerPlayer player, int containerId, List<ItemStack> costs, int reputation) {
        PacketDistributor.sendToPlayer(player, new WitchTradeCostsPayload(containerId, List.copyOf(costs), reputation));
    }

    private static void handleCosts(WitchTradeCostsPayload payload, IPayloadContext context) {
        if (FMLEnvironment.dist != Dist.CLIENT) {
            return;
        }
        context.enqueueWork(() -> {
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.player != null && minecraft.player.containerMenu instanceof WitchMerchantMenu menu && menu.containerId == payload.containerId()) {
                menu.setThirdCosts(payload.costs(), payload.reputation());
            }
        });
    }
}
