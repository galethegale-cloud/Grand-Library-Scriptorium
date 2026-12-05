package dev.scriptorium;

import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.Level;

final class RecoveryVolume extends Volume {
    RecoveryVolume(){super(new Item.Properties().stacksTo(1),"recovery",0);}
    static int accept(ItemStack book,ItemStack item,int count){
        if(item.isEmpty()||!item.getItem().canFitInsideContainerItems())return 0;
        var slots=NonNullList.withSize(9,ItemStack.EMPTY);
        book.getOrDefault(DataComponents.CONTAINER,ItemContainerContents.EMPTY).copyInto(slots);
        int left=count;
        for(int i=0;i<slots.size()&&left>0;i++){
            var old=slots.get(i);if(!old.isEmpty()&&!ItemStack.isSameItemSameComponents(old,item))continue;
            int n=Math.min(left,item.getMaxStackSize()-old.getCount());if(n<=0)continue;
            slots.set(i,item.copyWithCount(old.getCount()+n));left-=n;
        }
        if(left<count)book.set(DataComponents.CONTAINER,ItemContainerContents.fromItems(slots));return count-left;
    }
    public InteractionResultHolder<ItemStack> use(Level level,Player p,InteractionHand hand){
        var book=p.getItemInHand(hand);if(!level.isClientSide()){
            var slots=NonNullList.withSize(9,ItemStack.EMPTY);book.getOrDefault(DataComponents.CONTAINER,ItemContainerContents.EMPTY).copyInto(slots);
            int i=0;while(i<slots.size()&&slots.get(i).isEmpty())i++;
            if(i<slots.size()){var recovered=slots.set(i,ItemStack.EMPTY);book.set(DataComponents.CONTAINER,ItemContainerContents.fromItems(slots));p.getInventory().placeItemBackInInventory(recovered);}
            else ScholarComfort.say(p,"The Recovery Volume is empty.");
        }return InteractionResultHolder.sidedSuccess(book,level.isClientSide());
    }
}
