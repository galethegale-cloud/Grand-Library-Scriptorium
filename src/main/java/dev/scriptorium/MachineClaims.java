package dev.scriptorium;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/** A loaded or sleeping catalogue owns its machine endpoints until its physical batch finishes. */
final class MachineClaims extends SavedData {
    private final Map<BlockPos,BlockPos> owners = new HashMap<>();
    private static final Factory<MachineClaims> FACTORY = new Factory<>(MachineClaims::new,MachineClaims::load);
    static MachineClaims get(ServerLevel level) { return level.getDataStorage().computeIfAbsent(FACTORY,"scriptorium_machine_claims"); }
    boolean claimed(BlockPos pos) {return owners.containsKey(pos);}
    boolean available(BlockPos owner, List<BlockPos> endpoints) {
        return endpoints.stream().allMatch(p -> !owners.containsKey(p) || owner.equals(owners.get(p)));
    }
    void claim(BlockPos owner,List<BlockPos> endpoints) {
        for(var pos:endpoints) owners.put(pos,owner);
        setDirty();
    }
    void release(BlockPos owner) {
        if(owners.values().removeIf(owner::equals)) setDirty();
    }
    public CompoundTag save(CompoundTag tag,HolderLookup.Provider regs) {
        var entries=new ListTag();
        owners.forEach((point,owner)->entries.add(new LongArrayTag(new long[]{point.asLong(),owner.asLong()})));
        tag.put("Machines",entries);
        return tag;
    }
    private static MachineClaims load(CompoundTag tag,HolderLookup.Provider regs) {
        var data=new MachineClaims();
        for(var e:tag.getList("Machines",Tag.TAG_LONG_ARRAY)) {
            var pair=((LongArrayTag)e).getAsLongArray();
            if(pair.length==2) data.owners.put(BlockPos.of(pair[0]),BlockPos.of(pair[1]));
        }
        return data;
    }
}
