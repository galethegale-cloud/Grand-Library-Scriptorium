package dev.scriptorium;

import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemDisplayContext;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderHandEvent;

@EventBusSubscriber(modid=Scriptorium.ID, value=Dist.CLIENT)
public final class FamiliarHands {
    @SubscribeEvent public static void render(RenderHandEvent event) {
        var stack = event.getItemStack();
        boolean worm = stack.is(Bindery.WORM_EGG.get()) || stack.is(FamiliarRecovery.WORM.get());
        if (!worm && !stack.is(Bindery.KEEPER_EGG.get()) && !stack.is(FamiliarRecovery.KEEPER.get())) return;
        var mc = Minecraft.getInstance();
        var player = mc.player;
        if (player == null || player.isScoping()) return;
        var side = event.getHand() == InteractionHand.MAIN_HAND ? player.getMainArm() : player.getMainArm().getOpposite();
        int sign = side == HumanoidArm.RIGHT ? 1 : -1;
        var pose = event.getPoseStack();
        var buffers = event.getMultiBufferSource();
        int light = event.getPackedLight();
        float swing = Mth.sin(Mth.sqrt(event.getSwingProgress()) * Mth.PI);
        pose.pushPose();
        // The miniature and the player's skinned sleeve share the same moving wrist.
        pose.translate(sign * (.32f - .12f * swing), -.27f - .55f * event.getEquipProgress() + .08f * swing, -.73f - .11f * swing);
        pose.mulPose(Axis.YP.rotationDegrees(sign * swing * 18));
        if (!player.isInvisible() && mc.getEntityRenderDispatcher().getRenderer(player) instanceof PlayerRenderer renderer) {
            pose.pushPose();
            pose.mulPose(Axis.ZP.rotationDegrees(sign * 25));
            pose.mulPose(Axis.XP.rotationDegrees(-59));
            pose.translate(sign * .375f, -.75f, 0);
            if (sign == 1) renderer.renderRightHand(pose,buffers,light,player);
            else renderer.renderLeftHand(pose,buffers,light,player);
            pose.popPose();
        }
        if (worm) pose.translate(0, .03f, -.055f);
        else pose.translate(sign * .018f, .005f, -.01f);
        pose.mulPose(Axis.YP.rotationDegrees(sign * -24));
        float size = worm ? .39f : .35f;
        pose.scale(size,size,size);
        // NONE applies no borrowed item pose. Offset the renderer's ground plane onto the palm.
        pose.translate(0,.31f,0);
        mc.getItemRenderer().renderStatic(player,stack,ItemDisplayContext.NONE,false,pose,buffers,player.level(),light,OverlayTexture.NO_OVERLAY,0);
        pose.popPose();
        event.setCanceled(true);
    }
}
