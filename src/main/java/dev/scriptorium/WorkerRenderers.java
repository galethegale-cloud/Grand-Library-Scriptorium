package dev.scriptorium;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.*;
import net.minecraft.client.model.geom.*;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
final class WorkerRenderers{
 static final ResourceLocation WORM=Scriptorium.id("textures/entity/bookworm.png");
 static class Worm extends MobRenderer<BookWorm,BookwormModel>{
  Worm(EntityRendererProvider.Context c){super(c,new BookwormModel(),.34f);}
  public ResourceLocation getTextureLocation(BookWorm e){return WORM;}
 }
 static final ResourceLocation INK=Scriptorium.id("textures/entity/book_keeper.png");
 static class Keeper extends MobRenderer<BookKeeper,KeeperModel>{
  Keeper(EntityRendererProvider.Context c){super(c,new KeeperModel(),.59f);var eyes=KeeperModel.eyes();
   addLayer(new RenderLayer<BookKeeper,KeeperModel>(this){public void render(PoseStack p,MultiBufferSource buf,int light,BookKeeper e,float a,float b,float t,float age,float yaw,float pitch){
    int icon=e.giftIcon()-1;if(e.isInvisible()||e.pose()!=FamiliarCare.PRESENTING||icon<0||icon>=FamiliarCare.GIFTS.length)return;
    p.pushPose();p.translate(0,.72,-.62);p.scale(.43f,-.43f,-.43f);
    net.minecraft.client.Minecraft.getInstance().getItemRenderer().renderStatic(new net.minecraft.world.item.ItemStack(FamiliarCare.GIFTS[icon]),net.minecraft.world.item.ItemDisplayContext.FIXED,light,OverlayTexture.NO_OVERLAY,p,buf,e.level(),e.getId());p.popPose();}});
   addLayer(new RenderLayer<BookKeeper,KeeperModel>(this){public void render(PoseStack p,MultiBufferSource buf,int light,BookKeeper e,float a,float b,float t,float age,float yaw,float pitch){
    if(e.isInvisible())return;p.pushPose();getParentModel().root().getChild("head").translateAndRotate(p);
    eyes.render(p,buf.getBuffer(RenderType.eyes(INK)),15728880,OverlayTexture.NO_OVERLAY);p.popPose();}});}
  public ResourceLocation getTextureLocation(BookKeeper e){return INK;}
  protected void scale(BookKeeper e,PoseStack p,float tick){p.scale(.86f,.86f,.86f);}
 }
}
