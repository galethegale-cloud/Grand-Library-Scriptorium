package dev.scriptorium;

import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.*;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.util.Mth;

/** Coordinates are model pixels; Y=24 is the floor, and negative Z faces the reader. */
final class LibrarianModel extends HierarchicalModel<GrandLibrarian> {
    final ModelPart root,head,caneArm,bookArm,rightLeg,leftLeg;
    private static final int IRON=0,RUST=1,PURPLE=2,WINE=3,GOLD=4,LEATHER=5,PAGE=6,AMETHYST=7;
    private static void box(PartDefinition group,String name,int material,float x,float y,float z,float w,float h,float d){
        int u=(material%2)*128,v=(material/2)*64;
        group.addOrReplaceChild(name,CubeListBuilder.create().texOffs(u,v).addBox(x,y,z,w,h,d),PartPose.ZERO);
    }
    private static PartDefinition joint(PartDefinition parent,String name,float x,float y,float z){
        return parent.addOrReplaceChild(name,CubeListBuilder.create(),PartPose.offset(x,y,z));
    }
    LibrarianModel(){
        var mesh=new MeshDefinition();var r=mesh.getRoot();
        var h=joint(r,"head",0,-23.5f,-2.1f);
        box(h,"weathered face",IRON,-6,-10,-5.3f,12,11,10);
        box(h,"hood crown",PURPLE,-6.7f,-11.7f,-5.9f,13.4f,2.7f,11.9f);
        box(h,"hood back",PURPLE,-6.65f,-9.2f,3.7f,13.3f,12,3);
        for(int side:new int[]{-1,1}){
            float x=side<0?-7:5.6f;box(h,"hood cheek "+side,PURPLE,x,-9.1f,-5.6f,1.5f,11.5f,9.5f);
            box(h,"spectacle frame "+side,GOLD,side<0?-5.75f:1.15f,-6.25f,-5.65f,4.6f,3.25f,.5f);
            box(h,"deep eye socket "+side,LEATHER,side<0?-5.25f:1.65f,-5.85f,-5.97f,3.6f,2.4f,.4f);
            box(h,"amethyst eye "+side,AMETHYST,side<0?-4.1f:1.8f,-5.4f,-6.18f,2.4f,1.35f,.36f);
            box(h,"iron brow "+side,IRON,side<0?-5.6f:.85f,-7.7f,-6.05f,4.75f,1.65f,2.5f);
        }
        box(h,"spectacle bridge",GOLD,-1.3f,-5.45f,-5.95f,2.6f,.72f,.65f);
        box(h,"golem nose",IRON,-1.55f,-4.7f,-7.7f,3.1f,4.75f,2.9f);
        box(h,"beard jaw",RUST,-5.6f,-1.15f,-5.85f,11.2f,4,8.5f);
        for(int i=-2;i<=2;i++){
            int length=5+(2-Math.abs(i))*2;float z=-6.1f-(2-Math.abs(i))*.53f;
            box(h,"beard lock "+i,RUST,i*2.05f-1.2f,1.1f,z,2.65f,length,3.2f);
            box(h,"beard point "+i,RUST,i*2.05f-.85f,1+length,z+.25f,1.9f,1.4f,2.3f);
        }

        box(r,"shoulders",IRON,-12.4f,-23,-6.5f,24.8f,11,13);
        box(r,"torso",WINE,-10.8f,-15.5f,-6.2f,21.6f,16.5f,13.5f);
        box(r,"mantle",PURPLE,-13.8f,-23.8f,-7.25f,27.6f,5.5f,15);
        box(r,"mantle fringe",GOLD,-13.85f,-19.45f,-7.35f,27.7f,1,15.2f);
        box(r,"robe back",PURPLE,-11.7f,-18.6f,6.15f,23.4f,33.4f,2.6f);
        box(r,"back hem",GOLD,-11.9f,13.7f,6.05f,23.8f,1.2f,2.85f);
        for(int side:new int[]{-1,1}){
            float x=side<0?-11.15f:3.25f;
            box(r,"stole "+side,PURPLE,x,-19.15f,-7.65f,7.9f,32.7f,2.45f);
            box(r,"embroidered edge "+side,GOLD,side<0?-4.1f:3.2f,-19.2f,-7.74f,1,32.9f,2.65f);
            box(r,"hem "+side,GOLD,x,12.1f,-7.82f,7.95f,1.4f,2.7f);
            for(int j=0;j<4;j++){
                float mid=x+3.8f,y=-13+j*6;
                box(r,"stole star "+side+" "+j,GOLD,mid-.6f,y,-7.85f,1.2f,2.7f,.3f);
                box(r,"stole ray "+side+" "+j,GOLD,mid-1.5f,y+1,-7.87f,3,.7f,.32f);
            }
        }
        box(r,"waist belt",LEATHER,-11.5f,-2.2f,-7.95f,23,3.6f,16);
        box(r,"belt clasp",GOLD,-2.1f,-2.65f,-8.5f,4.2f,4.4f,1.1f);
        box(r,"seal",AMETHYST,-.9f,-1.75f,-8.65f,1.8f,2.5f,.4f);
        box(r,"hanging book",LEATHER,8.5f,.25f,-4,4.25f,7.25f,5.3f);
        box(r,"folio edges",PAGE,12.6f,.75f,-3.6f,.65f,6.3f,4.5f);
        for(int side:new int[]{-1,1}){
            boolean cane=side<0;var arm=joint(r,cane?"cane_arm":"book_arm",side*13,-20,0);
            box(arm,"shoulder",IRON,-4.5f,-1.6f,-5.55f,9,9.2f,10.6f);
            box(arm,"shoulder robe",PURPLE,-4.85f,-2.3f,-5.9f,9.7f,8,11.5f);
            box(arm,"sleeve trim",GOLD,-4.95f,4.2f,-5.98f,9.9f,1.4f,11.65f);
            box(arm,"iron forearm",IRON,-3.9f,6,-4.45f,7.8f,14.3f,8.9f);
            box(arm,"bracer",LEATHER,-4.15f,15.2f,-4.6f,8.3f,4.4f,9.3f);
            box(arm,"knuckles",IRON,-3.7f,19.6f,-4.8f,7.4f,4.8f,9);
            if(cane){
                box(arm,"cane handle",LEATHER,-2.2f,20.1f,-8.6f,4.4f,2.6f,7);
                box(arm,"cane haft",LEATHER,-1.25f,21.8f,-8,2.5f,21.45f,2.5f);
                box(arm,"ferrule",GOLD,-1.45f,41.7f,-8.15f,2.9f,2.25f,2.85f);
                box(arm,"lamp chain",GOLD,-.35f,22.7f,-10.8f,.7f,2.45f,.7f);
                box(arm,"lantern hook",GOLD,-.6f,20.8f,-11.3f,1.2f,2,4);
                box(arm,"lamp cap",GOLD,-2,24.9f,-12.3f,4,1.2f,3.6f);
                box(arm,"amethyst lamp",AMETHYST,-1.45f,26,-12,2.9f,3.9f,3);
                box(arm,"lamp frame",GOLD,-1.85f,29.85f,-12.25f,3.7f,.95f,3.5f);
            }
            var leg=joint(r,cane?"right_leg":"left_leg",side*5.7f,0,0);
            box(leg,"robe skirt",WINE,-4.8f,0,-6.3f,9.6f,12.7f,12.2f);
            box(leg,"iron shin",IRON,-4.2f,11,-4.7f,8.4f,11,9.4f);
            box(leg,"broad foot",IRON,-4.6f,19.9f,-6.15f,9.2f,4.1f,11.7f);
        }
        root=LayerDefinition.create(mesh,256,256).bakeRoot();
        head=root.getChild("head");caneArm=root.getChild("cane_arm");bookArm=root.getChild("book_arm");
        rightLeg=root.getChild("right_leg");leftLeg=root.getChild("left_leg");
    }
    public ModelPart root(){return root;}
    @Override public void setupAnim(GrandLibrarian mob,float walk,float stride,float age,float yaw,float pitch){
        float gait=Mth.sin(walk*.55f)*Math.min(.55f,stride);
        head.yRot=yaw*Mth.DEG_TO_RAD*.65f;head.xRot=pitch*Mth.DEG_TO_RAD*.55f;
        rightLeg.xRot=gait*.48f;leftLeg.xRot=-rightLeg.xRot;
        caneArm.xRot=-gait*.24f-.025f;bookArm.xRot=mob.showing().isEmpty()?gait*.32f:-1.15f+.045f*Mth.sin(age*.07f);
        bookArm.zRot=mob.showing().isEmpty()?0:.18f;
    }
}
