package the_end_game.init.item.etericon.client.scene.book.multiblock;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import the_end_game.Main;
import the_end_game.init.InitItem;
import the_end_game.init.block.table.TableEntity;
import net.minecraft.world.item.Item;
import java.util.ArrayList;
import the_end_game.init.multiblock.StructurePayload;
import the_end_game.init.multiblock.StructurePayload.Part;

import java.util.List;

@EventBusSubscriber(modid = Main.MOD_ID, value = Dist.CLIENT)
public final class StructureProjection {
    private static ClientLevel level;
    private static StructurePayload model;
    private static List<Part> parts;
    private static BlockPos fixed;
    private static Rotation rotation;
    private static boolean waitRelease;
    private static boolean registered;

    static boolean active(StructurePayload source) { return source.equals(model); }

    static void clear() {
        level = null;
        fixed = null;
        parts = null;
        model = null;
    }

    static void start(StructurePayload source, boolean reference) {
        registered = reference;
        clear();
        var mc = Minecraft.getInstance();
        level = mc.level;
        model = source;
        rotation = Rotation.NONE;
        parts = source.parts();
        mc.player.displayClientMessage(Component.translatable(MultiblockPreview.KEY + "aim"), true);
    }

    @SubscribeEvent
    public static void scroll(InputEvent.MouseScrollingEvent event) {
        var mc = Minecraft.getInstance();
        double delta = event.getScrollDeltaY();
        if (model == null || level != mc.level || mc.screen != null || !Screen.hasShiftDown() || delta == 0) return;
        event.setCanceled(true);
        rotation = rotation.getRotated(delta > 0 ? Rotation.CLOCKWISE_90 : Rotation.COUNTERCLOCKWISE_90);
        parts = model.parts().stream().map(part -> part.transform(rotation, Mirror.NONE)).toList();
    }

    private static BlockPos target(Minecraft mc) {
        if (fixed != null) return fixed;
        if (mc.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK)
            return hit.getBlockPos().relative(hit.getDirection());
        return null;
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        if (!mc.options.keyUse.isDown()) waitRelease = false;
        if (model == null) return;
        if (level != mc.level || mc.player == null
                || (registered && StructurePayload.models().get(model.id()) != model)
                || !mc.player.getInventory().contains(stack -> stack.is(InitItem.ETERICON.get()))) {
            clear();
        }
    }

    @SubscribeEvent
    public static void use(InputEvent.InteractionKeyMappingTriggered event) {
        if (!event.isUseItem() || (!waitRelease && (model == null || fixed != null))) return;
        event.setCanceled(true);
        event.setSwingHand(false);
        if (waitRelease) return;
        var mc = Minecraft.getInstance();
        waitRelease = true;
        if (mc.player.isShiftKeyDown()) clear();
        else {
            fixed = target(mc);
            mc.player.displayClientMessage(Component.translatable(MultiblockPreview.KEY + (fixed == null ? "aim" : "fixed")), true);
        }
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (model == null || event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;
        var mc = Minecraft.getInstance();
        var origin = target(mc);
        if (level != mc.level || origin == null || !origin.closerToCenterThan(event.getCamera().getPosition(), 96)) return;
        var camera = event.getCamera().getPosition();
        var pose = event.getPoseStack();
        var buffer = mc.renderBuffers().bufferSource();
        var itemBuffer = StructureRenderer.projectedItems(buffer);
        pose.pushPose();
        pose.translate(origin.getX() - camera.x, origin.getY() - camera.y, origin.getZ() - camera.z);
        for (var part : parts) {
            var pos = origin.offset(part.pos());
            if (!level.hasChunkAt(pos)) continue;
            var actual = level.getBlockState(pos);
            if (actual.is(part.state().getBlock())) {
                if (!part.items().isEmpty() && level.getBlockEntity(pos) instanceof TableEntity table) {
                    var placed = new ArrayList<Item>();
                    for (int i = 0; i < table.getEntryCount(); i++) placed.add(table.getEntryStack(i).getItem());
                    StructureRenderer.drawItems(part, pose, itemBuffer, placed);
                }
                continue;
            }
            if (actual.canBeReplaced()) {
                StructureRenderer.draw(part, pose, buffer, true);
                StructureRenderer.drawItems(part, pose, itemBuffer, null);
            } else LevelRenderer.renderLineBox(pose, buffer.getBuffer(RenderType.lines()), new AABB(part.pos()).inflate(.003), 1, .2f, .15f, 1);
        }
        buffer.endBatch();
        pose.popPose();
    }
}
