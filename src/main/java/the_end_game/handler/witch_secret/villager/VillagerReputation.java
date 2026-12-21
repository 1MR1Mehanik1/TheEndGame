package the_end_game.handler.witch_secret.villager;

import net.minecraft.world.item.trading.MerchantOffer;
import the_end_game.init.player_variable.PlayerVariables;

public final class VillagerReputation {
    public static final int MARKUP_START = 10;
    public static final int MARKUP_HALF = 55;
    public static final int MARKUP_END = PlayerVariables.MAX_WITCHY_REPUTATION;
    public static final float MARKUP_AT_HALF = 5.0F;
    public static final float MARKUP_AT_END = 8.0F;
    public static final int REFUSAL_START = 25;
    public static final float REFUSAL_MAX_CHANCE = 0.75F;
    public static final int AVOID_START = 25;
    public static final double AVOID_RADIUS = 8.0D;
    public static final double AVOID_SPEED = 1.0D;
    public static final double PANIC_SPEED = 1.3D;
    public static final int GOLEM_START = 35;
    public static final double GOLEM_RADIUS = 16.0D;
    public static final float GOLEM_AMULET_CHANCE = 0.025F;
    public static final int RAID_START = 60;
    public static final double RAID_VILLAGE_RADIUS = 48.0D;
    public static final long RAID_COOLDOWN_TICKS = 24000L;
    public static final int RAID_MAX_STRENGTH = 5;
    public static final int HERO_PENALTY_INTERVAL = 200;
    public static final int HERO_PENALTY = -1;

    public static float markup(int reputation) {
        if (reputation < MARKUP_START) { return 1.0F; }
        if (reputation <= MARKUP_HALF) { return 1.0F + (reputation - MARKUP_START) * (MARKUP_AT_HALF - 1.0F) / (MARKUP_HALF - MARKUP_START); }
        int capped = Math.min(reputation, MARKUP_END);
        return MARKUP_AT_HALF + (capped - MARKUP_HALF) * (MARKUP_AT_END - MARKUP_AT_HALF) / (MARKUP_END - MARKUP_HALF);
    }

    public static float refusalChance(int reputation) {
        if (reputation < REFUSAL_START) { return 0.0F; }
        int capped = Math.min(reputation, MARKUP_END);
        float chance = REFUSAL_MAX_CHANCE * (capped - REFUSAL_START) / (MARKUP_END - REFUSAL_START);
        return Math.min(REFUSAL_MAX_CHANCE, chance);
    }

    public static float panicChance(int reputation) {
        if (reputation < AVOID_START) { return 0.0F; }
        int capped = Math.min(reputation, MARKUP_END);
        return (float) (capped - AVOID_START) / (MARKUP_END - AVOID_START);
    }

    public static float raidChance(int reputation) {
        if (reputation < RAID_START) { return 0.0F; }
        int capped = Math.min(reputation, MARKUP_END);
        return Math.min(0.5F, 0.05F + (capped - RAID_START) * 0.01F);
    }
    public static int raidStrength(int reputation) {
        if (reputation < RAID_START) { return 1; }
        int capped = Math.min(reputation, MARKUP_END);
        return Math.min(RAID_MAX_STRENGTH, 1 + (capped - RAID_START) / 10);
    }

    public static int priceDiff(MerchantOffer offer, int reputation) {
        float multiplier = markup(reputation);
        if (multiplier <= 1.0F) { return 0; }
        return Math.round(offer.getBaseCostA().getCount() * (multiplier - 1.0F));
    }
}
