package the_end_game.init.item.etericon.client.scene.book.multiblock;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import gcapi_model_animation.init.basic.GCmaBlock;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.model.pipeline.VertexConsumerWrapper;
import the_end_game.init.multiblock.StructurePayload.Part;

import java.util.List;

final class StructureRenderer {
    private static final int LIGHT = LightTexture.FULL_BRIGHT;
    private static final int OVERLAY = OverlayTexture.NO_OVERLAY;

    static MultiBufferSource projectedItems(MultiBufferSource buffer) {
        return projected(buffer, TextureAtlas.LOCATION_BLOCKS);
    }

    private static MultiBufferSource projected(MultiBufferSource buffer, ResourceLocation texture) {
        return type -> new VertexConsumerWrapper(buffer.getBuffer(RenderType.entityTranslucent(texture))) {
            @Override public VertexConsumer setColor(int r, int g, int b, int a) {
                return super.setColor(r / 2, g, b, a * 2 / 5);
            }
        };
    }

    static void draw(Part part, PoseStack pose, MultiBufferSource buffer, boolean ghost) {
        var mc = Minecraft.getInstance();
        var state = part.state();
        var block = state.getBlock();
        var texture = block instanceof GCmaBlock model ? model.getTextureLocation() : TextureAtlas.LOCATION_BLOCKS;
        MultiBufferSource source = ghost ? projected(buffer, texture) : buffer;
        pose.pushPose();
        pose.translate(part.pos().getX(), part.pos().getY(), part.pos().getZ());
        if (block instanceof GCmaBlock) {
            var stack = new ItemStack(block);
            IClientItemExtensions.of(stack).getCustomRenderer().renderByItem(stack, ItemDisplayContext.NONE, pose, source, LIGHT, OVERLAY);
        } else {
            if (state.is(Blocks.LAVA)) state = Blocks.ORANGE_STAINED_GLASS.defaultBlockState();
            if (state.is(Blocks.WATER)) state = Blocks.LIGHT_BLUE_STAINED_GLASS.defaultBlockState();
            mc.getBlockRenderer().renderSingleBlock(state, pose, source, LIGHT, OVERLAY);
        }
        pose.popPose();
    }

    static void drawItems(Part part, PoseStack pose, MultiBufferSource buffer, List<Item> placed) {
        if (part.items().isEmpty()) return;
        var mc = Minecraft.getInstance();
        pose.pushPose();
        pose.translate(part.pos().getX(), part.pos().getY(), part.pos().getZ());
        for (int i = 0; i < part.items().size(); i++) {
            if (placed != null && placed.remove(part.items().get(i))) continue;
            pose.pushPose();
            pose.translate(.2 + .3 * (i % 3), 1.03, part.items().size() > 3 ? .3 + .4 * (i / 3) : .5);
            pose.mulPose(Axis.XP.rotationDegrees(90));
            pose.scale(.32f, .32f, .32f);
            mc.getItemRenderer().renderStatic(new ItemStack(part.items().get(i)), ItemDisplayContext.NONE, LIGHT, OVERLAY, pose, buffer, mc.level, i);
            pose.popPose();
        }
        pose.popPose();
    }
}
