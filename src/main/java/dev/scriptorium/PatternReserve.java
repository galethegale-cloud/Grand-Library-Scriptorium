package dev.scriptorium;

import java.util.*;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;

/** Physical ingredients held for a single ordered batch, exclusively at its root catalogue. */
final class PatternReserve {
    ItemStack leaf=ItemStack.EMPTY;
    final Map<ItemKey,Integer> stock=new LinkedHashMap<>();
    boolean matches(ItemStack pattern){return !leaf.isEmpty() && ItemStack.isSameItemSameComponents(leaf,pattern);}
    static int debit(Map<ItemKey,Integer> available,ItemKey key,int amount){
        int have=available.getOrDefault(key,0),take=Math.min(have,amount);
        if(take>0){if(take==have)available.remove(key);else available.put(key,have-take);}
        return take;
    }
    void refund(BinderyEntity desk,boolean broken,NetworkRoute route){
        if(stock.isEmpty())return;
        try(var origin=broken||route==null?null:route.open(desk.world(),desk)){
        var pos=desk.getBlockPos();var level=(ServerLevel)desk.getLevel();
        for(var e:stock.entrySet()){
            int remaining=e.getValue();
            while(remaining>0){
                var stack=e.getKey().sample().copyWithCount(Math.min(remaining,e.getKey().sample().getMaxStackSize()));
                remaining-=stack.getCount();if(!broken&&(route==null||origin!=null))stack.shrink((origin==null?desk.craftIndex():origin).fileRetained(stack));
                if(!stack.isEmpty())ScholarComfort.salvage(desk,stack);
            }
        }
        stock.clear();leaf=ItemStack.EMPTY;desk.setChanged();
        }
    }
    void stage(LibraryCrafting lib,BinderyEntity desk,ItemKey key,boolean oldest){
        var options=lib.patterns.getOrDefault(key,List.of());
        var source=options.stream().filter(s->s.desk()==desk&&(leaf.isEmpty()||matches(s.leaf()))).findFirst().orElse(null);
        var keeper=desk.assignedKeeper();
        if(!leaf.isEmpty()&&(source==null||keeper!=null&&keeper.runes.rank(FamiliarRunes.Rune.FORESIGHT)==0)){
            refund(desk,false,lib.order==null?null:lib.order.route);return;
        }
        if(!oldest||desk.machine.active()||source==null||keeper==null||desk.workingKeeper()!=keeper||keeper.runes.rank(FamiliarRunes.Rune.FORESIGHT)==0)return;
        var recipe=ManuscriptPlan.recipe(lib,source);if(recipe==null)return;
        var needed=new LinkedHashMap<ItemKey,Integer>();
        for(var item:recipe.inputs())needed.merge(new ItemKey(item),item.getCount(),Integer::sum);
        for(var e:needed.entrySet()){
            int missing=e.getValue()-stock.getOrDefault(e.getKey(),0);
            if(missing<=0)continue;
            var taken=lib.index.withdraw(e.getKey(),missing);
            if(!taken.isEmpty()){
                leaf=source.leaf().copyWithCount(1);
                stock.merge(e.getKey(),taken.getCount(),Integer::sum);desk.setChanged();
            }
        }
    }
    void write(CompoundTag t,HolderLookup.Provider r){
        if(stock.isEmpty())return;
        t.put("ReservedPattern",leaf.save(r));var list=new ListTag();
        for(var e:stock.entrySet()){
            var row=new CompoundTag();row.put("Item",e.getKey().sample().save(r));row.putInt("Amount",e.getValue());list.add(row);
        }
        t.put("Reserved",list);
    }
    void read(CompoundTag t,HolderLookup.Provider r){
        leaf=ItemStack.parseOptional(r,t.getCompound("ReservedPattern"));
        for(var raw:t.getList("Reserved",Tag.TAG_COMPOUND)){
            var row=(CompoundTag)raw;int n=row.getInt("Amount");
            if(n>0)ItemStack.parse(r,row.getCompound("Item")).ifPresent(s->stock.put(new ItemKey(s),n));
        }
    }
}