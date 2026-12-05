package dev.scriptorium;

import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

final class GrandRack extends BlockEntity {
    final NonNullList<ItemStack> books;
    GrandRack(BlockPos pos,BlockState state){
        super(GrandScriptorium.RACK.get(),pos,state);
        books=NonNullList.withSize(((GrandPart)state.getBlock()).kind==GrandScriptorium.Part.ARCHIVE?18:9,ItemStack.EMPTY);
    }
    static boolean accepts(ItemStack s){return s.is(Bindery.LEAF.get())&&(ProcessPattern.fits(s,false)||ProcessPattern.fits(s,true));}
    boolean insert(ItemStack hand){
        if(!accepts(hand))return false;
        for(int i=0;i<books.size();i++)if(books.get(i).isEmpty()){
            books.set(i,hand.split(1));setChanged();return true;
        }
        return false;
    }
    protected void saveAdditional(CompoundTag tag,HolderLookup.Provider r){super.saveAdditional(tag,r);ContainerHelper.saveAllItems(tag,books,r);}
    protected void loadAdditional(CompoundTag tag,HolderLookup.Provider r){super.loadAdditional(tag,r);books.clear();ContainerHelper.loadAllItems(tag,books,r);}
}
