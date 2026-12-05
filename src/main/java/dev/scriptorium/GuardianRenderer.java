package dev.scriptorium;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

final class GuardianRenderer extends MobRenderer<ArchiveGuardian,GuardianRenderer.Model> {
    static final class Model extends HierarchicalModel<ArchiveGuardian>{
        final KeeperModel keeper;final BookwormModel worm;
        Model(boolean spider){keeper=spider?new KeeperModel():null;worm=spider?null:new BookwormModel();}
        public ModelPart root(){return keeper!=null?keeper.root():worm.root();}
        public void setupAnim(ArchiveGuardian e,float limb,float amount,float age,float yaw,float pitch){
            if(keeper!=null)keeper.pose(limb,amount,age,yaw,pitch,-1);
            else worm.pose(0,limb,amount,age,yaw,pitch);
        }
    }
    final boolean spider;
    final ResourceLocation texture;
    GuardianRenderer(EntityRendererProvider.Context ctx,boolean spider){
        super(ctx,new Model(spider),spider?.59f:.34f);this.spider=spider;
        texture=Scriptorium.id("textures/entity/lost_"+(spider?"book_keeper":"bookworm")+".png");
        if(spider){
            var eyes=KeeperModel.eyes();
            addLayer(new RenderLayer<>(this){
                public void render(PoseStack pose,MultiBufferSource buffers,int light,ArchiveGuardian e,float a,float b,float partial,float age,float yaw,float pitch){
                    if(e.isInvisible())return;pose.pushPose();getParentModel().root().getChild("head").translateAndRotate(pose);
                    eyes.render(pose,buffers.getBuffer(RenderType.eyes(texture)),15728880,OverlayTexture.NO_OVERLAY);pose.popPose();
                }
            });
        }
    }
    protected void scale(ArchiveGuardian e,PoseStack pose,float tick){if(spider)pose.scale(.86f,.86f,.86f);}
    public ResourceLocation getTextureLocation(ArchiveGuardian e){return texture;}
}
