package dev.scriptorium;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

final class ComfortRegister extends BlockEntity {
    record Event(long tick,String action,ItemStack item,int amount,UUID actor){}
    final List<Event> recent=new ArrayList<>();
    final Map<ItemKey,Integer> floors=new LinkedHashMap<>();
    ComfortRegister(BlockPos pos,BlockState state){super(ScholarComfort.DESK.get(),pos,state);}
    void note(String action,ItemStack sample,int count,UUID actor){
        if(count<=0||sample.isEmpty())return;
        long tick=level.getGameTime();
        if(!recent.isEmpty()){
            var last=recent.getFirst();
            if(last.tick==tick&&last.action.equals(action)&&Objects.equals(last.actor,actor)&&ItemStack.isSameItemSameComponents(sample,last.item)){
                recent.set(0,new Event(tick,action,last.item,(int)Math.min(Integer.MAX_VALUE,(long)last.amount+count),actor));setChanged();return;
            }
        }
        recent.addFirst(new Event(tick,action,sample.copyWithCount(1),count,actor));
        if(recent.size()>96)recent.removeLast();setChanged();
    }
    boolean reserve(ItemStack sample,int count){
        var key=new ItemKey(sample);if(count>0&&!floors.containsKey(key)&&floors.size()>=64)return false;
        if(count==0)floors.remove(key);else floors.put(key,count);setChanged();return true;
    }
    protected void saveAdditional(CompoundTag t,HolderLookup.Provider r){
        super.saveAdditional(t,r);var history=new ListTag();for(var e:recent){
            var row=new CompoundTag();row.putLong("At",e.tick);row.putString("What",e.action);row.putInt("Count",e.amount);row.put("Item",e.item.save(r));
            if(e.actor!=null)row.putUUID("By",e.actor);history.add(row);
        }t.put("History",history);var floorsTag=new ListTag();floors.forEach((key,n)->{var row=new CompoundTag();row.put("Item",key.sample().save(r));row.putInt("Floor",n);floorsTag.add(row);});t.put("Floors",floorsTag);
    }
    protected void loadAdditional(CompoundTag t,HolderLookup.Provider r){
        super.loadAdditional(t,r);recent.clear();floors.clear();
        for(var raw:t.getList("History",Tag.TAG_COMPOUND)){var row=(CompoundTag)raw;var item=ItemStack.parseOptional(r,row.getCompound("Item"));if(!item.isEmpty()&&recent.size()<96)recent.add(new Event(row.getLong("At"),row.getString("What"),item,row.getInt("Count"),row.hasUUID("By")?row.getUUID("By"):null));}
        for(var raw:t.getList("Floors",Tag.TAG_COMPOUND)){var row=(CompoundTag)raw;var item=ItemStack.parseOptional(r,row.getCompound("Item"));if(!item.isEmpty()&&floors.size()<64)floors.put(new ItemKey(item),Math.max(0,row.getInt("Floor")));}
    }
}
