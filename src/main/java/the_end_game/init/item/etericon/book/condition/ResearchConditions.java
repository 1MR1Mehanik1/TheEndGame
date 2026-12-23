package the_end_game.init.item.etericon.book.condition;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import the_end_game.init.item.etericon.EtericonApi;
import the_end_game.init.item.etericon.book.*;
import the_end_game.init.item.etericon.network.editor.ConditionCatalogPayload;
import the_end_game.init.item.theory.research.TheoryResearch;
import the_end_game.init.item.theory.research.TheoryResearchRegistry;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

public final class ResearchConditions extends SimpleJsonResourceReloadListener {
    private static final String DIRECTORY = "etericon/conditions";
    private static volatile List<Rule> rules = List.of();
    private final HolderLookup.Provider registries;

    public ResearchConditions(HolderLookup.Provider registries) {
        super(new Gson(), DIRECTORY);
        this.registries = registries;
    }

    public record Label(ResourceLocation id, boolean kill, String title) {
        public Component name() {
            return Component.translatableWithFallback("etericon.condition." + id.getNamespace() + "." + id.getPath(), title);
        }
    }

    record Rule(Label label, TheoryResearch predicate, JsonElement source) {}

    @Override protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
        rules = parse(files, registries);
    }

    private static List<Rule> parse(Map<ResourceLocation, JsonElement> files, HolderLookup.Provider registries) {
        List<Rule> loaded = new ArrayList<>();
        TheoryResearchRegistry.loadRules(files, registries, DIRECTORY).forEach((id, predicate) -> {
            try {
                var json = files.get(id).getAsJsonObject();
                String action = GsonHelper.getAsString(json, "action", "study");
                boolean kill = action.equals("kill");
                if (!kill && !action.equals("study")) throw new IllegalArgumentException("Expected study or kill");
                if (kill && predicate.entity().isEmpty()) throw new IllegalArgumentException("Kill requires entity");
                if (BuiltInRegistries.ENTITY_TYPE.containsKey(id) || BuiltInRegistries.BLOCK.containsKey(id))
                    throw new IllegalArgumentException("Choose an ID distinct from existing blocks and entities");
                if (json.has("chance") || json.has("min_difficulty") || json.has("max_difficulty"))
                    throw new IllegalArgumentException("Chance and difficulty are only supported for theories");
                loaded.add(new Rule(new Label(id, kill, GsonHelper.getAsString(json, "title", id.toString())), predicate, json));
            } catch (RuntimeException error) {
                LogUtils.getLogger().error("Invalid Etericon condition {}: {}", id, error.getMessage());
            }
        });
        return List.copyOf(loaded);
    }

    public static JsonElement definition(ResourceLocation id) {
        for (Rule rule : rules) if (rule.label.id.equals(id)) return rule.source.deepCopy();
        return null;
    }

    public static Runnable prepareAddition(ServerPlayer player, ResourceLocation id, JsonElement json) {
        Map<ResourceLocation, JsonElement> files = new java.util.LinkedHashMap<>();
        for (Rule rule : rules) files.put(rule.label.id, rule.source);
        if (files.putIfAbsent(id, json) != null) return null;
        List<Rule> next = parse(files, player.registryAccess());
        if (next.size() != files.size()) return null;
        return () -> {
            rules = next;
            var payload = new ConditionCatalogPayload(next.stream().map(Rule::label).toList());
            PacketDistributor.sendToAllPlayers(payload);
        };
    }

    public static void sync(OnDatapackSyncEvent event) {
        var payload = new ConditionCatalogPayload(rules.stream().map(Rule::label).toList());
        event.getRelevantPlayers().forEach(player -> PacketDistributor.sendToPlayer(player, payload));
    }

    public static boolean isKill(ResourceLocation id) {
        return rules.stream().anyMatch(rule -> rule.label.kill && rule.label.id.equals(id));
    }

    static Set<ResourceLocation> pending(BookCatalog catalog, BookProgress progress, boolean kill) {
        Set<ResourceLocation> ids = new HashSet<>();
        if (!kill) {
            for (BookEntry entry : catalog.entries().values()) {
                collect(EntryAccess.activeRequirements(catalog, progress, entry), progress, false, ids);
            }
            return ids;
        }
        for (var chapter : catalog.chapters().values()) {
            if (!chapter.isUnlocked(catalog, progress)) collect(chapter.unlocks(), progress, kill, ids);
        }
        for (BookEntry entry : catalog.entries().values()) {
            if (progress.isForgotten(entry.id()) || progress.stateOf(entry) == EntryState.OPENED) continue;
            if (catalog.chapter(entry.chapter()) == null) continue;
            if (!progress.started(entry) && !entry.startUnlocked() && !EntryAccess.requirementsMet(entry, progress)) continue;
            if (!entry.isVisible(progress, catalog)) {
                if (entry.visibility() == EntryVisibility.HIDDEN_UNTIL) collect(entry.hiddenUntil(), progress, kill, ids);
                continue;
            }
            collect(progress.started(entry) ? EntryAccess.currentStage(entry, progress) : entry.unlocks(), progress, kill, ids);
        }
        return ids;
    }

    private static void collect(List<UnlockCondition> conditions, BookProgress progress, boolean kill, Set<ResourceLocation> ids) {
        for (var condition : conditions) {
            if (kill && condition instanceof UnlockCondition.Kill goal && !goal.isSatisfied(progress)) ids.add(goal.entity());
            if (!kill && condition instanceof UnlockCondition.Study goal && !goal.isSatisfied(progress)) ids.add(goal.target());
        }
    }

    static Label select(Set<ResourceLocation> pending, boolean kill, Predicate<TheoryResearch> matches) {
        for (var rule : rules) {
            if (rule.label.kill == kill && pending.contains(rule.label.id) && matches.test(rule.predicate)) return rule.label;
        }
        return null;
    }

    public static void studyBlock(ServerPlayer player, BlockPos pos) {
        var block = player.serverLevel().getBlockState(pos).getBlock();
        study(player, rule -> rule.matches(player, pos), BuiltInRegistries.BLOCK.getKey(block), block.getName());
    }

    public static void studyMob(ServerPlayer player, LivingEntity target) {
        study(player, rule -> rule.matches(player, target),
                BuiltInRegistries.ENTITY_TYPE.getKey(target.getType()), target.getType().getDescription());
    }

    static ResourceLocation studyTarget(Set<ResourceLocation> pending, Predicate<TheoryResearch> matches, ResourceLocation direct) {
        Label selected = select(pending, false, matches);
        if (selected != null) return selected.id;
        if (!pending.contains(direct) || rules.stream().anyMatch(rule -> rule.label.id.equals(direct))) return null;
        return direct;
    }

    private static void study(ServerPlayer player, Predicate<TheoryResearch> matches, ResourceLocation direct, Component name) {
        var pending = pending(BookManager.getOrJavaOnly(), EtericonApi.getProgress(player), false);
        var id = studyTarget(pending, matches, direct);
        if (id == null) {
            player.displayClientMessage(Component.translatable("gui.the_end_game.etericon.study_unavailable"), true);
            return;
        }
        EtericonApi.markStudied(player, id);
        var title = rules.stream().filter(rule -> rule.label.id.equals(id)).findFirst().map(rule -> rule.label.name()).orElse(name);
        player.displayClientMessage(Component.translatable("gui.the_end_game.etericon.studied", title), true);
    }

    public static void killed(ServerPlayer player, LivingEntity target) {
        Label selected = rules.isEmpty() ? null : select(pending(BookManager.getOrJavaOnly(), EtericonApi.getProgress(player), true),
                true, rule -> rule.matches(player, target));
        EtericonApi.addKill(player, selected == null ? BuiltInRegistries.ENTITY_TYPE.getKey(target.getType()) : selected.id, 1);
    }
}
