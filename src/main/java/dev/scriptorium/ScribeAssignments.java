package dev.scriptorium;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/** Releases a dead Scribe's assignments even if its desks are in another dimension or an unloaded chunk. */
final class ScribeAssignments extends SavedData {
    private static final Factory<ScribeAssignments> FACTORY=new Factory<>(ScribeAssignments::new,ScribeAssignments::load);
    private final Map<GlobalPos,UUID> pending=new HashMap<>();

    static ScribeAssignments get(ServerLevel level){
        return level.getServer().overworld().getDataStorage().computeIfAbsent(FACTORY,"scriptorium_scribe_assignments");
    }
    void died(ServerLevel level,UUID scribe,Set<GlobalPos> desks){
        for(var pos:desks){
            var world=level.getServer().getLevel(pos.dimension());
            if(world!=null&&world.hasChunkAt(pos.pos())){
                if(world.getBlockEntity(pos.pos()) instanceof ArcaneStation station)clear(station,scribe);
            }else{
                pending.put(pos,scribe);
                setDirty();
            }
        }
    }
    void release(ArcaneStation station,ServerLevel world){
        var scribe=pending.remove(Connections.point(world,station.getBlockPos()));
        if(scribe!=null){clear(station,scribe);setDirty();}
    }
    private static void clear(ArcaneStation station,UUID scribe){
        if(scribe.equals(station.scribe)){station.scribe=null;station.setChanged();}
    }
    @Override public CompoundTag save(CompoundTag tag,HolderLookup.Provider registries){
        var list=new ListTag();
        pending.forEach((desk,id)->{var entry=BranchData.point(desk);entry.putUUID("Scribe",id);list.add(entry);});
        tag.put("Vacancies",list);return tag;
    }
    static ScribeAssignments load(CompoundTag tag,HolderLookup.Provider registries){
        var assignments=new ScribeAssignments();
        for(var raw:tag.getList("Vacancies",Tag.TAG_COMPOUND)){
            var entry=(CompoundTag)raw;var desk=BranchData.point(entry);
            if(desk!=null&&entry.hasUUID("Scribe"))assignments.pending.put(desk,entry.getUUID("Scribe"));
        }
        return assignments;
    }
}
