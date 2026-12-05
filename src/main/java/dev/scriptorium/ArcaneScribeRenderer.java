package dev.scriptorium;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.AllayModel;
import net.minecraft.client.model.geom.*;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.animal.allay.Allay;

final class ArcaneScribeRenderer extends AllayRenderer{
    ArcaneScribeRenderer(EntityRendererProvider.Context c){super(c);
        var mesh=new MeshDefinition();var hat=CubeListBuilder.create().texOffs(0,0).addBox(-3.5f,-5.4f,-3.5f,7,.6f,7)
            .addBox(-2,-7.3f,-2,4,2,4).addBox(-1.4f,-8.8f,-1.4f,3,1.6f,3).addBox(-.65f,-10,-.8f,1.7f,1.3f,1.8f).addBox(.1f,-10.8f,-.4f,1,.9f,1);
        var root=mesh.getRoot();root.addOrReplaceChild("hat",hat,PartPose.ZERO);
        var rims=CubeListBuilder.create().texOffs(32,0).addBox(-2.55f,-2.9f,-2.8f,5.1f,.25f,.25f);
        for(float x:new float[]{-2.42f,.25f}){rims.addBox(x,-2.8f,-2.78f,.26f,1.45f,.22f).addBox(x+1.6f,-2.8f,-2.78f,.26f,1.45f,.22f).addBox(x,-1.44f,-2.78f,1.86f,.25f,.22f);}
        root.addOrReplaceChild("rims",rims,PartPose.ZERO);var accessories=LayerDefinition.create(mesh,64,32).bakeRoot();
        addLayer(new RenderLayer<Allay,AllayModel>(this){public void render(PoseStack p,MultiBufferSource buffers,int light,Allay e,float a,float b,float t,float age,float yaw,float pitch){
            if(e.isInvisible())return;p.pushPose();var head=getParentModel().root();head.translateAndRotate(p);head.getChild("head").translateAndRotate(p);
            if(e instanceof ArcaneScribe s&&s.pose()==FamiliarCare.ASKING)p.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(10*(float)Math.sin(age*.12)));
            accessories.render(p,buffers.getBuffer(RenderType.entityCutoutNoCull(Scriptorium.id("textures/entity/scribe_attire.png"))),light,OverlayTexture.NO_OVERLAY);p.popPose();
            p.pushPose();head.translateAndRotate(p);head.getChild("body").translateAndRotate(p);p.translate(-.18,.17,-.12);p.scale(.24f,-.24f,.24f);
            c.getItemRenderer().renderStatic(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.FEATHER),net.minecraft.world.item.ItemDisplayContext.FIXED,light,OverlayTexture.NO_OVERLAY,p,buffers,e.level(),e.getId());p.popPose();
        }});
    }
}
