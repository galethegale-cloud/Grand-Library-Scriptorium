package dev.scriptorium;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

/** Cache only coordinates of physically connected furniture. Contents and workers always stay live. */
final class GrandLayout {
    private static final class Cache {
        long revision=Long.MIN_VALUE;
        final Map<BlockPos,GrandLayout> byPart=new HashMap<>();
    }
    private static final Map<ServerLevel,Cache> worlds=new WeakHashMap<>();
    final Set<BlockPos> seats=new LinkedHashSet<>();
    final List<BlockPos> desks=new ArrayList<>(),racks=new ArrayList<>();
    int controllers,shelves,archives,conduits,capacity;
    boolean assembled(){return controllers==1&&shelves>0&&archives>0&&conduits>0&&!seats.isEmpty();}
    boolean seats(BlockPos desk){return assembled()&&seats.contains(desk);}
    static GrandLayout at(ServerLevel world,BlockPos pos){
        var cache=worlds.computeIfAbsent(world,k->new Cache());long revision=LibraryIndex.permissionRevisions.getOrDefault(world,0L);
        if(cache.revision!=revision){cache.byPart.clear();cache.revision=revision;}
        var known=cache.byPart.get(pos);if(known!=null)return known;
        var hall=new GrandLayout();var seen=new HashSet<BlockPos>();var todo=new ArrayDeque<BlockPos>();todo.add(pos);
        while(!todo.isEmpty()){
            var p=todo.removeFirst();if(!seen.add(p)||world.isOutsideBuildHeight(p))continue;
            var chunk=world.getChunkSource().getChunkNow(p.getX()>>4,p.getZ()>>4);if(chunk==null)continue;
            Block block=chunk.getBlockState(p).getBlock();
            if(block instanceof GrandDeskBlock){
                hall.desks.add(p);if(chunk.getBlockState(p.below()).is(GrandScriptorium.NEST.get()))hall.seats.add(p);
            }else if(block instanceof GrandPart part){
                switch(part.kind){
                    case LECTERN->hall.controllers++;
                    case SHELF->{hall.shelves++;hall.capacity+=9;hall.racks.add(p);}
                    case ARCHIVE->{hall.archives++;hall.capacity+=18;hall.racks.add(p);}
                    case CONDUIT->hall.conduits++;
                    default->{}
                }
            }else continue;
            cache.byPart.put(p,hall);for(var direction:Direction.values())todo.add(p.relative(direction));
        }
        return hall;
    }
    List<ItemStack> leaves(ServerLevel world){
        var list=new ArrayList<ItemStack>();
        for(var pos:racks)if(world.getBlockEntity(pos) instanceof GrandRack rack)
            for(var leaf:rack.books)if(!leaf.isEmpty())list.add(leaf);
        return list;
    }
}
