package the_end_game.init.item.etericon.book.condition;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import net.minecraft.core.HolderLookup;
import net.minecraft.resources.ResourceLocation;
import the_end_game.init.item.etericon.book.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class ResearchConditionsTest {
    public static void run(HolderLookup.Provider registries) throws Exception {
        var study = ResourceLocation.parse("the_end_game:study_swamp_zombie");
        var block = ResourceLocation.parse("the_end_game:study_oak_log");
        var kill = ResourceLocation.parse("the_end_game:kill_burning_zombie");
        var simple = ResourceLocation.parse("test:ordinary");
        Map<ResourceLocation, JsonElement> files = new HashMap<>();
        for (var id : List.of(study, block, kill)) {
            var file = Path.of("src/main/resources/data/the_end_game/etericon/conditions", id.getPath() + ".json");
            files.put(id, JsonParser.parseString(Files.readString(file)));
        }
        files.put(simple, JsonParser.parseString("{'entity':{'type':'minecraft:zombie'},'priority':100}"));
        var loader = new ResearchConditions(registries);
        loader.apply(files, null, null);
        var selected = ResearchConditions.select(Set.of(study, simple), false, r -> r.entity().isPresent());
        if (!selected.id().equals(study)) throw new AssertionError("Specific study must win");
        if (!ResearchConditions.select(Set.of(block), false, r -> r.block().isPresent()).id().equals(block))
            throw new AssertionError("Block study");
        if (!ResearchConditions.isKill(kill) || ResearchConditions.select(Set.of(kill), false, r -> true) != null)
            throw new AssertionError("Kill cannot be studied");
        var zombie = ResourceLocation.parse("minecraft:zombie");
        if (ResearchConditions.studyTarget(Set.of(), r -> true, zombie) != null
                || ResearchConditions.studyTarget(Set.of(study), r -> false, zombie) != null
                || ResearchConditions.studyTarget(Set.of(block), r -> false, block) != null)
            throw new AssertionError("Study requires an active matching objective");
        if (!zombie.equals(ResearchConditions.studyTarget(Set.of(zombie), r -> false, zombie))
                || !study.equals(ResearchConditions.studyTarget(Set.of(zombie, study), r -> true, zombie)))
            throw new AssertionError("Direct and conditional studies");
        var id = ResourceLocation.parse("test:stages");
        var chapter = new BookChapter(id, null, null, null, 0, 0, 0, 0, 0, 0, 0, 0, 0, null, null, null, null, true, List.of());
        var entry = BookEntry.builder(id).chapter(id).unlock(new UnlockCondition.Study(study))
                .stage(new UnlockCondition.Kill(kill, 2)).stage(new UnlockCondition.Study(block)).build();
        var catalog = new BookCatalog(Map.of(id, chapter), Map.of(id, entry), Map.of());
        var progress = new BookProgress();
        progress.recalculate(catalog);
        if (!ResearchConditions.pending(catalog, progress, false).equals(Set.of(study))
                || !ResearchConditions.pending(catalog, progress, true).isEmpty()) throw new AssertionError("Unlock only");
        progress.markStudied(study);
        progress.recalculate(catalog);
        progress.begin(entry);
        progress.addKill(kill, 1);
        if (!ResearchConditions.pending(catalog, progress, true).equals(Set.of(kill))
                || !ResearchConditions.pending(catalog, progress, false).isEmpty()) throw new AssertionError("First stage");
        progress.addKill(kill, 1);
        if (!ResearchConditions.pending(catalog, progress, true).isEmpty() || !progress.finishStage(entry, 0)
                || !ResearchConditions.pending(catalog, progress, false).equals(Set.of(block))) throw new AssertionError("Next stage");
        loader.apply(Map.of(), null, null);
        if (ResearchConditions.isKill(kill)) throw new AssertionError("Reload");
    }
}
