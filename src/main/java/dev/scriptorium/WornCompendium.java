package dev.scriptorium;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.*;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.client.*;

final class WornCompendium implements ICurioRenderer {
    static final String[] TIERS={"copper","iron","gold","diamond"};
    static void register(){for(var bag:NewContent.BAGS)CuriosRendererRegistry.register(bag.get(),WornCompendium::new);}
    static ModelPart model(){
        var mesh=new MeshDefinition();var r=mesh.getRoot();
        BookwormModel.cube(r,"inner_cover",0,0,-5.5f,-1,2.8f,11,15,0.7f);
        BookwormModel.cube(r,"page_edges",0,32,-5.15f,-.62f,3.45f,10.2f,14.25f,2.1f);
        BookwormModel.cube(r,"outer_cover",0,0,-5.5f,-1,5.5f,11,15,.75f);
        BookwormModel.cube(r,"spine",32,0,-5.85f,-1.1f,2.7f,1.35f,15.2f,3.65f);
        for(int i=0;i<3;i++)BookwormModel.cube(r,"raised_band"+i,52,0,-5.98f,.4f+i*5.5f,2.63f,1.64f,.7f,3.84f);
        BookwormModel.cube(r,"clasp",52,0,4.3f,5.9f,3.2f,1.42f,1.55f,3.2f);
        return LayerDefinition.create(mesh,64,64).bakeRoot();
    }
    private final ModelPart binding=model();
    static ResourceLocation texture(int tier){return Scriptorium.id("textures/entity/compendium_"+TIERS[tier]+".png");}
    public <T extends LivingEntity,M extends EntityModel<T>> void render(ItemStack stack,SlotContext slot,PoseStack pose,
            RenderLayerParent<T,M> parent,MultiBufferSource buffers,int light,float swing,float amount,float partial,float age,float yaw,float pitch){
        if(!(slot.entity() instanceof Player)||!slot.visible()||!(stack.getItem() instanceof Compendium book)||!(parent.getModel() instanceof HumanoidModel<?> model))return;
        pose.pushPose();model.body.translateAndRotate(pose);
        binding.render(pose,buffers.getBuffer(RenderType.entityCutoutNoCull(texture(book.tier))),light,OverlayTexture.NO_OVERLAY);
        pose.popPose();
    }
}
