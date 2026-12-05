package dev.scriptorium;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/** Live, sided views of loaded external blocks. The Appendix never holds a copy of their stock. */
final class ExternalStorage {
    record Face(BlockPos pos,Direction side,net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dimension){
        Face(BlockPos pos,Direction side){this(pos,side,null);}
    }
    private final ServerLevel level;
    private final Map<Face,Integer> faces = new LinkedHashMap<>();
    private Map<ItemKey,Long> counts = Map.of();
    private long lastScan = Long.MIN_VALUE;
    // Some third-party handlers delegate to another logistics network, which can lead back here.
    private static final ThreadLocal<Boolean> VISITING = ThreadLocal.withInitial(() -> false);

    ExternalStorage(ServerLevel level) { this.level = level; }
    void clear() { faces.clear(); counts=Map.of(); lastScan=Long.MIN_VALUE; }
    void add(Face face){add(level,face,Connections.ALL);}
    void add(ServerLevel l,Face f,int rights){var face=new Face(f.pos,f.side,l==level?null:l.dimension());faces.merge(face,rights,(a,b)->a|b);}
    private ServerLevel world(Face f){return f.dimension==null?level:level.getServer().getLevel(f.dimension);}
    boolean permits(Face f,int rights){return (faces.getOrDefault(f,0)&rights)==rights;}

    private List<Face> loaded(int rights) {
        var out=new ArrayList<Face>();
        for(var face:faces.keySet()) {
            var level=world(face);if(level==null||!permits(face,rights))continue;
            if(!level.hasChunkAt(face.pos)) continue;
            var state=level.getBlockState(face.pos);
            if(state.getBlock() instanceof LibraryBlock) continue;
            if(state.getBlock() instanceof ChestBlock && state.getValue(ChestBlock.TYPE)!=ChestType.SINGLE &&
                !level.hasChunkAt(face.pos.relative(ChestBlock.getConnectedDirection(state)))) continue;
            if(MachineClaims.get(level).claimed(identity(face)))continue;
            out.add(face);
        }
        return out;
    }

    boolean exposes(Face face){return exposes(level,face);}
    boolean exposes(ServerLevel world,Face input) {
        var face=new Face(input.pos,input.side,world==level?null:world.dimension());var id=identity(face);
        return loaded(Connections.VIEW).stream().anyMatch(f->world(f)==world(face)&&id.equals(identity(f)));
    }
    BlockPos identity(Face face) {
        var level=world(face);if(level==null||!level.hasChunkAt(face.pos))return face.pos;
        var state=level.getBlockState(face.pos);
        if(state.getBlock() instanceof ChestBlock && state.getValue(ChestBlock.TYPE)!=ChestType.SINGLE) {
            var other=face.pos.relative(ChestBlock.getConnectedDirection(state));
            if(other.compareTo(face.pos)<0) return other;
        }
        return face.pos;
    }
    interface Visit { boolean accept(IItemHandler handler); }
    void visit(Visit action){visit(Connections.VIEW,action);}
    void visit(int rights,Visit action) {
        if(faces.isEmpty() || VISITING.get()) return;
        VISITING.set(true);
        try {
            var positions=new HashSet<net.minecraft.core.GlobalPos>();
            var visited=Collections.newSetFromMap(new IdentityHashMap<IItemHandler,Boolean>());
            for(var face:loaded(rights)) {
                var level=world(face);
                var handler=level.getCapability(Capabilities.ItemHandler.BLOCK,face.pos,face.side);
                if(handler!=null && !(handler instanceof LibraryPort) && positions.add(Connections.point(level,identity(face))) && visited.add(handler) && action.accept(handler)) break;
            }
        } finally { VISITING.remove(); }
    }
    boolean refresh() {
        if(faces.isEmpty() || lastScan==level.getGameTime() || VISITING.get()) return false;
        lastScan=level.getGameTime();
        var next=new LinkedHashMap<ItemKey,Long>();
        visit(handler->{
            for(int slot=0;slot<handler.getSlots();slot++) {
                var stack=handler.getStackInSlot(slot);
                if(!stack.isEmpty()) next.merge(new ItemKey(stack),(long)stack.getCount(),Long::sum);
            }
            return false;
        });
        if(counts.equals(next)) return false;
        counts=next;
        return true;
    }
    void changed() { lastScan=Long.MIN_VALUE; }
    long count(ItemKey key,int rights){
        if(faces.isEmpty())return 0;
        if(faces.values().stream().allMatch(mask->(mask&rights)==rights))return counts.getOrDefault(key,0L);
        long[] n={0};visit(rights,handler->{
            for(int i=0;i<handler.getSlots();i++){var stack=handler.getStackInSlot(i);
                if(ItemStack.isSameItemSameComponents(stack,key.sample()))n[0]+=stack.getCount();}
            return false;
        });return n[0];
    }
    Map<ItemKey,Long> counts() { return counts; }
    int insert(ItemStack stack,int max,boolean simulate){return insert(stack,max,simulate,Connections.DEPOSIT);}
    int insert(ItemStack stack,int max,boolean simulate,int rights) {
        if(max<=0) return 0;
        int[] remaining={max};
        visit(rights,handler->{
            for(int slot=0;slot<handler.getSlots() && remaining[0]>0;slot++) {
                var offered=stack.copyWithCount(remaining[0]);
                remaining[0]=handler.insertItem(slot,offered,simulate).getCount();
            }
            return remaining[0]==0;
        });
        if(!simulate && remaining[0]!=max) lastScan=Long.MIN_VALUE;
        return max-remaining[0];
    }
    int extract(ItemKey key,int max,int rights,boolean simulate) {
        if(max<=0) return 0;
        int[] remaining={max};
        visit(rights,handler->{
            for(int slot=0;slot<handler.getSlots() && remaining[0]>0;slot++) {
                if(!ItemStack.isSameItemSameComponents(handler.getStackInSlot(slot),key.sample())) continue;
                var preview=handler.extractItem(slot,remaining[0],true);
                if(preview.isEmpty() || !ItemStack.isSameItemSameComponents(preview,key.sample())) continue;
                var actual=simulate?preview:handler.extractItem(slot,Math.min(remaining[0],preview.getCount()),false);
                remaining[0]-=actual.getCount();
            }
            return remaining[0]==0;
        });
        if(!simulate && remaining[0]!=max) lastScan=Long.MIN_VALUE;
        return max-remaining[0];
    }
    Map<Face,IFluidHandler> tanks(){return tanks(Connections.VIEW);}
    Map<Face,IFluidHandler> tanks(int rights) {
        var result=new LinkedHashMap<Face,IFluidHandler>();
        var positions=new HashSet<net.minecraft.core.GlobalPos>();
        var seen=Collections.newSetFromMap(new IdentityHashMap<IFluidHandler,Boolean>());
        for(var face:loaded(rights)) {
                var level=world(face);
            var tank=level.getCapability(Capabilities.FluidHandler.BLOCK,face.pos,face.side);
            if(tank!=null && positions.add(Connections.point(level,identity(face))) && seen.add(tank)) result.put(face,tank);
        }
        return result;
    }
}
