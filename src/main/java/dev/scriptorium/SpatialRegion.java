package dev.scriptorium;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.*;
import net.minecraft.nbt.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.level.BlockEvent;

final class SpatialRegion{
    static final class Problem extends Exception{
        final String key,detail;
        Problem(String key){this(key,"");}
        Problem(String key,Object detail){super(key+" "+detail);this.key=key;this.detail=detail.toString();}
    }
    static final TagKey<Block> OPT_IN=TagKey.create(Registries.BLOCK,Scriptorium.id("spatial_relocatable"));
    static final TagKey<Block> FIXED=TagKey.create(Registries.BLOCK,Scriptorium.id("spatial_immovable"));
    final GlobalPos source;
    final UUID owner;
    final int width,height,depth;
    final int[] cells;
    final List<BlockState> palette=new ArrayList<>();
    final Map<Integer,CompoundTag> entities=new HashMap<>();
    final List<int[]> links=new ArrayList<>();
    int count;
    private SpatialRegion(GlobalPos source,UUID owner,int x,int y,int z)throws Problem{
        if(x<1||y<1||z<1||x>31||y>31||z>31)throw new Problem("invalid");
        this.source=source;this.owner=owner;width=x;height=y;depth=z;cells=new int[x*y*z];Arrays.fill(cells,-1);
    }
    static boolean fits(BlockPos a,BlockPos b,int n){return Math.abs((long)a.getX()-b.getX())<n&&Math.abs((long)a.getY()-b.getY())<n&&Math.abs((long)a.getZ()-b.getZ())<n;}
    private int index(BlockPos min,BlockPos p){return p.getX()-min.getX()+width*(p.getZ()-min.getZ()+depth*(p.getY()-min.getY()));}
    BlockPos pos(BlockPos min,int i){return min.offset(i%width,i/(width*depth),(i/width)%depth);}
    boolean contains(BlockPos min,BlockPos p){return p.getX()>=min.getX()&&p.getX()<min.getX()+width&&p.getY()>=min.getY()&&p.getY()<min.getY()+height&&p.getZ()>=min.getZ()&&p.getZ()<min.getZ()+depth;}
    private void bounds(ServerLevel l,BlockPos min,BlockPos station,boolean checkEntities)throws Problem{
        var max=min.offset(width-1,height-1,depth-1);
        if(l.isOutsideBuildHeight(min)||l.isOutsideBuildHeight(max)||!l.getWorldBorder().isWithinBounds(min)||!l.getWorldBorder().isWithinBounds(max))throw new Problem("border");
        if(station!=null&&contains(min,station))throw new Problem("self");
        for(int x=min.getX()>>4;x<=max.getX()>>4;x++)for(int z=min.getZ()>>4;z<=max.getZ()>>4;z++)
            if(!l.hasChunk(x,z))throw new Problem("unloaded");
        if(checkEntities&&!l.getEntities((net.minecraft.world.entity.Entity)null,new AABB(min.getX(),min.getY(),min.getZ(),max.getX()+1,max.getY()+1,max.getZ()+1),e->e.isAlive()&&!e.isSpectator()).isEmpty())throw new Problem("entities");
    }
    static SpatialRegion collect(ServerLevel l,Player p,BlockPos a,BlockPos b,BlockPos station,int side)throws Problem{
        if(!fits(a,b,side))throw new Problem("size",side);
        BlockPos min=new BlockPos(Math.min(a.getX(),b.getX()),Math.min(a.getY(),b.getY()),Math.min(a.getZ(),b.getZ()));
        var region=new SpatialRegion(Connections.point(l,min),p.getUUID(),1+Math.abs(a.getX()-b.getX()),1+Math.abs(a.getY()-b.getY()),1+Math.abs(a.getZ()-b.getZ()));
        region.bounds(l,min,station,true);
        if(!p.mayBuild()||p.isSpectator())throw new Problem("owner");
        var ids=new HashMap<BlockState,Integer>();long size=0;
        for(int i=0;i<region.cells.length;i++){
            var pos=region.pos(min,i);var state=l.getBlockState(pos);if(state.isAir())continue;
            if(!l.mayInteract(p,pos)||state.getDestroySpeed(l,pos)<0||state.getBlock() instanceof GameMasterBlock
                ||state.getBlock() instanceof ArmillaryFrame&&ArmillarySite.get(l).containsFrame(pos)
                ||state.getBlock() instanceof SpatialChapter.Desk||state.is(Blocks.MOVING_PISTON)||state.is(Blocks.PISTON_HEAD)
                ||state.hasProperty(BlockStateProperties.EXTENDED)&&state.getValue(BlockStateProperties.EXTENDED)||state.is(FIXED))throw new Problem("fixed",pos.toShortString());
            if(state.getBlock() instanceof LibraryBlock&&!Connections.allowed(l,pos,p,Connections.EDIT|Connections.WITHDRAW))throw new Problem("owner");
            BlockPos mate=null;
            if(state.getBlock() instanceof ChestBlock&&state.getValue(ChestBlock.TYPE)!=ChestType.SINGLE)mate=pos.relative(ChestBlock.getConnectedDirection(state));
            if(state.getBlock() instanceof BedBlock)mate=pos.relative(BedBlock.getConnectedDirection(state));
            if(state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF))mate=state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF)==DoubleBlockHalf.UPPER?pos.below():pos.above();
            if(mate!=null&&!region.contains(min,mate))throw new Problem("partial",pos.toShortString());
            if(state.getBlock() instanceof CraftingWing||state.getBlock() instanceof CatalogueLectern&&state.getValue(CatalogueLectern.WORKBENCH))throw new Problem("fixed",pos.toShortString());
            var be=l.getBlockEntity(pos);
            if(be!=null){
                if(!movable(be,state,p))throw new Problem("fixed",pos.toShortString());
                var tag=be.saveWithFullMetadata(l.registryAccess());size+=tag.sizeInBytes();
                if(size>32L*1024*1024)throw new Problem("heavy");
                region.entities.put(i,tag);
            }else if(requiresTile(state))throw new Problem("invalid");
            if(state.getBlock() instanceof LibraryBlock)for(var dest:LibraryLinks.get(l).neighbors(pos)){
                if(!region.contains(min,dest))throw new Problem("link",pos.toShortString());
                int j=region.index(min,dest);if(i<j)region.links.add(new int[]{i,j});
            }
            if(NeoForge.EVENT_BUS.post(new BlockEvent.BreakEvent(l,pos,state,p)).isCanceled())throw new Problem("owner");
            region.cells[i]=ids.computeIfAbsent(state,s->{region.palette.add(s);return region.palette.size()-1;});region.count++;
        }
        if(region.count==0)throw new Problem("empty");return region;
    }
    private static boolean requiresTile(BlockState state){
        if(state.getBlock() instanceof GrandPart part)return part.kind==GrandScriptorium.Part.SHELF||part.kind==GrandScriptorium.Part.ARCHIVE;
        return state.hasBlockEntity();
    }
    private static boolean movable(BlockEntity e,BlockState state,Player who){
        if(e instanceof ConnectionNode||e instanceof SpatialChapter.Anchor||e instanceof AppendixEntity)return false;
        if(e instanceof BinderyEntity d)return d.keeper==null&&d.queued()==0&&!d.machine.active()&&!d.filing.active()&&d.machine.input==null&&d.machine.output==null;
        if(e instanceof ArmillaryEntity a)return !a.formed&&!a.tickingArea&&a.buffer==0&&(a.owner==null||a.owner.equals(who.getUUID()));
        if(e instanceof ArcaneStation station)return station.scribe==null&&station.jobs.isEmpty();
        if(e instanceof WordDesk desk)return desk.pending.isEmpty()&&(desk.owner==null||desk.owner.equals(who.getUUID()));
        if(e instanceof GrandRack)return true;
        if(e instanceof ShelfEntity||e instanceof FontEntity||e instanceof InlayEntity)return true;
        var id=BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(e.getType());
        if(id!=null&&id.getNamespace().equals("minecraft")){
            return e instanceof Container||e instanceof SignBlockEntity||e instanceof BannerBlockEntity||e instanceof SkullBlockEntity||
                e instanceof BellBlockEntity||e instanceof BeaconBlockEntity||e instanceof BeehiveBlockEntity||
                e instanceof CampfireBlockEntity||e instanceof ComparatorBlockEntity||e instanceof EnchantingTableBlockEntity||
                e instanceof EnderChestBlockEntity||e instanceof ConduitBlockEntity||e instanceof JukeboxBlockEntity||e instanceof DecoratedPotBlockEntity||e instanceof BedBlockEntity||e instanceof LecternBlockEntity;
        }
        return state.is(OPT_IN);
    }
    void destination(ServerLevel l,Player p,BlockPos min,BlockPos station,int side)throws Problem{
        if(!owner.equals(p.getUUID())||!p.mayBuild()||p.isSpectator())throw new Problem("owner");
        if(Math.max(width,Math.max(height,depth))>side)throw new Problem("size",side);
        bounds(l,min,station,true);
        for(int i=0;i<cells.length;i++){
            var at=pos(min,i);if(!l.getBlockState(at).isAir())throw new Problem("occupied",at.toShortString());
            if(cells[i]<0)continue;
            if(!l.mayInteract(p,at))throw new Problem("owner");
            var planned=palette.get(cells[i]);var snap=BlockSnapshot.create(l.dimension(),l,at);
            var probe=new BlockEvent.EntityPlaceEvent(snap,l.getBlockState(at.below()),p){
                @Override public BlockState getPlacedBlock(){return planned;}
                @Override public BlockState getState(){return planned;}
            };
            if(NeoForge.EVENT_BUS.post(probe).isCanceled())throw new Problem("owner");
        }
    }
    private CompoundTag tile(int i,BlockPos pos){var stored=entities.get(i);if(stored==null)return null;
        var tag=stored.copy();tag.putInt("x",pos.getX());tag.putInt("y",pos.getY());tag.putInt("z",pos.getZ());return tag;
    }
    void checkOriginal(ServerLevel l)throws Problem{
        BlockPos min=source.pos();
        for(int i=0;i<cells.length;i++){
            var at=pos(min,i);var state=l.getBlockState(at);
            if(cells[i]<0? !state.isAir() : state!=palette.get(cells[i]))throw new Problem("changed",at.toShortString());
            var tile=entities.get(i);
            if(tile!=null&&(l.getBlockEntity(at)==null||!l.getBlockEntity(at).saveWithFullMetadata(l.registryAccess()).equals(tile)))throw new Problem("changed",at.toShortString());
        }
    }
    void notifyNeighbours(ServerLevel l,BlockPos min,boolean placing){
        for(int i=0;i<cells.length;i++)if(cells[i]>=0){
            var at=pos(min,i);var state=l.getBlockState(at);l.updateNeighborsAt(at,placing?state.getBlock():palette.get(cells[i]).getBlock());
            if(state.hasAnalogOutputSignal())l.updateNeighbourForOutputSignal(at,state.getBlock());
            state.updateNeighbourShapes(l,at,Block.UPDATE_CLIENTS);
        }
    }
    void recoverable(ServerLevel l,BlockPos min,boolean placing)throws Problem{
        bounds(l,min,null,false);
        for(int i=0;i<cells.length;i++){
            if(cells[i]<0)continue;
            var at=pos(min,i);var state=l.getBlockState(at);if(state.isAir())continue;
            if(state!=palette.get(cells[i]))throw new Problem("changed",at.toShortString());
            var target=tile(i,at);var be=l.getBlockEntity(at);
            if(target==null||be==null)continue;
            var present=be.saveWithFullMetadata(l.registryAccess());
            if(present.equals(target))continue;
            // A crash may leave the block installed just before its saved inventory was applied.
            var initial=placing&&state.getBlock() instanceof EntityBlock block?block.newBlockEntity(at,state):null;
            if(initial==null||!initial.saveWithFullMetadata(l.registryAccess()).equals(present))throw new Problem("changed",at.toShortString());
        }
    }
    void apply(ServerLevel l,BlockPos min,boolean placing)throws Problem{
        boolean suppress=l.restoringBlockSnapshots;l.restoringBlockSnapshots=true;
        int flags=Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE|Block.UPDATE_SUPPRESS_DROPS;
        try{
            for(int i=0;i<cells.length;i++)if(cells[i]>=0){
                var at=pos(min,i);var state=placing?palette.get(cells[i]):Blocks.AIR.defaultBlockState();
                if(l.getBlockState(at)!=state){
                    if(!placing&&l.getBlockEntity(at)!=null)l.getChunkAt(at).removeBlockEntity(at);
                    if(!l.setBlock(at,state,flags))throw new Problem("changed",at.toShortString());
                }
                if(placing&&entities.containsKey(i)){
                    var be=l.getBlockEntity(at);
                    if(be==null&&state.getBlock() instanceof EntityBlock block){
                        be=block.newBlockEntity(at,state);if(be!=null)l.setBlockEntity(be);
                    }
                    if(be==null)throw new Problem("changed",at.toShortString());
                    be.loadWithComponents(tile(i,at),l.registryAccess());be.setChanged();
                    l.sendBlockUpdated(at,state,state,Block.UPDATE_CLIENTS);
                }
            }
            if(placing)for(var edge:links){
                var a=pos(min,edge[0]);var b=pos(min,edge[1]);
                if(!LibraryLinks.get(l).neighbors(a).contains(b))LibraryLinks.get(l).toggle(l,a,b);
            }
        }finally{l.restoringBlockSnapshots=suppress;}
    }
    CompoundTag save(){
        var tag=new CompoundTag();tag.putInt("Format",1);tag.put("Origin",BranchData.point(source));tag.putUUID("Owner",owner);
        tag.putIntArray("Size",new int[]{width,height,depth});tag.putIntArray("Cells",cells);
        var pal=new ListTag();for(var state:palette)pal.add(NbtUtils.writeBlockState(state));tag.put("Palette",pal);
        var be=new ListTag();entities.forEach((i,data)->{var e=new CompoundTag();e.putInt("At",i);e.put("Tile",data);be.add(e);});tag.put("Tiles",be);
        var edges=new ListTag();for(var e:links)edges.add(new IntArrayTag(e));tag.put("Edges",edges);return tag;
    }
    static SpatialRegion load(ServerLevel l,CompoundTag t)throws Problem{
        var dim=t.getIntArray("Size");var origin=BranchData.point(t.getCompound("Origin"));
        if(t.getInt("Format")!=1||origin==null||dim.length!=3||!t.hasUUID("Owner"))throw new Problem("invalid");
        var r=new SpatialRegion(origin,t.getUUID("Owner"),dim[0],dim[1],dim[2]);
        for(var val:t.getList("Palette",Tag.TAG_COMPOUND)){var tag=(CompoundTag)val;
            var state=NbtUtils.readBlockState(l.holderLookup(Registries.BLOCK),tag);
            if(state.isAir()||!NbtUtils.writeBlockState(state).equals(tag))throw new Problem("invalid");r.palette.add(state);
        }
        var states=t.getIntArray("Cells");if(states.length!=r.cells.length)throw new Problem("invalid");
        for(int i=0;i<states.length;i++){if(states[i]<-1||states[i]>=r.palette.size())throw new Problem("invalid");r.cells[i]=states[i];if(states[i]>=0)r.count++;}
        for(var obj:t.getList("Tiles",Tag.TAG_COMPOUND)){var row=(CompoundTag)obj;int i=row.getInt("At");
            if(i<0||i>=states.length||states[i]<0)throw new Problem("invalid");
            if(r.entities.put(i,row.getCompound("Tile"))!=null)throw new Problem("invalid");}
        for(int i=0;i<states.length;i++)if(states[i]>=0&&requiresTile(r.palette.get(states[i]))!=r.entities.containsKey(i))throw new Problem("invalid");
        for(var obj:t.getList("Edges",Tag.TAG_INT_ARRAY)){var pair=((IntArrayTag)obj).getAsIntArray();
            if(pair.length!=2||pair[0]<0||pair[1]>=states.length||pair[0]>=pair[1])throw new Problem("invalid");r.links.add(pair);}
        if(r.count==0)throw new Problem("empty");return r;
    }
}
