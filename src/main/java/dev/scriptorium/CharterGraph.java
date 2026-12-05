package dev.scriptorium;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/** Remember physical connections and Charter rules when the chunk containing a Charter sleeps. */
final class CharterGraph extends SavedData {
    private record Policy(UUID owner,int visitors,int machines,Map<UUID,Integer> players){
        int mask(UUID who){
            return Connections.VIEW|(who==null?machines:owner.equals(who)?Connections.ALL:players.getOrDefault(who,visitors));
        }
    }
    private static final Factory<CharterGraph> FACTORY=new Factory<>(CharterGraph::new,CharterGraph::load);
    private final Set<BlockPos> known=new HashSet<>();
    private final Map<BlockPos,Policy> rules=new HashMap<>();
    private final Map<BlockPos,List<Policy>> components=new HashMap<>();
    private long revision=Long.MIN_VALUE;
    static CharterGraph get(ServerLevel l){return l.getDataStorage().computeIfAbsent(FACTORY,"scriptorium_charters");}
    boolean hasRules(){return !rules.isEmpty();}
    void observe(BlockPos pos){if(known.add(pos.immutable()))setDirty();}
    void forget(BlockPos pos){
        boolean removed=known.remove(pos);var prior=rules.remove(pos);
        if(removed||prior!=null){setDirty();components.clear();}
    }
    void policy(ConnectionNode c){
        if(c.owner==null)return;
        var pos=c.getBlockPos();observe(pos);
        var current=new Policy(c.owner,c.visitorRights&31,c.automationRights&31,Map.copyOf(c.grants));
        if(!current.equals(rules.put(pos,current))){setDirty();components.clear();}
    }
    int rights(ServerLevel l,BlockPos origin,UUID actor){
        if(rules.isEmpty())return Connections.ALL;
        long v=LibraryIndex.permissionRevisions.getOrDefault(l,0L);
        if(v!=revision){components.clear();revision=v;}
        var active=components.get(origin);
        if(active==null){
            var next=new ArrayDeque<BlockPos>();var visited=new HashSet<BlockPos>();var members=new ArrayList<BlockPos>();
            var policies=new ArrayList<Policy>();next.add(origin);
            while(!next.isEmpty()){
                var pos=next.removeFirst();if(!visited.add(pos)||l.isOutsideBuildHeight(pos))continue;
                var chunk=l.getChunkSource().getChunkNow(pos.getX()>>4,pos.getZ()>>4);
                if(chunk!=null){
                    if(!(chunk.getBlockState(pos).getBlock() instanceof LibraryBlock)){forget(pos);continue;}
                    observe(pos);
                    if(chunk.getBlockEntity(pos) instanceof ConnectionNode c&&c.kind()==Connections.Kind.CHARTER)policy(c);
                }else if(!known.contains(pos))continue;
                members.add(pos);var rule=rules.get(pos);if(rule!=null)policies.add(rule);
                for(var dir:Direction.values())next.add(pos.relative(dir));next.addAll(LibraryLinks.get(l).neighbors(pos));
            }
            active=List.copyOf(policies);for(var pos:members)components.put(pos,active);
        }
        int mask=Connections.ALL;for(var p:active)mask&=p.mask(actor);return mask;
    }
    public CompoundTag save(CompoundTag t,HolderLookup.Provider provider){
        t.putLongArray("Members",known.stream().mapToLong(BlockPos::asLong).toArray());var list=new ListTag();
        rules.forEach((pos,r)->{
            var c=new CompoundTag();c.putLong("At",pos.asLong());c.putUUID("Owner",r.owner());c.putInt("Visitors",r.visitors());c.putInt("Machines",r.machines());
            var grants=new ListTag();r.players().forEach((who,mask)->{var row=new CompoundTag();row.putUUID("Who",who);row.putInt("Mask",mask);grants.add(row);});
            c.put("Grants",grants);list.add(c);
        });t.put("Rules",list);return t;
    }
    static CharterGraph load(CompoundTag t,HolderLookup.Provider provider){
        var graph=new CharterGraph();for(long pos:t.getLongArray("Members"))graph.known.add(BlockPos.of(pos));
        for(var raw:t.getList("Rules",Tag.TAG_COMPOUND)){var c=(CompoundTag)raw;if(!c.hasUUID("Owner"))continue;
            var grants=new HashMap<UUID,Integer>();for(var line:c.getList("Grants",Tag.TAG_COMPOUND)){var row=(CompoundTag)line;if(row.hasUUID("Who"))grants.put(row.getUUID("Who"),row.getInt("Mask")&31);}
            var pos=BlockPos.of(c.getLong("At"));graph.known.add(pos);graph.rules.put(pos,new Policy(c.getUUID("Owner"),c.getInt("Visitors")&31,c.getInt("Machines")&31,Map.copyOf(grants)));
        }return graph;
    }
}
