package dev.scriptorium;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.neoforged.neoforge.fluids.*;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;

final class IndexReading {
    static String format(long n){return n==Long.MAX_VALUE?"∞":String.format(java.util.Locale.ROOT,"%,d",n);}
    static FluidStack fluid(ItemStack s){
        if(s.getItem() instanceof ResourceVolume v&&v.kind.equals("fluid"))return v.fluid(s);
        return s.getItem() instanceof BucketItem?FluidUtil.getFluidContained(s).orElse(FluidStack.EMPTY):FluidStack.EMPTY;
    }
    static boolean resource(ItemStack s){return s.getItem() instanceof ResourceVolume||!fluid(s).isEmpty();}
    static boolean sameVolume(ItemStack sample,ItemStack book){
        if(!(sample.getItem() instanceof ResourceVolume a)||!(book.getItem() instanceof ResourceVolume b)||!a.kind.equals(b.kind))return false;
        return !a.kind.equals("chemical")||Atlases.tag(sample).getString("Chemical").equals(Atlases.tag(book).getString("Chemical"));
    }
    static long count(LibraryIndex index,ItemStack sample){
        if(sample.isEmpty())return 0;
        var liquid=fluid(sample);
        if(!liquid.isEmpty())return NetworkFluids.quantity(index,liquid);
        if(sample.getItem() instanceof ResourceVolume){
            long total=0;
            for(var shelf:index.connectedShelves())for(int i=0;i<6;i++){var b=shelf.book(i);if(sameVolume(sample,b)){var v=(ResourceVolume)b.getItem();if(v.infinite())return Long.MAX_VALUE;total+=v.amount(b);}}
            return total;
        }
        return index.count(new ItemKey(sample));
    }
    static String unit(ItemStack s){return !fluid(s).isEmpty()?"mB":s.getItem() instanceof ResourceVolume v?v.unit:"";}
    static boolean withdraw(LibraryIndex index,ItemStack sample,Player p,int n){
        var liquid=fluid(sample);
        if(!liquid.isEmpty()){
            var hand=p.getMainHandItem();var network=new NetworkFluids(()->index);
            var only=new net.neoforged.neoforge.fluids.capability.templates.FluidTank(Integer.MAX_VALUE){
                public FluidStack drain(int max,FluidAction a){return network.drain(liquid.copyWithAmount(max),a);}
                public FluidStack drain(FluidStack f,FluidAction a){return FluidStack.isSameFluidSameComponents(f,liquid)?network.drain(f,a):FluidStack.EMPTY;}
            };
            var filled=FluidUtil.tryFillContainer(hand.copyWithCount(1),only,Integer.MAX_VALUE,p,true);if(!filled.isSuccess())return false;
            hand.shrink(1);if(hand.isEmpty())p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,filled.getResult());else p.getInventory().placeItemBackInInventory(filled.getResult());return true;
        }
        if(sample.getItem() instanceof ResourceVolume){
            for(var shelf:index.shelvesFor(Connections.WITHDRAW))for(int i=0;i<6;i++){var book=shelf.book(i);
                if(sameVolume(sample,book)&&((ResourceVolume)book.getItem()).transfer(book,p,true)){shelf.contentsChanged();return true;}}
            return false;
        }
        var stack=index.withdraw(new ItemKey(sample),n);if(stack.isEmpty())return false;p.getInventory().placeItemBackInInventory(stack);return true;
    }
}