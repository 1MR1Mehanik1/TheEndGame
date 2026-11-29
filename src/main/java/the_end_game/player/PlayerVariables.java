package the_end_game.player;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.util.Mth;

public final class PlayerVariables {
    public static final int DEFAULT_RESEARCH = 0;
    public static final int DEFAULT_MIND = 100;
    public static final int DEFAULT_FRENZY = 0;
    public static final int DEFAULT_REPUTATION = 0;
    public static final int MIN_REPUTATION = -50;
    public static final int MAX_REPUTATION = 100;

    public static final Codec<PlayerVariables> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.optionalFieldOf("research", DEFAULT_RESEARCH).forGetter(PlayerVariables::research),
            Codec.INT.optionalFieldOf("mind", DEFAULT_MIND).forGetter(PlayerVariables::mind),
            Codec.INT.optionalFieldOf("frenzy", DEFAULT_FRENZY).forGetter(PlayerVariables::frenzy),
            Codec.INT.optionalFieldOf("reputation", DEFAULT_REPUTATION).forGetter(PlayerVariables::reputation)
    ).apply(instance, PlayerVariables::new));

    private int research;
    private int mind;
    private int frenzy;
    private int reputation;

    public PlayerVariables() {
        this(DEFAULT_RESEARCH, DEFAULT_MIND, DEFAULT_FRENZY, DEFAULT_REPUTATION);
    }

    public PlayerVariables(int research, int mind, int frenzy, int reputation) {
        this.research = research;
        this.mind = mind;
        this.frenzy = frenzy;
        this.reputation = Mth.clamp(reputation, MIN_REPUTATION, MAX_REPUTATION);
    }

    public int research() { return this.research; }
    public int mind() { return this.mind; }
    public int frenzy() { return this.frenzy; }
    public int reputation() { return this.reputation; }

    public void setResearch(int research) { this.research = research; }
    public void setMind(int mind) { this.mind = mind; }
    public void setFrenzy(int frenzy) { this.frenzy = frenzy; }
    public void setReputation(int reputation) { this.reputation = Mth.clamp(reputation, MIN_REPUTATION, MAX_REPUTATION); }
    public void addReputation(int amount) { setReputation(this.reputation + amount); }
}
