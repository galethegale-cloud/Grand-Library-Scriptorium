package dev.scriptorium;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.blockentity.*;
import net.minecraft.world.item.ItemDisplayContext;

final class IndexRenderer implements BlockEntityRenderer<ConnectionNode> {
    private final BlockEntityRendererProvider.Context context;
    IndexRenderer(BlockEntityRendererProvider.Context context){this.context=context;}
    public void render(ConnectionNode n,float partial,PoseStack pose,MultiBufferSource buffers,int light,int overlay){
        if(n.kind()!=Connections.Kind.INDEX||n.sample.isEmpty())return;
        var f=n.getBlockState().getValue(LibraryFurniture.FACING);
        pose.pushPose();pose.translate(.5,0,.5);pose.mulPose(Axis.YP.rotationDegrees(switch(f){case EAST->-90;case WEST->90;case SOUTH->180;default->0;}));
        pose.translate(0,.62,-.27);pose.mulPose(Axis.YP.rotationDegrees(180));pose.pushPose();pose.scale(.35f,.35f,.07f);
        context.getItemRenderer().renderStatic(n.sample,ItemDisplayContext.FIXED,LightTexture.FULL_BRIGHT,overlay,pose,buffers,n.getLevel(),0);pose.popPose();
        var font=context.getFont();String s=IndexReading.format(n.shown);String unit=IndexReading.unit(n.sample);if(!unit.isEmpty())s+=" "+unit;
        pose.translate(0,-.235,.006);float scale=Math.min(.012f,.72f/Math.max(1,font.width(s)));pose.scale(scale,-scale,scale);
        font.drawInBatch(s,-font.width(s)/2f,0,0xff372c26,false,pose.last().pose(),buffers,Font.DisplayMode.NORMAL,0,LightTexture.FULL_BRIGHT);pose.popPose();
    }
}