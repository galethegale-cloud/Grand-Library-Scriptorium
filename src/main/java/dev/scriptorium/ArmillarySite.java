package dev.scriptorium;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.*;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.common.world.chunk.TicketHelper;

final class ArmillarySite extends SavedData {
    record Part(BlockPos offset,boolean corner,Direction.Axis axis) {
        Block block(){return corner?Armillaries.KEYSTONE.get():Armillaries.STRUT.get();}
    }
    static final List<Part> PARTS=parts();
    private static List<Part> parts(){
        var list=new ArrayList<Part>();
        for(int x=-2;x<=2;x++)for(int y=-2;y<=2;y++)for(int z=-2;z<=2;z++){
            int edges=(Math.abs(x)==2?1:0)+(Math.abs(y)==2?1:0)+(Math.abs(z)==2?1:0);
            if(edges>=2)list.add(new Part(new BlockPos(x,y,z),edges==3,Math.abs(x)!=2?Direction.Axis.X:Math.abs(z)!=2?Direction.Axis.Z:Direction.Axis.Y));
        }
        return List.copyOf(list);
    }
    private static final Factory<ArmillarySite> FACTORY=new Factory<>(ArmillarySite::new,ArmillarySite::load);
    private final Set<BlockPos> centres=new HashSet<>(),broken=new HashSet<>();
    static ArmillarySite get(ServerLevel l){return l.getDataStorage().computeIfAbsent(FACTORY,"scriptorium_armillary_sites");}
    boolean overlaps(BlockPos p){
        for(var other:centres)if(!other.equals(p)&&Math.abs(other.getX()-p.getX())<=4&&Math.abs(other.getY()-p.getY())<=4&&Math.abs(other.getZ()-p.getZ())<=4)return true;
        return false;
    }
    void add(BlockPos p){centres.add(p.immutable());broken.remove(p);setDirty();}
    void remove(BlockPos p){centres.remove(p);broken.remove(p);setDirty();}
    boolean invalidated(BlockPos p){return broken.contains(p);}
    BlockPos controllerForFrame(BlockPos part){
        if(!centres.isEmpty())for(var slot:PARTS){
            var p=part.subtract(slot.offset());if(centres.contains(p))return p;
        }
        return null;
    }
    boolean containsFrame(BlockPos part){return controllerForFrame(part)!=null;}
    private final Set<BlockPos> revealOnLoad=new HashSet<>();
    private static void setFrameState(ServerLevel level,BlockPos pos,boolean assembled){
        var state=level.getBlockState(pos);
        if(state.getBlock() instanceof ArmillaryFrame && state.getValue(ArmillaryFrame.ASSEMBLED)!=assembled)
            level.setBlock(pos,state.setValue(ArmillaryFrame.ASSEMBLED,assembled),Block.UPDATE_CLIENTS);
    }
    void showAssembly(ServerLevel level,BlockPos center,boolean assembled){
        for(var part:PARTS){
            var pos=center.offset(part.offset());
            if(level.hasChunkAt(pos))setFrameState(level,pos,assembled);
            else if(!assembled&&revealOnLoad.add(pos))setDirty();
        }
    }
    void chunkReady(ServerLevel level,ChunkPos chunk){
        boolean changed=revealOnLoad.removeIf(pos->{
            if(!new ChunkPos(pos).equals(chunk)||!level.hasChunkAt(pos))return false;
            var center=controllerForFrame(pos);
            setFrameState(level,pos,center!=null&&!invalidated(center));return true;
        });
        if(changed)setDirty();
    }
    void frameBroken(ServerLevel l,BlockPos part){
        if(centres.isEmpty())return;
        for(var slot:PARTS){
            var p=part.subtract(slot.offset());
            if(!centres.contains(p))continue;
            if(l.hasChunkAt(p)&&l.getBlockEntity(p) instanceof ArmillaryEntity e)e.disassemble(l);
            else{broken.add(p);showAssembly(l,p,false);setDirty();}
        }
    }
    public CompoundTag save(CompoundTag t,HolderLookup.Provider r){
        t.putLongArray("Reveal",revealOnLoad.stream().mapToLong(BlockPos::asLong).toArray());t.putLongArray("Centres",centres.stream().mapToLong(BlockPos::asLong).toArray());t.putLongArray("Broken",broken.stream().mapToLong(BlockPos::asLong).toArray());return t;
    }
    private static ArmillarySite load(CompoundTag t,HolderLookup.Provider r){var o=new ArmillarySite();
        for(long p:t.getLongArray("Reveal"))o.revealOnLoad.add(BlockPos.of(p));for(long p:t.getLongArray("Centres"))o.centres.add(BlockPos.of(p));for(long p:t.getLongArray("Broken"))o.broken.add(BlockPos.of(p));return o;}
    static boolean loaded(ServerLevel l,BlockPos p){
        return l.hasChunksAt(p.offset(-2,-2,-2),p.offset(2,2,2)) && !l.isOutsideBuildHeight(p.below(2))&&!l.isOutsideBuildHeight(p.above(2));
    }
    static boolean correct(BlockGetter l,BlockPos centre,BlockPos p){
        return correct(l.getBlockState(p),centre,p);
    }
    private static boolean correct(BlockState s,BlockPos centre,BlockPos p){
        int x=Math.abs(p.getX()-centre.getX()),y=Math.abs(p.getY()-centre.getY()),z=Math.abs(p.getZ()-centre.getZ());
        int edges=(x==2?1:0)+(y==2?1:0)+(z==2?1:0);
        if(x+y+z==0)return s.is(Armillaries.LARGE.get());
        return edges<2?s.isAir():s.is(edges==3?Armillaries.KEYSTONE.get():Armillaries.STRUT.get());
    }
    static int missing(ServerLevel l,BlockPos p){
        return inspect(l,p,false);
    }
    static int inspect(ServerLevel level,BlockPos center,boolean formed){
        if(!loaded(level,center))return -1;
        int missing=0;
        List<BlockPos> visible=null;
        for(var pos:BlockPos.betweenClosed(center.offset(-2,-2,-2),center.offset(2,2,2))){
            var state=level.getBlockState(pos);
            if(!correct(state,center,pos)){missing++;continue;}
            if(formed&&state.getBlock() instanceof ArmillaryFrame&&!state.getValue(ArmillaryFrame.ASSEMBLED)){
                if(visible==null)visible=new ArrayList<>();
                visible.add(pos.immutable());
            }
        }
        if(missing==0&&visible!=null)for(var pos:visible)setFrameState(level,pos,true);
        return missing;
    }
    static boolean powered(ServerLevel l,BlockPos p){
        if(l.hasNeighborSignal(p))return true;
        for(var part:PARTS)if(part.corner()){
            var pos=p.offset(part.offset());if(l.hasChunkAt(pos)&&l.hasNeighborSignal(pos))return true;
        }
        return false;
    }
    static boolean openSky(ServerLevel l,BlockPos p){
        for(int dx=-2;dx<=2;dx++)for(int dz=-2;dz<=2;dz++){
            int x=p.getX()+dx,z=p.getZ()+dz;
            var chunk=l.getChunkSource().getChunkNow(x>>4,z>>4);
            if(chunk==null)return false;
            int top=chunk.getHeight(Heightmap.Types.WORLD_SURFACE,x&15,z&15);
            for(int y=Math.max(p.getY()+3,l.getMinBuildHeight());y<=top;){
                var section=chunk.getSection(l.getSectionIndex(y));
                int end=Math.min(top+1,((y>>4)+1)<<4);
                if(!section.hasOnlyAir())for(int yy=y;yy<end;yy++){
                    var state=section.getBlockState(x&15,yy&15,z&15);
                    if(!state.isAir()&&!state.is(net.neoforged.neoforge.common.Tags.Blocks.GLASS_BLOCKS)
                            &&!state.is(net.neoforged.neoforge.common.Tags.Blocks.GLASS_PANES))return false;
                }
                y=end;
            }
        }
        return true;
    }
    static void tickets(ServerLevel l,BlockPos p,boolean on){
        for(int x=(p.getX()-2)>>4;x<=(p.getX()+2)>>4;x++)for(int z=(p.getZ()-2)>>4;z<=(p.getZ()+2)>>4;z++)
            Armillaries.TICKETS.forceChunk(l,p,x,z,on,true);
    }
    static void validateTickets(ServerLevel l,TicketHelper helper){
        for(var e:new ArrayList<>(helper.getBlockTickets().entrySet())){
            var p=e.getKey();
            if(!LibraryConfig.on(LibraryConfig.ARMILLARY_LOAD)||!(l.getBlockEntity(p) instanceof ArmillaryEntity a)||!a.formed||!a.tickingArea||get(l).invalidated(p)){
                helper.removeAllTickets(p);continue;
            }
            for(long n:e.getValue().ticking().toLongArray()){
                var c=new ChunkPos(n);if(c.x<(p.getX()-2>>4)||c.x>(p.getX()+2>>4)||c.z<(p.getZ()-2>>4)||c.z>(p.getZ()+2>>4))helper.removeTicket(p,n,true);
            }
            for(long n:e.getValue().nonTicking().toLongArray())helper.removeTicket(p,n,false);
        }
    }
    static double rate(ServerLevel l,BlockPos p){
        var dim=l.dimension();boolean nether=dim==Level.NETHER;
        long time=Math.floorMod(l.getDayTime(),24000L);
        return perSecond(dim,!nether&&openSky(l,p),time>=13000&&time<23000,
            dim!=Level.END&&!nether&&l.getBiome(p).is(Biomes.DEEP_DARK),
            dim==Level.END&&l.getBiome(p).is(Biomes.END_HIGHLANDS),p.getY()-l.getMinBuildHeight());
    }
    static double perSecond(net.minecraft.resources.ResourceKey<Level> dim,boolean sky,boolean night,boolean deep,boolean highlands,int height){
        boolean nether=dim==Level.NETHER,end=dim==Level.END;
        double factor=nether?LibraryConfig.ARMILLARY_NETHER.get():end?LibraryConfig.ARMILLARY_END.get():1;
        double exponent=0;
        if(!nether){
            if(sky)exponent+=LibraryConfig.ARMILLARY_SKY.get();
            if(end){
                if(highlands)exponent+=LibraryConfig.ARMILLARY_HIGHLANDS.get();
                if(height>=0&&height<=30)exponent+=LibraryConfig.ARMILLARY_VOID.get();
            }else{
                if(night)exponent+=LibraryConfig.ARMILLARY_NIGHT.get();
                if(deep)exponent+=LibraryConfig.ARMILLARY_DEEP.get();
            }
        }
        return LibraryConfig.ARMILLARY_BASE.get()*factor*Math.pow(2,exponent);
    }
}
