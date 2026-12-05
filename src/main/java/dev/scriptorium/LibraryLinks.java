package dev.scriptorium;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

final class LibraryLinks extends SavedData {
    private final Map<BlockPos,Set<BlockPos>> adjacent=new HashMap<>();
    private final Map<Long,Set<BlockPos>> anchors=new HashMap<>();
    private static final Factory<LibraryLinks> FACTORY=new Factory<>(LibraryLinks::new,LibraryLinks::load);
    static LibraryLinks get(ServerLevel level){return level.getDataStorage().computeIfAbsent(FACTORY,"scriptorium_links");}
    Set<BlockPos> neighbors(BlockPos p){return adjacent.getOrDefault(p,Set.of());}
    private void put(BlockPos desk,BlockPos shelf){
        adjacent.computeIfAbsent(desk,k->new LinkedHashSet<>()).add(shelf);
        adjacent.computeIfAbsent(shelf,k->new LinkedHashSet<>()).add(desk);
        anchors.computeIfAbsent(net.minecraft.world.level.ChunkPos.asLong(desk),k->new HashSet<>()).add(desk);
    }
    private void detach(BlockPos a,BlockPos b){
        var links=adjacent.get(a);
        if(links!=null && links.remove(b) && links.isEmpty()){
            adjacent.remove(a);long k=net.minecraft.world.level.ChunkPos.asLong(a);
            var group=anchors.get(k);if(group!=null){group.remove(a);if(group.isEmpty())anchors.remove(k);}
        }
    }
    boolean toggle(ServerLevel level,BlockPos desk,BlockPos shelf){
        boolean add=!neighbors(desk).contains(shelf);
        if(add)put(desk.immutable(),shelf.immutable());
        else {detach(desk,shelf);detach(shelf,desk);}
        setDirty();LibraryIndex.nodeChanged(level,desk);LibraryIndex.nodeChanged(level,shelf);
        return add;
    }
    void remove(ServerLevel level,BlockPos pos){
        for(BlockPos target:List.copyOf(neighbors(pos))){detach(target,pos);detach(pos,target);LibraryIndex.nodeChanged(level,target);setDirty();}
    }
    @Override public CompoundTag save(CompoundTag tag,HolderLookup.Provider regs){
        ListTag list=new ListTag();
        for(var anchorsInChunk:anchors.values())for(BlockPos a:anchorsInChunk)
            for(BlockPos b:neighbors(a))list.add(new LongArrayTag(new long[]{a.asLong(),b.asLong()}));
        tag.put("Threads",list);return tag;
    }
    private static LibraryLinks load(CompoundTag tag,HolderLookup.Provider regs){
        LibraryLinks data=new LibraryLinks();for(Tag entry:tag.getList("Threads",Tag.TAG_LONG_ARRAY)){
            long[] pair=((LongArrayTag)entry).getAsLongArray();if(pair.length==2)data.put(BlockPos.of(pair[0]),BlockPos.of(pair[1]));
        }return data;
    }
    static void shimmer(ServerLevel level){
        if(level.getGameTime()%12!=0 || level.players().isEmpty())return;
        LibraryLinks links=get(level);if(links.anchors.isEmpty())return;
        for(var player:level.players()){
            var chunk=player.chunkPosition();int emitted=0;
            for(int x=chunk.x-3;x<=chunk.x+3 && emitted<6;x++) for(int z=chunk.z-3;z<=chunk.z+3 && emitted<6;z++)
                for(BlockPos a:links.anchors.getOrDefault(net.minecraft.world.level.ChunkPos.asLong(x,z),Set.of())){
                    if(!level.hasChunkAt(a) || a.distToCenterSqr(player.position())>48*48)continue;
                    var targets=links.neighbors(a);if(targets.isEmpty())continue;
                    int choice=level.random.nextInt(targets.size());BlockPos b=targets.stream().skip(choice).findFirst().orElseThrow();
                    if(level.hasChunkAt(b) && level.random.nextBoolean()){
                        PacketDistributor.sendToPlayer(player,new NewPackets.ThreadPulse(a,b));if(++emitted>=6)break;
                    }
                }
        }
    }
    static void draw(net.minecraft.world.level.Level level,BlockPos a,BlockPos b){
        Vec3 start=Vec3.atCenterOf(a).add(0,.48,0),end=Vec3.atCenterOf(b);
        int pieces=Math.clamp((int)(start.distanceTo(end)*2),5,46);
        double phase=level.random.nextDouble();
        for(int i=0;i<pieces;i++){
            double t=(i+phase)/pieces;
            Vec3 v=start.lerp(end,t).add(0,.38*Math.sin(Math.PI*t),0);
            level.addParticle(net.minecraft.core.particles.ParticleTypes.ENCHANT,v.x,v.y,v.z,0,.12,0);
        }
    }
}
