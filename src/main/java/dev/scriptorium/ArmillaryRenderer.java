package dev.scriptorium;

import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.blockentity.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;

final class ArmillaryRenderer implements BlockEntityRenderer<ArmillaryEntity>{
    private static final ResourceLocation BANDS=Scriptorium.id("textures/entity/sidereal_bands.png");
    private static final int[] COLORS={0xffb18a,0xe7b451,0x95c5ab,0xe2ad60,0x8fdbd2,0xbc8dff,0x8ef3bc};
    private static final float[] INCLINATIONS={32,85,54,111,25,67,103};
    private static final float[] SPEED={.14f,-.21f,.17f,-.24f,.31f,-.33f,.27f};
    private static final int SEGMENTS=48;
    private static final float[] COS=new float[SEGMENTS+1],SIN=new float[SEGMENTS+1];
    static{for(int i=0;i<=SEGMENTS;i++){double angle=2*Math.PI*i/SEGMENTS;COS[i]=(float)Math.cos(angle);SIN[i]=(float)Math.sin(angle);}}
    ArmillaryRenderer(BlockEntityRendererProvider.Context ctx){}
    public AABB getRenderBoundingBox(ArmillaryEntity a){return new AABB(a.getBlockPos()).inflate(a.large()?2.1:0);}
    public void render(ArmillaryEntity a,float partial,PoseStack pose,MultiBufferSource buffers,int light,int overlay){
        if(!a.large()||a.getLevel()==null)return;
        long t=a.getLevel().getGameTime();
        if(!a.formed&&a.previewUntil>t)preview(a,pose,buffers);
        if(!a.formed)return;
        double time=t+partial;pose.pushPose();pose.translate(.5,.5,.5);
        var mesh=buffers.getBuffer(RenderType.entityCutoutNoCull(BANDS));
        for(int i=0;i<7;i++){
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees((float)((time*SPEED[i]+i*41)%360)));
            pose.mulPose(Axis.XP.rotationDegrees(INCLINATIONS[i]+9*(float)Math.sin(time*.006+i)));
            pose.mulPose(Axis.ZP.rotationDegrees((float)((time*SPEED[(i+3)%7])%360)));
            ring(mesh,pose.last(),1.88f-i*.22f,i<4?.071f:.049f,i<4?.047f:.025f,COLORS[i],i<4?light:LightTexture.FULL_BRIGHT,i);
            pose.popPose();
        }
        pose.mulPose(Axis.YP.rotationDegrees((float)((time*1.5)%360)));
        if(a.buffer>0){
            float radius=.11f+.34f*(float)Math.cbrt(a.buffer/(double)ArmillaryEntity.CAPACITY);
            orb(mesh,pose.last(),radius,0x98ff4b);
            pose.mulPose(Axis.ZP.rotationDegrees(52));orb(mesh,pose.last(),radius*.84f,0xe4ff89);
        }
        pose.popPose();
    }
    private static void preview(ArmillaryEntity a,PoseStack pose,MultiBufferSource buffers){
        var l=a.getLevel();var centre=a.getBlockPos();var lines=buffers.getBuffer(RenderType.lines());
        for(var pos:BlockPos.betweenClosed(centre.offset(-2,-2,-2),centre.offset(2,2,2))){
            if(ArmillarySite.correct(l,centre,pos))continue;
            int x=pos.getX()-centre.getX(),y=pos.getY()-centre.getY(),z=pos.getZ()-centre.getZ();
            boolean occupied=!l.getBlockState(pos).isAir(),corner=Math.abs(x)+Math.abs(y)+Math.abs(z)==6;
            LevelRenderer.renderLineBox(pose,lines,x+.04,y+.04,z+.04,x+.96,y+.96,z+.96,occupied?1:corner?.82f:1,occupied?.15f:corner?.48f:.86f,occupied?.13f:corner?1:.38f,.9f);
        }
    }
    private static void v(VertexConsumer mesh,PoseStack.Pose pose,float x,float y,float z,int rgb,float u,float v,int light,float nx,float ny,float nz){
        mesh.addVertex(pose,x,y,z).setColor(0xff000000|rgb).setUv(u,v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose,nx,ny,nz);
    }
    private static void ring(VertexConsumer mesh,PoseStack.Pose p,float r,float width,float depth,int rgb,int light,int band){
        for(int i=0;i<SEGMENTS;i++){
            float u=(i%4)/4f,next=u+.25f;
            for(int face=0;face<4;face++)for(int j=0;j<4;j++){
                boolean b=j==2||j==3;int k=b?i+1:i;
                boolean opposite=j==1||j==2;
                float radius=switch(face){case 0,1->opposite?r-width:r;case 2->r;default->r-width;};
                float y=switch(face){case 0->depth;case 1->-depth;default->opposite?-depth:depth;};
                float direction=face==2?1:face==3?-1:0;
                v(mesh,p,radius*COS[k],y,radius*SIN[k],rgb,b?next:u,(band<4?0f:.5f)+(opposite?.46875f:.03125f),light,direction*COS[k],face==0?1:face==1?-1:0,direction*SIN[k]);
            }
        }
    }
    private static void orb(VertexConsumer m,PoseStack.Pose p,float r,int color){
        for(int i=0;i<4;i++)for(int sign:new int[]{1,-1}){
            int j=i*12,k=(i+1)*12;
            v(m,p,0,r*sign,0,color,.5f,.2f,LightTexture.FULL_BRIGHT,0,sign,0);
            v(m,p,r*COS[j],0,r*SIN[j],color,0,.4f,LightTexture.FULL_BRIGHT,COS[j],0,SIN[j]);
            v(m,p,r*COS[k],0,r*SIN[k],color,1,.4f,LightTexture.FULL_BRIGHT,COS[k],0,SIN[k]);
            v(m,p,0,r*sign,0,color,.5f,.2f,LightTexture.FULL_BRIGHT,0,sign,0);
        }
    }
}
