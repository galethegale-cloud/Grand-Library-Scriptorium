package dev.scriptorium;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.*;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.util.Mth;

/** The familiar's ink body pours from an upright, brass-necked inkwell. */
final class KeeperModel extends HierarchicalModel<BookKeeper> {
    private final ModelPart root, well;
    private final ModelPart[] legs=new ModelPart[8];
    private static final float[] YAW={-.74f,-.29f,.24f,.72f};
    KeeperModel(){
        var mesh=new MeshDefinition();
        var top=mesh.getRoot();
        var well=top.addOrReplaceChild("inkwell",CubeListBuilder.create(),PartPose.offset(0,14,5.4f));
        add(well,"foot",0,40,-4.75f,2,-4.8f,9.5f,1.3f,9.6f);
        add(well,"ink reservoir",0,14,-5.7f,-4.9f,-5.4f,11.4f,7.2f,10.8f);
        add(well,"shoulder",0,14,-4.7f,-6.25f,-4.6f,9.4f,1.6f,9.2f);
        add(well,"bottle neck",0,14,-2.9f,-8,-2.9f,5.8f,2.2f,5.8f);
        add(well,"ink opening",0,0,-2.8f,-8.12f,-2.8f,5.6f,.25f,5.6f);
        for(int i=0;i<2;i++){
            add(well,"rim cross "+i,0,40,-3.8f,-8.5f,i==0?-3.7f:2.75f,7.6f,1.5f,.95f);
            add(well,"rim side "+i,0,40,i==0?-3.8f:2.85f,-8.5f,-2.8f,.95f,1.5f,5.6f);
        }
        add(well,"left highlight",36,15,-5.8f,-4,-3,.25f,4.5f,.75f);
        add(well,"right highlight",36,15,4.2f,-4,-5.48f,1,3,.2f);
        add(well,"ink spilling over lip",0,0,-1.8f,-8.6f,-4.0f,3.5f,.8f,2.5f);
        add(well,"throat of ink",0,0,-1.7f,-8,-4.4f,3.4f,4.5f,1.8f);
        add(well,"running ink",0,0,-2.2f,-5.1f,-5.9f,4.3f,6.1f,2.5f);
        add(top,"ink thorax",0,0,-3.5f,13,-4.5f,7,5.6f,8);
        var h=top.addOrReplaceChild("head",CubeListBuilder.create(),PartPose.offset(0,15.1f,-4.0f));
        add(h,"brow",0,0,-3.8f,-2.6f,-5.6f,7.6f,4.8f,5.8f);
        add(h,"lower drop",0,0,-2.6f,.6f,-5.2f,5.2f,2.6f,4);
        for(int side=0;side<2;side++)for(int j=0;j<4;j++){
            int sign=side==0?-1:1;int index=side*4+j;
            var leg=top.addOrReplaceChild("leg"+index,CubeListBuilder.create(),PartPose.offsetAndRotation(sign*2.6f,15.5f,-3.3f+2.05f*j,0,sign*YAW[j],0));
            var upper=leg.addOrReplaceChild("ink arc",CubeListBuilder.create(),PartPose.rotation(0,0,-sign*.55f));
            add(upper,"upper",0,0,sign<0?-6.6f:0,-.7f,-.8f,6.6f,1.4f,1.6f);
            var fore=leg.addOrReplaceChild("lower arc",CubeListBuilder.create(),PartPose.offsetAndRotation(sign*5.6f,-3.4f,0,0,0,sign*.99f));
            add(fore,"foreleg",0,0,sign<0?-8.1f:0,-.62f,-.62f,8.1f,1.24f,1.24f);
            add(fore,"nib socket",0,40,sign<0?-8.5f:7.55f,-.8f,-.8f,.95f,1.6f,1.6f);
            add(fore,"quill nib",0,40,sign<0?-10.4f:8.2f,-.40f,-.9f,2.2f,.8f,1.8f);
            add(fore,"split tip",39,40,sign<0?-11.65f:10.3f,-.22f,-.45f,1.35f,.44f,.9f);
        }
        root=LayerDefinition.create(mesh,64,64).bakeRoot();this.well=root.getChild("inkwell");
        for(int i=0;i<8;i++)legs[i]=root.getChild("leg"+i);
    }
    private static void add(PartDefinition parent,String name,int u,int v,float x,float y,float z,float dx,float dy,float dz){
        parent.addOrReplaceChild(name,CubeListBuilder.create().texOffs(u,v).addBox(x,y,z,dx,dy,dz),PartPose.ZERO);
    }
    public ModelPart root(){return root;}
    public void setupAnim(BookKeeper entity,float limb,float amount,float age,float yaw,float pitch){
        pose(limb,amount,age,yaw,pitch,age-entity.lastCraftTick);
        if(entity.pose()==FamiliarCare.PRESENTING){
            legs[0].zRot-=.70f;legs[4].zRot+=.70f;legs[0].yRot-=.28f;legs[4].yRot+=.28f;root.getChild("head").xRot-=.15f;
        }else if(entity.pose()==FamiliarCare.DRINKING){well.xRot+=.10f;root.getChild("head").xRot+=.28f+.09f*Mth.sin(age*.35f);}
        float watching=age-entity.lastObserveTick;
        if(watching>=0 && watching<15) {
            float tilt=.13f+.08f*Mth.cos(age*.17f);
            root.getChild("head").xRot+=tilt;
            legs[0].zRot-=.33f; legs[4].zRot+=.33f;
            legs[0].yRot-=tilt; legs[4].yRot+=tilt;
        }
    }
    void pose(float limb,float amount,float age,float yaw,float pitch,float elapsed){
        root.getChild("head").yRot=yaw*Mth.DEG_TO_RAD*.6f;root.getChild("head").xRot=pitch*Mth.DEG_TO_RAD*.4f;
        well.xRot=.025f*Mth.sin(age*.08f);
        float writing=elapsed>=0&&elapsed<24?Mth.sin(elapsed*Mth.PI/24):0;
        for(int i=0;i<8;i++){int s=i<4?-1:1;int j=i%4;float phase=limb*.75f+j*1.65f+(i<4?0:Mth.PI);
            legs[i].yRot=s*(YAW[j]+.31f*Mth.cos(phase)*amount);legs[i].zRot=s*.18f*Mth.sin(phase)*amount;
            if(j==0){float stroke=Mth.sin(elapsed*1.25f+s);legs[i].yRot+=s*writing*(.35f+.25f*stroke);legs[i].zRot+=s*writing*.28f*stroke;}}
    }
    static ModelPart eyes(){var mesh=new MeshDefinition();var r=mesh.getRoot();
        for(int i=0;i<2;i++){int s=i==0?-1:1;add(r,"cyan eye "+i,0,55,i==0?-3.05f:.85f,-1.75f,-5.73f,2.2f,1.25f,.25f);
            add(r,"violet eye "+i,16,55,s*2.5f-.42f,-.12f,-5.73f,.85f,.75f,.25f);}
        return LayerDefinition.create(mesh,64,64).bakeRoot();}
}
