package the_end_game.init.player_variable;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;

public final class PlayerVariables {
    public static final int DEFAULT_RESEARCH_POINT = 0;
    public static final int DEFAULT_STATE_MIND = 100;
    public static final int DEFAULT_STATE_MIND_MADNESS = 0;
    public static final int DEFAULT_WITCHY_REPUTATION = 0;
    public static final int MIN_WITCHY_REPUTATION = -50;
    public static final int MAX_WITCHY_REPUTATION = 100;

    public static final Codec<PlayerVariables> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.optionalFieldOf("research_point", DEFAULT_RESEARCH_POINT).forGetter(PlayerVariables::researchPoint),
            Codec.INT.optionalFieldOf("state_mind", DEFAULT_STATE_MIND).forGetter(PlayerVariables::stateMind),
            Codec.INT.optionalFieldOf("state_mind_madness", DEFAULT_STATE_MIND_MADNESS).forGetter(PlayerVariables::stateMindMadness),
            Codec.INT.optionalFieldOf("witchy_reputation", DEFAULT_WITCHY_REPUTATION).forGetter(PlayerVariables::witchyReputation),
            CompoundTag.CODEC.optionalFieldOf("witch_orders", new CompoundTag()).forGetter(PlayerVariables::witchOrders),
            Codec.BOOL.optionalFieldOf("devmode", false).forGetter(PlayerVariables::devMode),
            Codec.BOOL.optionalFieldOf("editor_mode", false).forGetter(PlayerVariables::editorMode)
    ).apply(instance, PlayerVariables::new));

    private int research_point;
    private int state_mind;
    private int state_mind_madness;
    private int witchy_reputation;
    private CompoundTag witchOrders;
    private boolean devMode;
    private boolean editorMode;

    public PlayerVariables() { this(DEFAULT_RESEARCH_POINT, DEFAULT_STATE_MIND, DEFAULT_STATE_MIND_MADNESS, DEFAULT_WITCHY_REPUTATION, new CompoundTag(), false, false); }

    public PlayerVariables(int researchPoint, int stateMind, int stateMindMadness, int witchyReputation) {
        this(researchPoint, stateMind, stateMindMadness, witchyReputation, new CompoundTag(), false, false);
    }

    public PlayerVariables(int researchPoint, int stateMind, int stateMindMadness, int witchyReputation, CompoundTag witchOrders) {
        this(researchPoint, stateMind, stateMindMadness, witchyReputation, witchOrders, false, false);
    }

    public PlayerVariables(int researchPoint, int stateMind, int stateMindMadness, int witchyReputation, CompoundTag witchOrders, boolean devMode) {
        this(researchPoint, stateMind, stateMindMadness, witchyReputation, witchOrders, devMode, false);
    }

    public PlayerVariables(int researchPoint, int stateMind, int stateMindMadness, int witchyReputation, CompoundTag witchOrders, boolean devMode, boolean editorMode) {
        this.research_point = researchPoint;
        this.state_mind = stateMind;
        this.state_mind_madness = stateMindMadness;
        this.witchy_reputation = Mth.clamp(witchyReputation, MIN_WITCHY_REPUTATION, MAX_WITCHY_REPUTATION);
        this.witchOrders = witchOrders.copy();
        this.devMode = devMode;
        this.editorMode = editorMode;
    }

    public int researchPoint() { return this.research_point; }
    public int stateMind() { return this.state_mind; }
    public int stateMindMadness() { return this.state_mind_madness; }
    public int witchyReputation() { return this.witchy_reputation; }
    public CompoundTag witchOrders() { return this.witchOrders; }
    public boolean devMode() { return this.devMode; }
    public boolean editorMode() { return this.editorMode; }

    public void setResearchPoint(int research) { this.research_point = research; }
    public void setStateMind(int mind) { this.state_mind = mind; }
    public void setStateMindMadness(int frenzy) { this.state_mind_madness = frenzy; }
    public void setWitchyReputation(int reputation) { this.witchy_reputation = Mth.clamp(reputation, MIN_WITCHY_REPUTATION, MAX_WITCHY_REPUTATION); }
    public void addWitchyReputation(int amount) { setWitchyReputation(this.witchy_reputation + amount); }
    public void setWitchOrders(CompoundTag orders) { this.witchOrders = orders.copy(); }
    public void setDevMode(boolean devMode) { this.devMode = devMode; }
    public void setEditorMode(boolean editorMode) { this.editorMode = editorMode; }
}
