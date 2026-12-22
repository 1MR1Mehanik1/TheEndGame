package the_end_game.init.item.etericon.event;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import the_end_game.init.item.etericon.Etericon;
import the_end_game.init.item.etericon.book.condition.ResearchConditions;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import the_end_game.init.item.etericon.EtericonApi;

public final class EtericonProgressEvents {
    public static void onCrafted(PlayerEvent.ItemCraftedEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && !event.getCrafting().isEmpty()) {
            EtericonApi.markCrafted(player, event.getCrafting());
        }
    }

    public static void onStudyMob(PlayerInteractEvent.EntityInteractSpecific event) {
        var player = event.getEntity();
        if (player.isSpectator() || !player.isShiftKeyDown() || !(event.getItemStack().getItem() instanceof Etericon)
                || !(event.getTarget() instanceof LivingEntity target) || !target.isAlive()) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (player instanceof ServerPlayer server) ResearchConditions.studyMob(server, target);
    }

    public static void onDeath(LivingDeathEvent event) {
        if (event.getEntity().getKillCredit() instanceof ServerPlayer player) {
            ResearchConditions.killed(player, event.getEntity());
        } else if (event.getSource().getEntity() instanceof ServerPlayer player) {
            ResearchConditions.killed(player, event.getEntity());
        }
    }
}
