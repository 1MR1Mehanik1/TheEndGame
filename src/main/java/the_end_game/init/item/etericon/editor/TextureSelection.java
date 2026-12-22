package the_end_game.init.item.etericon.editor;

import net.minecraft.resources.ResourceLocation;
import the_end_game.init.item.etericon.book.BookIcon;

public record TextureSelection(ResourceLocation texture, int width, int height, int u, int v, int w, int h, boolean atlas) {
    public static boolean validPath(ResourceLocation id) {
        if (id == null || id.toString().length() > 195) return false;
        String path = id.getPath();
        return path.startsWith("textures/") && path.endsWith(".png") && !path.contains("..")
                && !path.contains("//") && !path.contains("/./");
    }

    public boolean valid() {
        return validPath(texture) && width > 0 && width <= 32768 && height > 0 && height <= 32768
                && u >= 0 && v >= 0 && w > 0 && h > 0 && u <= width - w && v <= height - h
                && (atlas || u == 0 && v == 0 && w == width && h == height);
    }

    public BookIcon icon() {
        if (!valid()) return null;
        float scale = (float) BookIcon.NODE_ICON_MAX / Math.max(w, h);
        int displayWidth = Math.max(1, Math.round(w * scale));
        int displayHeight = Math.max(1, Math.round(h * scale));
        return atlas ? new BookIcon.AtlasIcon(texture, width, height, u, v, w, h, displayWidth, displayHeight)
                : new BookIcon.TextureIcon(texture, width, height, displayWidth, displayHeight);
    }

    public String encode() {
        return texture + " " + width + " " + height + (atlas ? " " + u + " " + v + " " + w + " " + h : "");
    }

    static BookIcon decode(String value) {
        String[] parts = value.split(" ", -1);
        if (parts.length != 3 && parts.length != 7) return null;
        try {
            ResourceLocation id = ResourceLocation.tryParse(parts[0]);
            int width = Integer.parseInt(parts[1]);
            int height = Integer.parseInt(parts[2]);
            return parts.length == 3 ? new TextureSelection(id, width, height, 0, 0, width, height, false).icon()
                    : new TextureSelection(id, width, height, Integer.parseInt(parts[3]), Integer.parseInt(parts[4]),
                            Integer.parseInt(parts[5]), Integer.parseInt(parts[6]), true).icon();
        } catch (NumberFormatException invalid) {
            return null;
        }
    }
}
