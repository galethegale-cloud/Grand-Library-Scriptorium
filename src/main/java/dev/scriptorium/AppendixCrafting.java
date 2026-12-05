package dev.scriptorium;

import java.util.*;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;

/** A Keeper plans against copies and consults the same sided capability as a player deposit. */
final class AppendixCrafting {
    private record Slot(IItemHandler inventory,int index,ItemStack before) {}
    private record Parcel(Slot slot,ItemStack stack) {}
    private final List<Slot> slots=new ArrayList<>();
    private List<ItemStack> draft=new ArrayList<>();
    final List<ItemStack> refusedOutputs=new ArrayList<>();
    private final LibraryIndex index;
    AppendixCrafting(LibraryIndex index) {
        this.index=index;
        index.external.visit(Connections.CRAFT,h->{
            for(int i=0;i<h.getSlots();i++) {
                var original=h.getStackInSlot(i).copy();
                slots.add(new Slot(h,i,original));
                draft.add(original.copy());
            }
            return false;
        });
    }
    List<ItemStack> checkpoint(){return draft.stream().map(ItemStack::copy).toList();}
    void restore(List<ItemStack> saved){draft=new ArrayList<>(saved);}
    long draftCount(ItemKey key){long count=0;for(var s:draft)if(ItemStack.isSameItemSameComponents(s,key.sample()))count+=s.getCount();return count;}
    boolean take(ItemKey key) {
        for(int i=0;i<slots.size();i++) {
            var s=slots.get(i);var current=draft.get(i);
            if(!ItemStack.isSameItemSameComponents(current,key.sample())) continue;
            int fromOriginal=s.before.getCount()-current.getCount()+1;
            if(fromOriginal>0) {
                var offer=s.inventory.extractItem(s.index,fromOriginal,true);
                if(!ItemStack.isSameItemSameComponents(offer,current) || offer.getCount()<fromOriginal) continue;
            }
            current.shrink(1);
            return true;
        }
        return false;
    }
    int file(ItemStack item,int amount) {
        int left=amount;
        for(int i=0;i<slots.size() && left>0;i++) {
            var s=slots.get(i);var current=draft.get(i);
            if(!current.isEmpty() && !ItemStack.isSameItemSameComponents(current,item))continue;
            if(!s.before.isEmpty() && !ItemStack.isSameItemSameComponents(s.before,item))continue;
            int already=current.getCount()-s.before.getCount();
            int offer=Math.max(0,already+left);
            int refused=offer==0?0:s.inventory.insertItem(s.index,item.copyWithCount(offer),true).getCount();
            int accepted=Math.max(0,left-refused);
            if(accepted>0) draft.set(i,item.copyWithCount(current.getCount()+accepted));
            left-=accepted;
        }
        return amount-left;
    }
    private int delta(int i){return draft.get(i).getCount()-slots.get(i).before.getCount();}
    private void returnRemainder(ItemStack stack) {
        if(stack.isEmpty()) return;
        int stored=index.external.insert(stack,stack.getCount(),false);
        if(stored<stack.getCount())stored+=ScholarComfort.storeRecovery(index,stack.copyWithCount(stack.getCount()-stored));
        if(stored<stack.getCount()) Containers.dropItemStack(index.level,index.origin.getX()+.5,index.origin.getY()+1,index.origin.getZ()+.5,stack.copyWithCount(stack.getCount()-stored));
    }
    boolean commit() {
        // Recheck the whole batch before collecting a single ingredient.
        for(int i=0;i<slots.size();i++) {
            var s=slots.get(i);int change=delta(i);
            if(change==0)continue;
            if(!ItemStack.matches(s.before,s.inventory.getStackInSlot(s.index)))return false;
            if(change>0 && !s.inventory.insertItem(s.index,draft.get(i).copyWithCount(change),true).isEmpty())return false;
            if(change<0) {
                var offered=s.inventory.extractItem(s.index,-change,true);
                if(offered.getCount()!=-change || !ItemStack.isSameItemSameComponents(offered,s.before))return false;
            }
        }
        var collected=new ArrayList<Parcel>();
        for(int i=0;i<slots.size();i++) {
            var s=slots.get(i);int change=delta(i);
            if(change>=0)continue;
            var actual=s.inventory.extractItem(s.index,-change,false);
            if(!actual.isEmpty())collected.add(new Parcel(s,actual));
            if(actual.getCount()!=-change || !ItemStack.isSameItemSameComponents(actual,s.before)) {
                // A third-party machine may change related slots as a side effect of collection.
                for(var p:collected) returnRemainder(p.slot.inventory.insertItem(p.slot.index,p.stack,false));
                index.external.changed();return false;
            }
        }
        for(int i=0;i<slots.size();i++) {
            int change=delta(i);if(change<=0)continue;
            var s=slots.get(i);
            var rest=s.inventory.insertItem(s.index,draft.get(i).copyWithCount(change),false);
            if(!rest.isEmpty())refusedOutputs.add(rest.copy());
        }
        index.external.changed();return true;
    }
}
