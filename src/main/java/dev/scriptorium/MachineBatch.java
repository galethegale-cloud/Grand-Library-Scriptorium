package dev.scriptorium;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.*;

final class MachineBatch {
    final BinderyEntity desk;
    final NetworkRoute.View source=new NetworkRoute.View();
    ExternalStorage.Face input, output;
    private ItemStack pattern=ItemStack.EMPTY;
    private boolean returning,aborted;
    OrderNotices.Batch batch;
    NetworkRoute route;
    private int primaryFiled;
    int outstanding(){return !active()||aborted?0:Math.max(0,product().getCount()-primaryFiled);}
    private final List<ItemStack> sending=new ArrayList<>(), expected=new ArrayList<>(), held=new ArrayList<>();
    MachineBatch(BinderyEntity desk) { this.desk=desk; }
    boolean active() { return !pattern.isEmpty(); }
    ItemStack product() { return Patterns.output(pattern); }
    int phase() { return !active()?0:!sending.isEmpty()?1:!expected.isEmpty()?2:3; }
    ExternalStorage.Face endpoint(boolean out) {
        var face=out?output:input;
        if(face!=null) return face;
        var back=desk.getBlockState().getValue(LibraryFurniture.FACING).getOpposite();
        return new ExternalStorage.Face(desk.getBlockPos().relative(back),out?Direction.DOWN:Direction.UP);
    }
    static IItemHandler handler(ServerLevel level, ExternalStorage.Face face) {
        if(!level.hasChunkAt(face.pos()) || level.getBlockState(face.pos()).getBlock() instanceof LibraryBlock) return null;
        var state=level.getBlockState(face.pos());
        if(state.getBlock() instanceof ChestBlock && state.getValue(ChestBlock.TYPE)!=ChestType.SINGLE &&
                !level.hasChunkAt(face.pos().relative(ChestBlock.getConnectedDirection(state)))) return null;
        return level.getCapability(Capabilities.ItemHandler.BLOCK,face.pos(),face.side());
    }
    void bind(ServerLevel level,Player player,ItemStack marker,boolean out) {
        if(active()) { AtlasResearch.message(player,"Finish the current batch before moving a machine link."); return; }
        var t=Atlases.tag(marker);
        if(!t.contains("MachinePoint") || !level.dimension().location().toString().equals(t.getString("MachineDim"))) {
            AtlasResearch.message(player,"Mark the external machine face first."); return;
        }
        var face=new ExternalStorage.Face(BlockPos.of(t.getLong("MachinePoint")),Direction.from3DDataValue(t.getInt("MachineSide")));
        int range=LibraryConfig.value(LibraryConfig.RANGE);
        if(desk.getBlockPos().distSqr(face.pos())>(double)range*range || !level.mayInteract(player,face.pos()) || handler(level,face)==null) {
            AtlasResearch.message(player,"That machine face is unavailable or out of range."); return;
        }
        if(face.equals(out?output:input)) face=null;
        if(out) output=face; else input=face;
        desk.setChanged();
        AtlasResearch.message(player,(out?"Machine output: ":"Machine input: ")+endpoint(out).pos().toShortString()+" / "+endpoint(out).side().getName());
    }
    private List<BlockPos> points(LibraryIndex lib) {
        return List.of(desk.index().external.identity(endpoint(false)),desk.index().external.identity(endpoint(true)));
    }
    boolean online(LibraryIndex lib) {
        return handler(desk.world(),endpoint(false))!=null && handler(desk.world(),endpoint(true))!=null &&
                !lib.external.exposes(desk.world(),endpoint(false)) && !lib.external.exposes(desk.world(),endpoint(true)) && !desk.index().external.exposes(endpoint(false)) && !desk.index().external.exposes(endpoint(true));
    }
    boolean ready(LibraryIndex lib,ItemStack leaf) {
        if(active() || !ProcessPattern.fits(leaf,true) || !online(lib) ||
                !MachineClaims.get(desk.world()).available(desk.getBlockPos(),points(lib))) return false;
        var in=handler(desk.world(),endpoint(false));
        for(var sample:ProcessPattern.stacks(leaf,false)) {
            for(int i=0;i<in.getSlots();i++) if(in.isItemValid(i,sample) && !in.getStackInSlot(i).isEmpty()) return false;
            if(ItemHandlerHelper.insertItem(in,sample.copy(),true).getCount()==sample.getCount()) return false;
        }
        var out=handler(desk.world(),endpoint(true));
        for(var sample:ProcessPattern.stacks(leaf,true)) for(int i=0;i<out.getSlots();i++)
            if(matches(sample,out.extractItem(i,sample.getCount(),true))) return false;
        return true;
    }
    boolean start(LibraryIndex lib, ItemStack leaf,long since) {
        return start(lib,leaf,since,null);
    }
    boolean start(LibraryIndex lib,ItemStack leaf,long since,PatternReserve reserve){
        if(!ready(lib,leaf)) return false;
        var ingredients=ProcessPattern.stacks(leaf,false);
        var needed=new LinkedHashMap<ItemKey,Integer>();
        for(var sample:ingredients) needed.merge(new ItemKey(sample),sample.getCount(),Integer::sum);
        if(needed.entrySet().stream().anyMatch(e->lib.available(e.getKey(),Connections.CRAFT)<e.getValue()-(reserve==null?0:reserve.stock.getOrDefault(e.getKey(),0)))) return false;
        long now=lib.level.getGameTime();
        desk.demand(now,since);
        var keeper=desk.workingKeeper();
        if(keeper==null || keeper.lastWorkTime==now) return false;
        var claims=MachineClaims.get(desk.world());
        claims.claim(desk.getBlockPos(),points(lib));
        route=NetworkRoute.from(lib,desk,lib.actor);pattern=leaf.copyWithCount(1);returning=false;aborted=false;batch=null;primaryFiled=0;
        for(var sample:ingredients) {
            var key=new ItemKey(sample);int heldCount=reserve==null?0:PatternReserve.debit(reserve.stock,key,sample.getCount());
            if(heldCount>0)sending.add(sample.copyWithCount(heldCount));
            int missing=sample.getCount()-heldCount;
            var taken=missing==0?ItemStack.EMPTY:lib.withdraw(key,missing);
            if(!taken.isEmpty()) sending.add(taken);
            if(taken.getCount()!=missing) {
                returning=true;aborted=true;held.addAll(sending); sending.clear(); desk.setChanged(); return false;
            }
        }
        expected.addAll(ProcessPattern.requiredOutputs(leaf));batch=new OrderNotices.Batch(since);
        desk.setChanged();
        keeper.observe(desk.world());
        return true;
    }
    private static boolean matches(ItemStack sample,ItemStack actual) {
        return !actual.isEmpty() && ItemStack.isSameItemSameComponents(sample,actual);
    }
    boolean needsKeeper() {
        var library=route==null?desk.craftIndex():source.get(route,desk);
        return library!=null&&canServe(library);
    }
    private boolean canServe(LibraryIndex lib){
        if(!active())return false;
        if(!sending.isEmpty() || !expected.isEmpty())return online(lib);
        return held.isEmpty() || held.stream().anyMatch(lib::canRetain);
    }
    void tick(LibraryIndex lib){
        var origin=route==null?lib:source.get(route,desk);
        if(origin==null){desk.demandThrough=Long.MIN_VALUE;return;}
        tickOrigin(origin);
    }
    void tickOrigin(LibraryIndex lib) {
        if(!active())return;
        if(!canServe(lib)) {
            desk.demandThrough=Long.MIN_VALUE;return;
        }
        long now=lib.level.getGameTime();
        desk.demand(now,desk.demandSince==Long.MAX_VALUE?now:desk.demandSince);
        var keeper=desk.workingKeeper();
        if(keeper==null || keeper.lastWorkTime==now) return;
        keeper.observe(desk.world());
        var in=handler(desk.world(),endpoint(false));
        for(var it=sending.listIterator();it.hasNext();) {
            var stack=it.next();
            var rest=ItemHandlerHelper.insertItem(in,stack.copy(),false);
            if(rest.getCount()!=stack.getCount()) {
                if(rest.isEmpty()) it.remove(); else it.set(rest);
                desk.setChanged();
            }
        }
        var out=handler(desk.world(),endpoint(true));
        for(var it=expected.iterator();it.hasNext();) {
            var want=it.next();
            for(int slot=0;slot<out.getSlots()&&!want.isEmpty();slot++) {
                var offered=out.extractItem(slot,want.getCount(),true);
                if(!matches(want,offered)) continue;
                var actual=out.extractItem(slot,Math.min(want.getCount(),offered.getCount()),false);
                if(actual.isEmpty()) continue;
                if(matches(want,actual)) want.shrink(actual.getCount());
                held.add(actual); desk.setChanged();
            }
            if(want.isEmpty()) it.remove();
        }
        if(sending.isEmpty() && expected.isEmpty() && out!=null && !product().isEmpty() && !returning) {
            // Chance yields and surplus of declared products belong to this batch on a dedicated output.
            for(var sample:ProcessPattern.stacks(pattern,true)) for(int slot=0;slot<out.getSlots();slot++) {
                var seen=out.extractItem(slot,sample.getMaxStackSize(),true);
                if(matches(sample,seen)) {var extra=out.extractItem(slot,seen.getCount(),false);if(!extra.isEmpty()){held.add(extra);desk.setChanged();}}
            }
            returning=true;desk.setChanged();
        }
        for(var it=held.iterator();it.hasNext();) {
            var stack=it.next();
            int stored=lib.fileRetained(stack);
            if(aborted&&stored<stack.getCount())stored+=ScholarComfort.storeRecovery(lib,stack.copyWithCount(stack.getCount()-stored));
            if(stored>0) { if(!aborted && matches(product(),stack))primaryFiled+=stored;stack.shrink(stored); if(stack.isEmpty()) it.remove(); desk.setChanged(); }
        }
        if(sending.isEmpty() && expected.isEmpty() && held.isEmpty()) {
            if(!aborted)OrderNotices.get(lib.level).finish(batch,primaryFiled);
            source.close();pattern=ItemStack.EMPTY;batch=null;route=null;desk.demandThrough=Long.MIN_VALUE;
            MachineClaims.get(desk.world()).release(desk.getBlockPos()); desk.setChanged();
        } else if(sending.isEmpty() && expected.isEmpty()) desk.demandThrough=Long.MIN_VALUE;
    }
    void breakAt(ServerLevel level) {
        for(var stacks:List.of(sending,held)) for(var stack:stacks) ScholarComfort.salvage(desk,stack);
        MachineClaims.get(level).release(desk.getBlockPos());
    }
    private static void writeFace(CompoundTag tag,String name,ExternalStorage.Face f) {
        if(f!=null) {tag.putLong(name,f.pos().asLong());tag.putInt(name+"Side",f.side().get3DDataValue());}
    }
    private static ExternalStorage.Face readFace(CompoundTag tag,String name) {
        return tag.contains(name)?new ExternalStorage.Face(BlockPos.of(tag.getLong(name)),Direction.from3DDataValue(tag.getInt(name+"Side"))):null;
    }
    void save(CompoundTag tag,HolderLookup.Provider r) {
        writeFace(tag,"Input",input); writeFace(tag,"Output",output);
        if(!active()) return;
        if(route!=null)tag.put("Home",route.save());
        tag.putBoolean("Aborted",aborted);tag.putInt("PrimaryFiled",primaryFiled);if(batch!=null)tag.put("OrderBatch",batch.save(r));
        tag.putBoolean("Collected",returning);tag.put("Pattern",pattern.save(r)); put(tag,"Sending",sending,r); put(tag,"Expected",expected,r); put(tag,"Held",held,r);
    }
    void load(CompoundTag tag,HolderLookup.Provider r) {
        source.close();
        route=NetworkRoute.load(tag.getCompound("Home"));returning=tag.getBoolean("Collected");input=readFace(tag,"Input"); output=readFace(tag,"Output"); pattern=ItemStack.parseOptional(r,tag.getCompound("Pattern"));
        aborted=tag.getBoolean("Aborted");primaryFiled=Math.max(0,tag.getInt("PrimaryFiled"));
        batch=active()&&!aborted?OrderNotices.Batch.load(tag.getCompound("OrderBatch"),r):null;
        get(tag,"Sending",sending,r); get(tag,"Expected",expected,r); get(tag,"Held",held,r);
    }
    private static void put(CompoundTag tag,String name,List<ItemStack> stacks,HolderLookup.Provider r) {
        var list=new ListTag(); for(var s:stacks) if(!s.isEmpty()) list.add(s.save(r)); tag.put(name,list);
    }
    private static void get(CompoundTag tag,String name,List<ItemStack> stacks,HolderLookup.Provider r) {
        stacks.clear(); for(var t:tag.getList(name,Tag.TAG_COMPOUND)) ItemStack.parse(r,t).ifPresent(stacks::add);
    }
}
