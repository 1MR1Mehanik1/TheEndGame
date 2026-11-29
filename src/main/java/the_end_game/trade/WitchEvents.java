package the_end_game.trade;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.monster.Witch;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import the_end_game.item.WitchAmulet;
import the_end_game.player.PlayerVariablesApi;

public final class WitchEvents {
    public static void onChangeTarget(LivingChangeTargetEvent event) {
        if (!(event.getEntity() instanceof Witch witch) || !(event.getNewAboutToBeSetTarget() instanceof Player player)) {
            return;
        }
        if (!WitchAmulet.has(player) || WitchAmulet.isProvoked(witch, player)) {
            return;
        }
        event.setNewAboutToBeSetTarget(null);
    }

    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof Witch witch)) {
            return;
        }
        Player player = playerSource(event.getSource());
        if (player != null) {
            WitchAmulet.blockTrade(witch, player);
            if (WitchAmulet.has(player)) {
                WitchAmulet.provoke(witch, player);
                witch.setTarget(player);
            }
        }
    }

    public static void onTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof Witch witch) || !(witch.getTarget() instanceof Player player)) {
            return;
        }
        if (WitchAmulet.has(player) && !WitchAmulet.isProvoked(witch, player)) {
            witch.setTarget(null);
        }
    }

    public static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof Witch)) {
            return;
        }
        Player player = playerSource(event.getSource());
        if (player instanceof net.minecraft.server.level.ServerPlayer serverPlayer) {
            PlayerVariablesApi.addReputation(serverPlayer, -10);
        }
    }

    private static Player playerSource(DamageSource source) {
        if (source.getEntity() instanceof Player player) {
            return player;
        }
        if (source.getDirectEntity() instanceof Player player) {
            return player;
        }
        return null;
    }
}
