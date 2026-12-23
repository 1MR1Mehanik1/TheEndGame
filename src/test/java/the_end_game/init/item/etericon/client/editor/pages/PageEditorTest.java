package the_end_game.init.item.etericon.client.editor.pages;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import the_end_game.init.item.etericon.book.*;
import the_end_game.init.item.etericon.editor.PageEdits;
import the_end_game.init.item.etericon.network.editor.EditPagesPayload;

import java.util.Map;

public final class PageEditorTest {
    public static void run(RegistryFriendlyByteBuf buffer) {
        var registry = buffer.registryAccess();
        var id = ResourceLocation.parse("test:page_editor");
        var entry = BookEntry.builder(id).chapter(id).pos(20, 10).stage(new UnlockCondition.Research(8)).build();
        var groups = PageEdits.groups(entry, registry);
        var page = new JsonObject();
        var left = new JsonArray();
        for (var type : PageType.ALL) {
            var obj = type.create();
            if (type.name.equals("container")) obj.getAsJsonArray("children").add(new TextPage().create());
            left.add(obj);
        }
        page.add("left", left);
        var right = new JsonArray();
        var text = new TextPage().create();
        text.addProperty("text", "Hello\\nWorld");
        text.addProperty("x", 5);
        right.add(text);
        page.add("right", right);
        for (var group : groups) group.getAsJsonArray().add(page.deepCopy());
        var packet = new EditPagesPayload(id, "v", groups.toString());
        EditPagesPayload.CODEC.encode(buffer, packet);
        if (!packet.equals(EditPagesPayload.CODEC.decode(buffer))) throw new AssertionError("Page packet");
        var updated = PageEdits.apply(entry, groups, registry);
        var saved = BookEntry.fromJson(id, updated.toJson(registry), Map.of(), registry);
        var result = saved.stagePages().getFirst().getFirst();
        if (result.left().size() != 13 || result.right().getFirst().x() != 5 || saved.pages().size() != 1
                || saved.availablePages().size() != 1 || saved.openedPages().size() != 1
                || !saved.stages().equals(entry.stages()) || saved.x() != 20 || !entry.pages().isEmpty())
            throw new AssertionError("Page sections");
        for (int i = 0; i < PageType.ALL.size(); i++)
            if (!result.left().get(i).content().type().equals(PageType.ALL.get(i).name)) throw new AssertionError("Type");
        groups.get(0).getAsJsonArray().get(0).getAsJsonObject().getAsJsonArray("left").add(new JsonObject());
        try {
            PageEdits.apply(entry, groups, registry);
            throw new AssertionError("Invalid content accepted");
        } catch (IllegalArgumentException expected) {}
    }
}
