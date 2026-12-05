package dev.scriptorium;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
final class BinderyEntity extends BlockEntity{
    final NonNullList<ItemStack> patterns;
    private final NetworkRoute.View orderSource=new NetworkRoute.View();
    final PendingFiling filing=new PendingFiling(this);
    final MachineBatch machine=new MachineBatch(this);
    boolean signal,signalAbove;
    boolean catalogue(){return BinderyBlock.catalogue(role());}
    boolean accepts(ItemStack leaf){return ProcessPattern.fits(leaf,role()==6);}
    ItemStack focus=ItemStack.EMPTY;
    final NonNullList<ItemStack> targets=NonNullList.withSize(16,ItemStack.EMPTY);final int[] amounts=new int[16];java.util.UUID keeper;int cursor;
    void target(int slot,ItemStack s,int amount){targets.set(slot,s.copyWithCount(1));amounts[slot]=s.isEmpty()?0:Math.clamp(amount,1,9999999);setChanged();}
    void migrateTargets(){if(role()==2&&!focus.isEmpty()){if(targets.get(0).isEmpty())target(0,focus,focus.getCount());focus=ItemStack.EMPTY;setChanged();}}
    private LibraryIndex index,production;final LibraryPort port=new LibraryPort(this);
    final NetworkFluids fluids=new NetworkFluids(this::index);
    BinderyEntity(BlockPos p,BlockState s){super(Bindery.ENTITY.get(),p,s);patterns=NonNullList.withSize(((BinderyBlock)s.getBlock()).role==5?18:6,ItemStack.EMPTY);}
    public void setChanged(){super.setChanged();syncBays();}
    public void onLoad(){super.onLoad();syncBays();}
    private void syncBays(){
        if(!(level instanceof ServerLevel)||patterns==null||isRemoved())return;
        var state=level.getBlockState(worldPosition);if(!(state.getBlock() instanceof StandardCombinerBlock))return;
        var shown=state;for(int i=0;i<6;i++)shown=shown.setValue(ArchiveShelf.OCCUPIED.get(i),!patterns.get(i).isEmpty());
        if(shown!=state)level.setBlock(worldPosition,shown,net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
    }
    ServerLevel world(){return (ServerLevel)level;}
    int role(){var state=getBlockState();return state.getBlock() instanceof GrandDeskBlock&&state.getValue(GrandDeskBlock.PROCESSING)?6:((BinderyBlock)state.getBlock()).role;}
    boolean formedDesk(){return !(getBlockState().getBlock() instanceof GrandDeskBlock)||level instanceof ServerLevel l&&GrandLayout.at(l,worldPosition).seats(worldPosition);}
    LibraryIndex craftIndex(){
        if(production==null){production=new LibraryIndex(world(),worldPosition);production.production=true;}
        production.refresh();return production;
    }
    LibraryIndex index(){if(isRemoved())return null;if(index==null&&level instanceof ServerLevel server)index=new LibraryIndex(server,worldPosition);if(index!=null)index.refresh();return index;}
    BookKeeper workingKeeper(){return keeper!=null&&level instanceof ServerLevel l&&l.getEntity(keeper) instanceof BookKeeper mob&&mob.serves(l,worldPosition)?mob:null;}
    long demandThrough=Long.MIN_VALUE;
    long demandSince=Long.MAX_VALUE;
    private final java.util.Map<ItemKey,java.util.ArrayDeque<OrderNotices.Batch>> pending=new java.util.LinkedHashMap<>();
    java.util.List<ItemKey> orders(){return java.util.List.copyOf(pending.keySet());}
    int queued(){return pending.values().stream().mapToInt(java.util.Collection::size).sum();}
    int queued(ItemKey key){var requests=pending.get(key);return requests==null?0:requests.size();}
    long oldest(ItemKey key){var requests=pending.get(key);return requests==null?Long.MAX_VALUE:requests.getFirst().since;}
    boolean canCancel(ItemKey key,net.minecraft.world.entity.player.Player player,boolean manage){
        return batches(key).stream().anyMatch(b->manage||b.route!=null&&player.getUUID().equals(b.route.actor()));
    }
    boolean cancel(ItemKey key){return cancel(key,null,true);}
    boolean cancel(ItemKey key,net.minecraft.world.entity.player.Player player,boolean manage){
        var requests=pending.get(key);
        if(requests==null)return false;
        var batch=requests.stream().filter(b->manage||b.route!=null&&player.getUUID().equals(b.route.actor())).findFirst().orElse(null);
        if(batch==null)return false;requests.remove(batch);
        if(level instanceof ServerLevel server){OrderNotices.get(server).cancel(batch);batch.reserve.refund(this,false,batch.route);}
        if(requests.isEmpty())pending.remove(key);
        if(!machine.active()){demandThrough=Long.MIN_VALUE;demandSince=Long.MAX_VALUE;}
        setChanged();return true;
    }
    void demand(long now,long since){
        demandSince=demandThrough<now?since:Math.min(demandSince,since);
        demandThrough=now+60;
    }
    boolean enqueue(ItemKey key){return addBatch(key)!=null;}
    OrderNotices.Batch addBatch(ItemKey key){
        if(queued()>=4096)return null;
        var batch=new OrderNotices.Batch(level==null?0L:level.getGameTime());
        pending.computeIfAbsent(key,k->new java.util.ArrayDeque<>()).addLast(batch);setChanged();return batch;
    }
    OrderNotices.Batch addBatch(ItemKey key,LibraryIndex source,java.util.UUID player){
        var batch=addBatch(key);if(batch!=null){batch.route=NetworkRoute.from(source,this,player);source.record("Ordered",key.sample(),1);}return batch;
    }
    boolean enqueue(ItemKey key,java.util.UUID player){return enqueue(key,player,index());}
    boolean enqueue(ItemKey key,java.util.UUID player,LibraryIndex source){
        var batch=addBatch(key,source,player);if(batch==null)return false;
        if(player!=null)OrderNotices.get((ServerLevel)level).watch(OrderNotices.forPlayer(player,key.sample()),batch);setChanged();return true;
    }
    java.util.List<OrderNotices.Batch> batches(ItemKey key){
        var q=pending.get(key);return q==null?java.util.List.of():java.util.List.copyOf(q);
    }
    void abandon(ServerLevel level){
        var notices=OrderNotices.get(level);
        for(var rows:pending.values())for(var batch:rows){notices.cancel(batch);batch.reserve.refund(this,true,batch.route);}
        notices.cancel(machine.batch);filing.breakAt(level);
    }
    void workTick(ServerLevel level){
        if(pending.isEmpty())orderSource.close();
        if(pending.isEmpty()&&!machine.active()&&!filing.active())return;
        if(!formedDesk()){demandThrough=Long.MIN_VALUE;return;}
        var worker=assignedKeeper();
        if(!FamiliarCare.pulse(level.getGameTime(),worldPosition.asLong(),10,worker==null?0:worker.care.bonus()))return;
        if(filing.active()){filing.tick(level);if(filing.active())return;}
        if(machine.active()) machine.tick(craftIndex());
        if(pending.isEmpty())return;
        int limit=worker==null||role()==6?1:1+worker.runes.rank(FamiliarRunes.Rune.MULTITASKING);
        for(int pass=0;pass<limit && !pending.isEmpty();pass++)if(!advanceOne(level))break;
    }
    private boolean advanceOne(ServerLevel level){
        long first=pending.values().stream().mapToLong(q->q.getFirst().since).min().orElse(Long.MAX_VALUE);
        boolean firstAtTime=true;
        for(var entry:pending.entrySet()){
            var current=entry.getValue().getFirst();
            var origin=current.route==null?craftIndex():orderSource.get(current.route,this);
            if(origin==null)continue;
            var crafting=new LibraryCrafting(origin);
            boolean oldest=firstAtTime&&current.since==first;
            if(oldest)firstAtTime=false;
            crafting.order=current;crafting.orderKey=entry.getKey();crafting.orderDesk=this;
            current.reserve.stage(crafting,this,entry.getKey(),oldest);
            if(crafting.advance(entry.getKey(),this)){
                var batch=entry.getValue().removeFirst();
                if(entry.getValue().isEmpty())pending.remove(entry.getKey());
                batch.reserve.refund(this,false,batch.route);
                if(role()==6)machine.batch=batch;
                else {
                    int count=Patterns.output(crafting.working.getLast().leaf()).getCount();
                    if(filing.batch!=batch)OrderNotices.get(level).finish(batch,count);
                    demandThrough=Long.MIN_VALUE;demandSince=Long.MAX_VALUE;
                }
                setChanged();return true;
            }
        }
        return false;
    }
    BookKeeper assignedKeeper(){return keeper!=null&&level instanceof ServerLevel l&&l.getEntity(keeper) instanceof BookKeeper k && k.assigned(l,worldPosition)?k:null;}
    java.util.List<ItemStack> recipes(){
        java.util.List<ItemStack> library=patterns;
        if(getBlockState().getBlock() instanceof GrandDeskBlock){
            if(!formedDesk())return java.util.List.of();
            library=GrandLayout.at(world(),worldPosition).leaves(world());
        }
        var k=assignedKeeper();if(role()==6||k==null||k.runes.manuscripts.isEmpty())return library;
        int n=Math.min(k.runes.rank(FamiliarRunes.Rune.SCHOLARSHIP),k.runes.manuscripts.size());
        if(n==0)return library;var result=new java.util.ArrayList<ItemStack>(library);result.addAll(k.runes.manuscripts.subList(0,n));return result;
    }
    boolean hasKeeper(){return workingKeeper()!=null;}
    void sentinelTick(ServerLevel l) {
        if(Math.floorMod(l.getGameTime()+worldPosition.asLong(),10)!=0)return;
        var sample=targets.get(0);
        boolean next=!sample.isEmpty() && ((index().count(new ItemKey(sample))>=amounts[0])==signalAbove);
        if(next!=signal){signal=next;setChanged();l.updateNeighborsAt(worldPosition,getBlockState().getBlock());l.updateNeighbourForOutputSignal(worldPosition,getBlockState().getBlock());}
    }
    private final int[] requestRates=new int[16];
    void requestTick(ServerLevel l){
        long now=l.getGameTime(),offset=worldPosition.asLong();boolean base=FamiliarCare.pulse(now,offset,40,0);
        if(base){
            migrateTargets();java.util.Arrays.fill(requestRates,0);
            if(targets.stream().allMatch(ItemStack::isEmpty))return;
            var craft=new LibraryCrafting(index());
            for(int i=0;i<16;i++)if(!targets.get(i).isEmpty()){
                var candidates=craft.patterns.get(new ItemKey(targets.get(i)));
                if(candidates!=null){var k=craft.preferred(candidates).desk().assignedKeeper();if(k!=null)requestRates[i]=k.care.bonus();}
            }
        }
        for(int step=0;step<16;step++){
            int i=(cursor+step)%16;var goal=targets.get(i);
            if(goal.isEmpty()||!FamiliarCare.pulse(now,offset,40,requestRates[i]))continue;
            var lib=craftIndex();var key=new ItemKey(goal);
            if(lib.count(key)>=amounts[i]||lib.automation().stream().anyMatch(d->d.machine.active()&&lib.sameDestination(d.machine.route,d)&&key.equals(new ItemKey(d.machine.product()))))continue;
            if(lib.magical.stream().anyMatch(st->st.jobs.stream().anyMatch(j->!j.external&&lib.localNodes.contains(j.origin)&&key.equals(new ItemKey(j.target)))))continue;
            var craft=new LibraryCrafting(lib);
            if(!craft.patterns.containsKey(key)&&craft.magic(key,null)){cursor=(i+1)%16;return;}
            if(!craft.produce(key))continue;
            if(!craft.working.isEmpty()){
                var desk=craft.working.getLast().desk();var keeper=desk.workingKeeper();
                int extra=keeper==null?0:keeper.runes.rank(FamiliarRunes.Rune.MULTITASKING);
                for(int n=0;n<extra&&lib.count(key)<amounts[i];n++)if(!new LibraryCrafting(lib).advance(key,desk))break;
            }
            cursor=(i+1)%16;return;
        }
    }
    @Override public void setRemoved(){orderSource.close();machine.source.close();if(index!=null){index.close();index=null;}if(production!=null){production.close();production=null;}super.setRemoved();}
    @Override protected void saveAdditional(CompoundTag t,HolderLookup.Provider r){super.saveAdditional(t,r);filing.save(t,r);var job=new CompoundTag();machine.save(job,r);if(!job.isEmpty())t.put("Machine",job);t.putBoolean("StockSignal",signal);t.putBoolean("SignalAbove",signalAbove);var orders=new net.minecraft.nbt.ListTag();pending.forEach((key,n)->{var order=new CompoundTag();order.put("Item",key.sample().save(r));order.putInt("Batches",n.size());var requests=new net.minecraft.nbt.ListTag();for(var batch:n)requests.add(batch.save(r));order.put("Requests",requests);orders.add(order);});if(!orders.isEmpty())t.put("Orders",orders);ContainerHelper.saveAllItems(t,patterns,r);var entries=new CompoundTag();ContainerHelper.saveAllItems(entries,targets,r);t.put("Targets",entries);t.putIntArray("Quantities",amounts);if(keeper!=null)t.putUUID("Keeper",keeper);if(!focus.isEmpty())t.put("Focus",focus.save(r));}
    @Override protected void loadAdditional(CompoundTag t,HolderLookup.Provider r){super.loadAdditional(t,r);filing.load(t,r);machine.load(t.getCompound("Machine"),r);signal=t.getBoolean("StockSignal");signalAbove=t.getBoolean("SignalAbove");pending.clear();for(var raw:t.getList("Orders",10)){var order=(CompoundTag)raw;int n=Math.min(4096-queued(),order.getInt("Batches"));if(n>0)ItemStack.parse(r,order.getCompound("Item")).ifPresent(s->{
            var requests=pending.computeIfAbsent(new ItemKey(s),k->new java.util.ArrayDeque<>());
            var rows=order.getList("Requests",10);var times=order.getLongArray("RequestTimes");
            for(int i=0;i<n;i++)requests.addLast(i<rows.size()?OrderNotices.Batch.load(rows.getCompound(i),r):new OrderNotices.Batch(i<times.length?times[i]:0L));
        });}patterns.clear();ContainerHelper.loadAllItems(t,patterns,r);targets.clear();ContainerHelper.loadAllItems(t.getCompound("Targets"),targets,r);var nums=t.getIntArray("Quantities");for(int i=0;i<16;i++)amounts[i]=i<nums.length?Math.clamp(nums[i],0,9999999):0;keeper=t.hasUUID("Keeper")?t.getUUID("Keeper"):null;focus=ItemStack.parseOptional(r,t.getCompound("Focus"));}
}
