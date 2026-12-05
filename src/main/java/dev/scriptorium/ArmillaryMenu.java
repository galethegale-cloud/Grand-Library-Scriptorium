package dev.scriptorium;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;

final class ArmillaryMenu extends AbstractContainerMenu {
    final ArmillaryEntity sphere;
    final ContainerData data=new SimpleContainerData(10);
    final Player user;
    static final int[] AMOUNTS={1,10,100,1000,ArmillaryEntity.CAPACITY};
    ArmillaryMenu(int id,Inventory inv){this(id,inv,null);}
    ArmillaryMenu(int id,Inventory inv,ArmillaryEntity entity){super(Armillaries.MENU.get(),id);sphere=entity;user=inv.player;addDataSlots(data);update();}
    private void update(){
        if(sphere==null)return;data.set(0,sphere.formed?1:0);data.set(1,sphere.buffer);data.set(2,sphere.tickingArea?1:0);
        int rate=Float.floatToIntBits((float)sphere.lastRate);data.set(3,rate&65535);data.set(4,rate>>>16);
        data.set(5,sphere.canEdit(user)?1:0);data.set(6,LibraryConfig.on(LibraryConfig.ARMILLARY_LOAD)?1:0);
        data.set(7,Connections.allowed((ServerLevel)sphere.getLevel(),sphere.getBlockPos(),user,Connections.WITHDRAW)?1:0);
        data.set(8,ArmillarySite.powered((ServerLevel)sphere.getLevel(),sphere.getBlockPos())?1:0);
    }
    float rate(){return Float.intBitsToFloat((data.get(3)&65535)|((data.get(4)&65535)<<16));}
    public void broadcastChanges(){update();super.broadcastChanges();}
    public boolean stillValid(Player p){return sphere==null||!sphere.isRemoved()&&p.level()==sphere.getLevel()&&p.canInteractWithBlock(sphere.getBlockPos(),4);}
    public boolean clickMenuButton(Player p,int id){
        if(sphere==null||!stillValid(p)||p.isSpectator()||!(sphere.getLevel() instanceof ServerLevel l))return false;
        if(id>=3&&id<8)return sphere.withdraw(p,AMOUNTS[id-3])>0;
        if(!sphere.canEdit(p))return false;
        if(id==0){if(sphere.formed)sphere.disassemble(l);else sphere.form(l,p);}
        else if(id==1){sphere.preview(l);p.closeContainer();}
        else if(id==2&&sphere.formed&&LibraryConfig.on(LibraryConfig.ARMILLARY_LOAD))sphere.setLoading(l,!sphere.tickingArea);
        else return false;
        update();return true;
    }
    public ItemStack quickMoveStack(Player p,int slot){return ItemStack.EMPTY;}
}
