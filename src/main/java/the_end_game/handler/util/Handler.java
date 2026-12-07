package the_end_game.handler.util;

import net.minecraft.resources.ResourceLocation;
import the_end_game.Main;

public class Handler {
    public static ResourceLocation nameID(String nameID) { return ResourceLocation.fromNamespaceAndPath(Main.MOD_ID, nameID); }
}
