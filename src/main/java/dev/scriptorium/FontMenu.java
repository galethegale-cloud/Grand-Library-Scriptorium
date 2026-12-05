package dev.scriptorium;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.*;

final class FontMenu extends AbstractContainerMenu {
    final FontEntity font;
    final ContainerData data=new SimpleContainerData(4);
    private long scanned=Long.MIN_VALUE;
    FontMenu(int id,Inventory inv){this(id,inv,null);}
    FontMenu(int id,Inventory inv,FontEntity font){
        super(FamiliarChapter.MENU.get(),id);this.font=font;
        var food=font==null?new ItemStackHandler(1):font.food;
        addSlot(new SlotItemHandler(food,0,18,37){
            public boolean mayPlace(ItemStack stack){return stack.is(NewContent.GNOSIS.get())&&allowed(inv.player,Connections.DEPOSIT);}
            public boolean mayPickup(Player player){return allowed(player,Connections.WITHDRAW);}
        });
        for(int row=0;row<3;row++)for(int col=0;col<9;col++)addSlot(new Slot(inv,9+9*row+col,8+18*col,86+18*row));
        for(int i=0;i<9;i++)addSlot(new Slot(inv,i,8+18*i,144));
        addDataSlots(data);
    }
    private boolean allowed(Player p,int bit){return font==null||Connections.allowed((ServerLevel)font.getLevel(),font.getBlockPos(),p,bit);}
    public boolean stillValid(Player p){return font==null || !font.isRemoved() && p.level()==font.getLevel() && p.distanceToSqr(font.getBlockPos().getCenter())<=64;}
    public boolean clickMenuButton(Player p,int id){
        if(id!=0||font==null||!stillValid(p)||!p.mayBuild()||(!p.level().mayInteract(p,font.getBlockPos())||!Connections.allowed((ServerLevel)font.getLevel(),font.getBlockPos(),p,Connections.EDIT)))return false;
        font.useLibrary=!font.useLibrary;font.setChanged();broadcastChanges();return true;
    }
    public void broadcastChanges(){
        if(font!=null&&font.getLevel() instanceof ServerLevel level){
            data.set(0,font.tank.getFluidAmount());data.set(1,font.useLibrary?1:0);
            if(scanned==Long.MIN_VALUE||level.getGameTime()-scanned>=10){
                var workers=font.nearby(level);data.set(2,workers.size());data.set(3,(int)workers.stream().filter(f->!f.care().hungry(level)).count());scanned=level.getGameTime();
            }
        }
        super.broadcastChanges();
    }
    public ItemStack quickMoveStack(Player p,int slot){
        if(slot<0||slot>=slots.size()||!stillValid(p)||!allowed(p,slot==0?Connections.WITHDRAW:Connections.DEPOSIT))return ItemStack.EMPTY;
        var s=slots.get(slot);var stack=s.getItem();if(stack.isEmpty())return ItemStack.EMPTY;
        var copy=stack.copy();if(!(slot==0?moveItemStackTo(stack,1,37,true):moveItemStackTo(stack,0,1,false)))return ItemStack.EMPTY;
        if(stack.isEmpty())s.setByPlayer(ItemStack.EMPTY);else s.setChanged();s.onTake(p,stack);return copy;
    }
}