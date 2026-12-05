package dev.scriptorium;

import java.util.*;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;

/** An external inventory can refuse a real insert it just accepted in simulation. */
final class PendingFiling {
    final BinderyEntity desk;
    final List<ItemStack> held=new ArrayList<>();
    ItemStack product=ItemStack.EMPTY;
    OrderNotices.Batch batch;
    NetworkRoute route;
    PendingFiling(BinderyEntity desk){this.desk=desk;}
    boolean active(){return !held.isEmpty();}
    void begin(List<ItemStack> remaining,ItemStack crafted,OrderNotices.Batch notice,NetworkRoute route){
        this.route=route;
        held.addAll(remaining);product=crafted.copy();batch=notice;desk.setChanged();
    }
    void tick(ServerLevel level){
        try(var source=route==null?null:route.open(level,desk)){
        if(route!=null&&source==null)return;var lib=source==null?desk.craftIndex():source;
        if(held.stream().noneMatch(lib::canRetain)){desk.demandThrough=Long.MIN_VALUE;return;}
        long now=level.getGameTime();desk.demand(now,batch==null?now:batch.since);
        var keeper=desk.workingKeeper();if(keeper==null||!keeper.canWrite(level,desk.getBlockPos()))return;
        boolean changed=false;
        for(var it=held.iterator();it.hasNext();){
            var item=it.next();int n=lib.fileRetained(item);
            if(n>0){item.shrink(n);changed=true;if(item.isEmpty())it.remove();}
        }
        if(!changed)return;
        keeper.writeAt(level,desk.getBlockPos());
        if(!active()){OrderNotices.get(level).finish(batch,product.getCount());batch=null;product=ItemStack.EMPTY;desk.demandThrough=Long.MIN_VALUE;}
        desk.setChanged();
        }
    }
    void breakAt(ServerLevel l){
        OrderNotices.get(l).cancel(batch);var pos=desk.getBlockPos();
        for(var s:held)ScholarComfort.salvage(desk,s);
        held.clear();batch=null;product=ItemStack.EMPTY;
    }
    void save(CompoundTag t,HolderLookup.Provider r){
        if(!active())return;var row=new CompoundTag();var items=new ListTag();for(var s:held)items.add(s.save(r));
        if(route!=null)row.put("Home",route.save());row.put("Held",items);row.put("Product",product.save(r));if(batch!=null)row.put("Batch",batch.save(r));t.put("PendingFiling",row);
    }
    void load(CompoundTag t,HolderLookup.Provider r){
        held.clear();var row=t.getCompound("PendingFiling");route=NetworkRoute.load(row.getCompound("Home"));for(var item:row.getList("Held",Tag.TAG_COMPOUND))ItemStack.parse(r,item).ifPresent(held::add);
        product=ItemStack.parseOptional(r,row.getCompound("Product"));batch=row.contains("Batch")?OrderNotices.Batch.load(row.getCompound("Batch"),r):null;
    }
}