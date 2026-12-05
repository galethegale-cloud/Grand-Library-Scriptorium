package dev.scriptorium;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.*;
import net.minecraft.resources.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/** A pair names the physical end blocks. Inventories and recipes are never stored here. */
final class BranchData extends SavedData {
    record Pair(GlobalPos first,GlobalPos second){
        GlobalPos other(GlobalPos p){return first.equals(p)?second:p.equals(second)?first:null;}
    }
    final Map<UUID,Pair> pairs=new HashMap<>();
    final Map<GlobalPos,UUID> lodestones=new HashMap<>();
    private static final Factory<BranchData> FACTORY=new Factory<>(BranchData::new,BranchData::load);
    static BranchData get(ServerLevel l){return l.getServer().overworld().getDataStorage().computeIfAbsent(FACTORY,"scriptorium_connections");}
    UUID start(GlobalPos p){var id=UUID.randomUUID();pairs.put(id,new Pair(p,null));setDirty();return id;}
    boolean complete(UUID id,GlobalPos p){
        var pair=pairs.get(id);if(pair==null||pair.second()!=null||pair.first().equals(p))return false;
        pairs.put(id,new Pair(pair.first(),p));setDirty();return true;
    }
    void detach(ServerLevel l,GlobalPos here,UUID id){
        var pair=pairs.get(id);if(pair==null||!here.equals(pair.first())&&!here.equals(pair.second()))return;
        pairs.remove(id);setDirty();invalidate(l,pair.first());invalidate(l,pair.second());
    }
    static void invalidate(ServerLevel source,GlobalPos point){
        if(point!=null){var l=source.getServer().getLevel(point.dimension());if(l!=null)Connections.invalidate(l,point.pos());}
    }
    static CompoundTag point(GlobalPos p){var t=new CompoundTag();t.putString("Dimension",p.dimension().location().toString());t.putLong("Pos",p.pos().asLong());return t;}
    static GlobalPos point(CompoundTag t){
        var id=ResourceLocation.tryParse(t.getString("Dimension"));return !t.contains("Pos")||id==null?null:GlobalPos.of(ResourceKey.create(Registries.DIMENSION,id),BlockPos.of(t.getLong("Pos")));
    }
    public CompoundTag save(CompoundTag t,HolderLookup.Provider r){
        var links=new ListTag();pairs.forEach((id,p)->{var c=new CompoundTag();c.putUUID("Id",id);c.put("First",point(p.first()));if(p.second()!=null)c.put("Second",point(p.second()));links.add(c);});t.put("Pairs",links);
        var stones=new ListTag();lodestones.forEach((p,owner)->{var c=point(p);c.putUUID("Owner",owner);stones.add(c);});t.put("Lodestones",stones);return t;
    }
    static BranchData load(CompoundTag t,HolderLookup.Provider r){
        var data=new BranchData();for(var raw:t.getList("Pairs",10)){var c=(CompoundTag)raw;var a=point(c.getCompound("First"));if(a!=null&&c.hasUUID("Id"))data.pairs.put(c.getUUID("Id"),new Pair(a,point(c.getCompound("Second"))));}
        for(var raw:t.getList("Lodestones",10)){var c=(CompoundTag)raw;var p=point(c);if(p!=null&&c.hasUUID("Owner"))data.lodestones.put(p,c.getUUID("Owner"));}return data;
    }
}