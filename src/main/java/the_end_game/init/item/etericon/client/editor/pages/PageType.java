package the_end_game.init.item.etericon.client.editor.pages;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.util.List;

abstract class PageType {
    static final List<PageType> ALL = List.of(
            new TitlePage(),
            new TextPage(),
            new TextTitlePage(),
            new ImagePage(),
            new ImageTextPage(),
            new ContainerPage(),
            new CraftingPage(),
            new RecipePage(),
            new MultiblockPage(),
            new EntityPage(),
            new ItemPage(),
            new LinkPage(),
            new EmptyPage());

    final String name;
    final List<String> fields;
    private final String defaults;

    PageType(String name, String defaults, String... fields) {
        this.name = name;
        this.fields = List.of(fields);
        this.defaults = defaults;
    }

    JsonObject create() {
        var element = JsonParser.parseString(defaults).getAsJsonObject();
        element.addProperty("type", name);
        return element;
    }

    static PageType of(JsonObject element) {
        String type = element.get("type").getAsString();
        return ALL.stream().filter(t -> t.name.equals(type)).findFirst().orElseThrow();
    }
}
