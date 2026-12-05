package dev.scriptorium;

import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.util.Mth;

final class BookwormModel extends HierarchicalModel<BookWorm> {
    private final ModelPart root, head, shell, tail;
    private final ModelPart[] feet = new ModelPart[8];
    static void cube(PartDefinition p,String name,int u,int v,float x,float y,float z,float w,float h,float d){
        p.addOrReplaceChild(name,CubeListBuilder.create().texOffs(u,v).addBox(x,y,z,w,h,d),PartPose.ZERO);
    }
    BookwormModel() {
        var mesh=new MeshDefinition();var top=mesh.getRoot();
        cube(top,"body",0,0,-2.7f,19,-5,5.4f,4,11);
        var face=top.addOrReplaceChild("head",CubeListBuilder.create(),PartPose.offset(0,21,-5.3f));
        cube(face,"muzzle",0,0,-2.65f,-2,-4.15f,5.3f,3.95f,4.5f);
        for(int i=0;i<2;i++){
            int s=i==0?-1:1;
            cube(face,"eye"+i,70,0,s*1.62f-.59f,-1.25f,-4.24f,1.18f,1.35f,.18f);
            cube(face,"glint"+i,80,0,s*1.62f-.34f,-1.15f,-4.35f,.44f,.48f,.16f);
            cube(face,"cheek"+i,90,0,s*1.70f-.52f,.28f,-4.23f,1.04f,.52f,.14f);
            for(int j=0;j<4;j++){
                var leg=top.addOrReplaceChild("foot"+(i*4+j),CubeListBuilder.create(),
                    PartPose.offset(s*2.15f,22,-5.6f+j*3.3f));
                cube(leg,"paw",0,0,s<0?-1.25f:-.15f,0,-.75f,1.4f,2,1.5f);
            }
        }
        var end=top.addOrReplaceChild("tail",CubeListBuilder.create(),PartPose.offset(0,21.4f,4.7f));
        for(int i=0;i<4;i++)cube(end,"ring"+i,0,0,-2+i*.38f,-1.55f+i*.32f,i*1.7f,4-i*.76f,3.1f-i*.57f,2.2f);
        var book=top.addOrReplaceChild("book",CubeListBuilder.create(),PartPose.offset(0,15.0f,0));
        cube(book,"rounded_binding",0,35,-1.22f,-.65f,-6.7f,2.44f,1.5f,13.4f);
        for(int j=0;j<3;j++)cube(book,"band"+j,70,12,-1.30f,-.78f,-5.6f+4.75f*j,2.6f,1.72f,.68f);
        for(int i=0;i<2;i++){
            int s=i==0?-1:1;
            var cover=book.addOrReplaceChild("cover"+i,CubeListBuilder.create(),PartPose.offsetAndRotation(s*.84f,.1f,0,0,0,-s*.53f));
            cube(cover,"pages",32,36,s<0?-.6f:-1.12f,.45f,-6.25f,1.72f,7.7f,12.5f);
            cube(cover,"binding",0,64,s<0?-1.15f:.53f,0,-6.7f,.62f,8.65f,13.4f);
        }
        root=LayerDefinition.create(mesh,128,128).bakeRoot();
        head=root.getChild("head");shell=root.getChild("book");tail=root.getChild("tail");
        for(int i=0;i<8;i++)feet[i]=root.getChild("foot"+i);
    }
    public ModelPart root(){return root;}
    public void setupAnim(BookWorm e,float step,float speed,float age,float yaw,float pitch){
        pose(e.pose(),step,speed,age,yaw,pitch);
    }
    void pose(int mood,float step,float speed,float age,float yaw,float pitch){
        head.yRot=Mth.clamp(yaw,-35,35)*Mth.DEG_TO_RAD;head.xRot=Mth.clamp(pitch,-15,15)*Mth.DEG_TO_RAD;
        tail.yRot=Mth.sin(step*.8f)*speed*.2f;shell.zRot=Mth.sin(step)*speed*.035f;
        head.zRot=0;shell.xRot=0;tail.xRot=0;
        if(mood==FamiliarCare.ASKING){head.xRot-=.24f;head.zRot=.17f*Mth.sin(age*.10f);tail.yRot+=.35f*Mth.sin(age*.16f);}
        if(mood==FamiliarCare.SCRITCHED){head.zRot=.22f*Mth.sin(age*.34f);shell.zRot+=.10f*Mth.sin(age*.26f);tail.xRot=-.22f;}
        if(mood==FamiliarCare.DRINKING){head.xRot+=.32f+.14f*Mth.sin(age*.3f);shell.xRot=.08f;}
        for(int i=0;i<8;i++)feet[i].xRot=Mth.cos(step*1.4f+(i%4+i/4)*Mth.PI)*speed*.45f;
    }
}
