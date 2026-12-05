package dev.scriptorium;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.*;
import net.minecraft.core.particles.ParticleTypes;
import net.neoforged.neoforge.items.IItemHandler;

final class CourierTraining {
    private final BookWorm worm;
    final Map<ItemKey,String> rules=new LinkedHashMap<>();
    private final Map<ItemKey,Integer> reserves=new LinkedHashMap<>();
    long nextRecall;
    CourierTraining(BookWorm worm){this.worm=worm;}
    int capacity(){return 16*(1+worm.runes.rank(FamiliarRunes.Rune.BURDEN));}
    int radius(){return 2+2*worm.runes.rank(FamiliarRunes.Rune.ACQUISITION);}
    boolean matches(ItemStack sample){
        if(worm.filters.isEmpty() || worm.filters.contains(new ItemKey(sample)))return true;
        if(worm.runes.rank(FamiliarRunes.Rune.DISCERNMENT)==0)return false;
        for(var entry:rules.entrySet()){
            if(!worm.filters.contains(entry.getKey()))continue;
            if(entry.getValue().equals("item")){if(sample.is(entry.getKey().sample().getItem()))return true;}
            else {var id=ResourceLocation.tryParse(entry.getValue());if(id!=null&&sample.is(TagKey.create(Registries.ITEM,id)))return true;}
        }
        return false;
    }
    void rule(Player p,ItemStack sample){
        var key=new ItemKey(sample);
        if(!worm.filters.contains(key)){if(worm.filters.size()>=32)return;worm.filters.add(key);}
        var modes=new ArrayList<String>();modes.add("");modes.add("item");sample.getTags().map(t->t.location().toString()).sorted().forEach(modes::add);
        int next=(modes.indexOf(rules.getOrDefault(key,""))+1)%modes.size();String mode=modes.get(next);
        if(mode.isEmpty())rules.remove(key);else rules.put(key,mode);
        AtlasResearch.message(p,"Match "+sample.getHoverName().getString()+": "+(mode.isEmpty()?"exact components":mode.equals("item")?"any components of this item":"#"+mode));
    }
    void reserve(Player p,ItemStack sample){
        var key=new ItemKey(sample);int n=sample.getCount();
        if(reserves.getOrDefault(key,0)==n){reserves.remove(key);AtlasResearch.message(p,"Pickup reserve cleared.");}
        else if(reserves.containsKey(key)||reserves.size()<32){reserves.put(key,n);AtlasResearch.message(p,"Leave "+n+" "+sample.getHoverName().getString()+" at the pickup.");}
        else AtlasResearch.message(p,"All 32 pickup reserves are in use.");
    }
    int available(IItemHandler source,ItemStack sample){
        return available(source,sample,new HashMap<>(),source.getSlots());
    }
    int available(IItemHandler source,ItemStack sample,Map<ItemKey,Long> totals,int slots){
        if(reserves.isEmpty()||worm.runes.rank(FamiliarRunes.Rune.CONSERVATION)==0)return sample.getCount();
        var key=new ItemKey(sample);
        int kept=reserves.getOrDefault(key,0);
        if(kept==0)return sample.getCount();
        if(totals.isEmpty()){
            for(var reserved:reserves.keySet())totals.put(reserved,0L);
            for(int slot=0;slot<slots;slot++){
                var stack=source.getStackInSlot(slot);
                if(!stack.isEmpty())totals.computeIfPresent(new ItemKey(stack),(k,count)->count+stack.getCount());
            }
        }
        return (int)Math.clamp(totals.getOrDefault(key,0L)-kept,0,sample.getCount());
    }
    boolean recall(ServerLevel level,BlockPos target){
        if(worm.runes.rank(FamiliarRunes.Rune.RECALL)==0||worm.source==null||worm.dest==null||nextRecall>level.getGameTime()||
                target.distToCenterSqr(worm.position())<64||!worm.hasDeliveryWork(level))return false;
        for(int dy:new int[]{0,1,-1})for(var side:Direction.Plane.HORIZONTAL){
            var pos=target.relative(side).above(dy);
            if(!level.hasChunkAt(pos)||!level.getWorldBorder().isWithinBounds(pos)||!level.isInWorldBounds(pos)||
                !level.getBlockState(pos.below()).isFaceSturdy(level,pos.below(),Direction.UP)||!level.getFluidState(pos).isEmpty())continue;
            var landing=Vec3.atBottomCenterOf(pos);var box=worm.getBoundingBox().move(landing.subtract(worm.position()));
            if(!level.noCollision(worm,box))continue;
            level.sendParticles(ParticleTypes.PORTAL,worm.getX(),worm.getY()+.25,worm.getZ(),8,.2,.2,.2,.04);
            worm.getNavigation().stop();worm.teleportTo(landing.x,landing.y,landing.z);worm.setDeltaMovement(Vec3.ZERO);worm.fallDistance=0;nextRecall=level.getGameTime()+600;
            level.sendParticles(ParticleTypes.PORTAL,landing.x,landing.y+.25,landing.z,8,.2,.2,.2,.04);return true;
        }
        return false;
    }
    void save(CompoundTag t){
        t.putLong("RecallAfter",nextRecall);var list=new ListTag();
        for(var kv:rules.entrySet()){var e=new CompoundTag();e.put("Item",kv.getKey().sample().save(worm.registryAccess()));e.putString("Match",kv.getValue());list.add(e);}t.put("FilterModes",list);
        list=new ListTag();for(var kv:reserves.entrySet()){var e=new CompoundTag();e.put("Item",kv.getKey().sample().save(worm.registryAccess()));e.putInt("Keep",kv.getValue());list.add(e);}t.put("KeepAtSource",list);
    }
    void load(CompoundTag t){
        nextRecall=t.getLong("RecallAfter");rules.clear();reserves.clear();
        for(var raw:t.getList("FilterModes",10)){var e=(CompoundTag)raw;var stack=ItemStack.parseOptional(worm.registryAccess(),e.getCompound("Item"));if(!stack.isEmpty()&&rules.size()<32)rules.put(new ItemKey(stack),e.getString("Match"));}
        for(var raw:t.getList("KeepAtSource",10)){var e=(CompoundTag)raw;var stack=ItemStack.parseOptional(worm.registryAccess(),e.getCompound("Item"));if(!stack.isEmpty()&&reserves.size()<32)reserves.put(new ItemKey(stack),Math.clamp(e.getInt("Keep"),1,99));}
    }
}
