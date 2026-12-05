package dev.scriptorium;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;

final class FamiliarItemRenderer extends BlockEntityWithoutLevelRenderer {
    private final BookwormModel worm = new BookwormModel();
    private final KeeperModel keeper = new KeeperModel();
    private final net.minecraft.client.model.geom.ModelPart eyes = KeeperModel.eyes();
    FamiliarItemRenderer(Minecraft mc) {
        super(mc.getBlockEntityRenderDispatcher(),mc.getEntityModels());
        keeper.pose(0,0,0,0,0,100);
    }
    static void register(RegisterClientExtensionsEvent event) {
        event.registerItem(new IClientItemExtensions() {
            private FamiliarItemRenderer renderer;
            @Override public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                if (renderer==null) renderer=new FamiliarItemRenderer(Minecraft.getInstance());
                return renderer;
            }
        },Bindery.WORM_EGG.get(),Bindery.KEEPER_EGG.get(),FamiliarRecovery.WORM.get(),FamiliarRecovery.KEEPER.get());
    }
    @Override public void renderByItem(ItemStack stack,ItemDisplayContext display,PoseStack pose,MultiBufferSource buffers,int light,int overlay) {
        boolean isWorm=stack.is(Bindery.WORM_EGG.get()) || stack.is(FamiliarRecovery.WORM.get());
        float size=isWorm?.85f:.64f;
        pose.pushPose();
        pose.translate(.5,.19+1.5*size,.5);
        pose.scale(size,-size,-size);
        if(isWorm) worm.root().render(pose,buffers.getBuffer(RenderType.entityCutoutNoCull(WorkerRenderers.WORM)),light,overlay);
        else {
            keeper.root().render(pose,buffers.getBuffer(RenderType.entityCutoutNoCull(WorkerRenderers.INK)),light,overlay);
            keeper.root().getChild("head").translateAndRotate(pose);
            eyes.render(pose,buffers.getBuffer(RenderType.eyes(WorkerRenderers.INK)),15728880,overlay);
        }
        pose.popPose();
    }
}
