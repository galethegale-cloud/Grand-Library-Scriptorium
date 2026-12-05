package dev.scriptorium;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BlockEntity;

/** First discover ordinary physical libraries. Then propagate each export and its permissions independently. */
final class BranchTopology {
    static final class Room{
        final ServerLevel level;
        final BlockPos origin;
        final List<ComfortRegister> registers=new ArrayList<>();
        final List<ArcaneStation> magical=new ArrayList<>();
        final List<ShelfEntity> shelves=new ArrayList<>();
        final List<BinderyEntity> desks=new ArrayList<>();
        final List<AppendixEntity> appendices=new ArrayList<>();
        final List<ConnectionNode> branches=new ArrayList<>();
        BlockPos crafting,archive;
        boolean maps;
        int storage,patterns;
        Room(ServerLevel l,BlockPos start){level=l;origin=start;}
        int rights(UUID actor,boolean away){
            int rights=CharterGraph.get(level).rights(level,origin,actor);
            return away&&(rights&Connections.REMOTE)==0?0:rights;
        }
    }
    private record Path(Room room,int storage,int patterns){}
    private static final Direction[] SIDES=Direction.values();
    private final LibraryIndex index;
    private final Map<GlobalPos,Room> members=new HashMap<>();
    private final Set<Room> rooms=new LinkedHashSet<>();
    BranchTopology(LibraryIndex index){this.index=index;}
    private Room survey(ServerLevel l,BlockPos origin){
        var known=members.get(Connections.point(l,origin));if(known!=null)return known;
        var room=new Room(l,origin);var links=LibraryLinks.get(l);var todo=new ArrayDeque<BlockPos>();var seen=new HashSet<BlockPos>();todo.add(origin);
        while(!todo.isEmpty()){
            var pos=todo.removeFirst();if(!seen.add(pos)||l.isOutsideBuildHeight(pos))continue;
            index.watch(l,pos);
            var chunk=l.getChunkSource().getChunkNow(pos.getX()>>4,pos.getZ()>>4);if(chunk==null)continue;
            var state=chunk.getBlockState(pos);if(!(state.getBlock() instanceof LibraryBlock))continue;
            members.put(Connections.point(l,pos),room);
            // Older saves contain these blocks without block-entity records. Materialize them
            // the first time a loaded library is indexed, even before a player visits the desk.
            boolean legacyStation = state.getBlock() instanceof ArchiveTable || state.getBlock() instanceof GnosisPress;
            var creation = legacyStation ? net.minecraft.world.level.chunk.LevelChunk.EntityCreationType.IMMEDIATE
                : net.minecraft.world.level.chunk.LevelChunk.EntityCreationType.CHECK;
            BlockEntity be=chunk.getBlockEntity(pos,creation);
            if(be instanceof ComfortRegister register)room.registers.add(register);
            if(be instanceof ArcaneStation s)room.magical.add(s);
            else if(be instanceof ShelfEntity s)room.shelves.add(s);
            else if(be instanceof BinderyEntity d)room.desks.add(d);
            else if(be instanceof AppendixEntity a){room.appendices.add(a);index.watch(l,a.target().pos());}
            else if(be instanceof ConnectionNode c){
                if(c.kind()==Connections.Kind.CHARTER)CharterGraph.get(l).policy(c);
                if(c.kind()==Connections.Kind.BRANCH)room.branches.add(c);
            }
            if(state.getBlock() instanceof CartographicDesk)room.maps=true;
            if(state.getBlock() instanceof ArchiveTable && room.archive==null)room.archive=pos;
            if(state.getBlock() instanceof CatalogueLectern && state.getValue(CatalogueLectern.WORKBENCH)&&room.crafting==null)room.crafting=pos;
            for(var d:SIDES)todo.add(pos.relative(d));todo.addAll(links.neighbors(pos));
        }
        rooms.add(room);return room;
    }
    void build(){
        var root=survey(index.level,index.origin);
        index.localRights=root.rights(index.actor,index.remoteAccess);
        if(index.localRights==0)return;
        index.localStations(root);members.forEach((k,v)->{if(v==root)index.localNodes.add(k);});
        var queue=new ArrayDeque<Path>();queue.add(new Path(root,index.localRights,index.localRights));
        while(!queue.isEmpty()){
            var path=queue.removeFirst();var room=path.room();
            int storage=path.storage()&~room.storage,patterns=path.patterns()&~room.patterns;
            if((storage|patterns)==0)continue;
            room.storage|=storage;room.patterns|=patterns;
            for(var b:room.branches){
                var peer=b.peer();if(peer==null)continue;
                var world=room.level.getServer().getLevel(peer.dimension());if(world==null)continue;
                index.watch(world,peer.pos());if(!world.hasChunkAt(peer.pos()))continue;
                if(!(world.getBlockEntity(peer.pos()) instanceof ConnectionNode other)||other.kind()!=Connections.Kind.BRANCH||!Objects.equals(other.pair,b.pair)||other.exports==0)continue;
                var next=survey(world,peer.pos());if(next==root)continue;
                int rights=next.rights(index.actor,true);
                int s=(other.exports&Connections.STOCK)!=0?storage&rights:0;
                int p=(other.exports&Connections.PATTERNS)!=0?patterns&rights:0;
                if((s|p)!=0)queue.add(new Path(next,s,p));
            }
        }
        for(var room:rooms)index.include(room,room==root);
    }
}