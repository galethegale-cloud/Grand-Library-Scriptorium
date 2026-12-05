package dev.scriptorium;

import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.*;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/** A ledger entry remembers a tank face and fluid identity, never a stored fluid balance. */
record AppendixTank(ExternalStorage.Face face,int slot,FluidStack displayed,int capacity) {
    ItemStack icon() {
        var book=new ItemStack(Archivist.APPENDIX.get());
        book.set(DataComponents.LORE,new net.minecraft.world.item.component.ItemLore(java.util.List.of(Component.literal(displayed.getAmount()+" / "+capacity+" mB"))));
        book.set(DataComponents.CUSTOM_NAME,Component.translatable(displayed.isEmpty()?"appendix.scriptorium.empty":"appendix.scriptorium.fluid",displayed.getHoverName()));
        if(!displayed.isEmpty()) {
            book.set(Volumes.FLUID_KEY.get(),SimpleFluidContent.copyOf(displayed.copyWithAmount(1)));
            book.set(Volumes.AMOUNT.get(),displayed.getAmount());
        }
        return book;
    }
    boolean transfer(IFluidHandler handler,Player player,boolean draw) {
        if(handler==null || slot>=handler.getTanks()) return false;
        var now=handler.getFluidInTank(slot);
        if(displayed.isEmpty()?!now.isEmpty():!FluidStack.isSameFluidSameComponents(displayed,now)) return false;
        var hand=player.getMainHandItem(); if(hand.isEmpty() || draw && now.isEmpty()) return false;
        // IFluidHandler transfers by fluid identity. Pin both fill and drain to the selected row.
        var view=new IFluidHandler() {
            public int getTanks(){return 1;}
            public FluidStack getFluidInTank(int i){return i==0?handler.getFluidInTank(slot):FluidStack.EMPTY;}
            public int getTankCapacity(int i){return i==0?handler.getTankCapacity(slot):0;}
            public boolean isFluidValid(int i,FluidStack f){return i==0 && handler.isFluidValid(slot,f) && (now.isEmpty()||FluidStack.isSameFluidSameComponents(now,f));}
            public int fill(FluidStack f,FluidAction a){return isFluidValid(0,f)?handler.fill(f,a):0;}
            public FluidStack drain(FluidStack f,FluidAction a){return !now.isEmpty() && FluidStack.isSameFluidSameComponents(now,f)?handler.drain(f,a):FluidStack.EMPTY;}
            public FluidStack drain(int max,FluidAction a){return now.isEmpty()?FluidStack.EMPTY:handler.drain(now.copyWithAmount(max),a);}
        };
        var result=draw?FluidUtil.tryFillContainer(hand,view,Integer.MAX_VALUE,player,true):FluidUtil.tryEmptyContainer(hand,view,Integer.MAX_VALUE,player,true);
        if(!result.isSuccess()) return false;
        hand.shrink(1);
        if(hand.isEmpty()) player.setItemInHand(InteractionHand.MAIN_HAND,result.getResult());
        else player.getInventory().placeItemBackInInventory(result.getResult());
        return true;
    }
}
