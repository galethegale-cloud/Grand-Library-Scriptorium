package dev.scriptorium;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.AABB;

final class ArcaneWorkRenderer implements BlockEntityRenderer<ArcaneStation> {
    private static final ResourceLocation GALACTIC = ResourceLocation.withDefaultNamespace("alt");
    private static final Component[] LETTERS = new Component[7];
    static {
        String letters = "ARCHIVE";
        for (int i = 0; i < letters.length(); i++) {
            LETTERS[i] = Component.literal(letters.substring(i, i + 1)).withStyle(style -> style.withFont(GALACTIC));
        }
    }
    private final BlockEntityRendererProvider.Context context;
    ArcaneWorkRenderer(BlockEntityRendererProvider.Context context) { this.context = context; }

    public AABB getRenderBoundingBox(ArcaneStation station) { return new AABB(station.getBlockPos()).expandTowards(0, 1, 0); }

    public void render(ArcaneStation station, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (station.getLevel() == null || station.displayItems.isEmpty()) return;
        double time = station.getLevel().getGameTime() + partial;
        int count = station.displayItems.size();
        for (int slot = 0; slot < count; slot++) {
            double angle = time * .025 + 2 * Math.PI * slot / count;
            double radius = count > 1 ? .32 : 0;
            pose.pushPose();
            pose.translate(.5 + Math.cos(angle) * radius, 1.2 + .045 * Math.sin(angle * 3), .5 + Math.sin(angle) * radius);
            pose.pushPose();
            pose.mulPose(Axis.YP.rotation((float)angle));
            pose.scale(.36f, .36f, .36f);
            context.getItemRenderer().renderStatic(station.displayItems.get(slot), ItemDisplayContext.FIXED, light, overlay, pose, buffers, station.getLevel(), slot);
            pose.popPose();
            for (int i = 0; i < 3; i++) {
                double orbit = -angle + i * Math.PI * 2 / 3;
                pose.pushPose();
                pose.translate(.22 * Math.cos(orbit), .04 * Math.sin(orbit * 2), .22 * Math.sin(orbit));
                pose.mulPose(Axis.YP.rotation((float)(Math.PI / 2 - orbit)));
                pose.scale(.010f, -.010f, .010f);
                context.getFont().drawInBatch(LETTERS[(slot + i) % LETTERS.length], -2, -3, 0xffbca0ff, false,
                    pose.last().pose(), buffers, Font.DisplayMode.NORMAL, 0, LightTexture.FULL_BRIGHT);
                pose.popPose();
            }
            pose.popPose();
        }
    }
}
