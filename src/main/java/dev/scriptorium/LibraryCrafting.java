package dev.scriptorium;
import java.util.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;
/** Plan on independent book copies. A failed chain never changes a shelf. */
final class LibraryCrafting{
    final LibraryIndex index;final List<Bay> bays=new ArrayList<>();final Map<ItemKey,List<PatternSource>> patterns=new LinkedHashMap<>();int steps;
    record PatternSource(ItemStack leaf,BinderyEntity desk){}
    BinderyEntity rootDesk;
    AppendixCrafting external;
    OrderNotices.Batch order;
    BinderyEntity orderDesk;
    ItemKey orderKey;
    Map<ItemKey,Integer> reserved;
    private final List<ItemKey> consumed = new ArrayList<>();
    private List<ItemKey> alternatives;
    List<ItemKey> alternatives(){if(alternatives==null)alternatives=index.matching("");return alternatives;}
    boolean usesReserve(PatternSource source){return order!=null && orderDesk==source.desk() && order.reserve.matches(source.leaf());}
    final List<PatternSource> working=new ArrayList<>();
    record Bay(ShelfEntity shelf,int slot,ItemStack before,ItemStack draft){}
    LibraryCrafting(LibraryIndex lib){index=lib;lib.refresh();
        for(var desk:lib.automation()){
            if(!desk.catalogue())continue;
            if(desk.keeper==null||!lib.permits(desk,Connections.CRAFT))continue;
            for(var leaf:desk.recipes()){var out=Patterns.output(leaf);if(desk.accepts(leaf))patterns.computeIfAbsent(new ItemKey(out),k->new ArrayList<>()).add(new PatternSource(leaf,desk));}
        }
    }
    boolean produce(ItemKey wanted){
        return advance(wanted,null);
    }
    boolean advance(ItemKey wanted,BinderyEntity required){
        rootDesk=required;
        if(!plan(wanted)) {
            if(index.automation().stream().noneMatch(d->d.role()==6))return false;
            var chain=new ManuscriptPlan(this).plan(wanted,required);
            if(chain.isEmpty())return false;
            var first=chain.getFirst();
            if(ProcessPattern.is(first.leaf())) {
                boolean started=first.desk().machine.start(index,first.leaf(),required==null?index.level.getGameTime():required.oldest(wanted),chain.size()==1&&usesReserve(first)?order.reserve:null);
                return started && chain.size()==1;
            }
            var intermediate=new ItemKey(Patterns.output(first.leaf()));
            rootDesk=first.desk();
            if(plan(intermediate) && working.size()==1) {
                first.desk().demand(index.level.getGameTime(),required==null?index.level.getGameTime():required.oldest(wanted));
                if(first.desk().workingKeeper()!=null)commit();
            }
            return false;
        }
        var first=working.getFirst();
        long now=index.level.getGameTime();
        first.desk().demand(now,required==null?now:required.oldest(wanted));
        if(working.stream().allMatch(source->source.desk().workingKeeper()!=null)){
            return commit();
        }
        // A shared Keeper may have to make an intermediate at another catalogue first.
        if(working.size()>1&&first.desk().workingKeeper()!=null){
            var intermediate=new ItemKey(Patterns.output(first.leaf()));
            rootDesk=first.desk();
            if(plan(intermediate)&&working.size()==1&&working.getFirst().desk().workingKeeper()!=null)commit();
        }
        return false;
    }
    java.util.Map<ItemKey,ItemStack> products(){
        var all=new LinkedHashMap<ItemKey,ItemStack>();patterns.forEach((k,v)->all.put(k,Patterns.output(v.getFirst().leaf())));
        for(var station:index.magical)if(index.permits(station,Connections.CRAFT)){
            for(var out:station.products())all.putIfAbsent(new ItemKey(out),out);
            for(var job:station.pending(index))all.putIfAbsent(new ItemKey(job.target),job.target);
        }
        return all;
    }
    boolean magic(ItemKey key,java.util.UUID player){return index.magical.stream().anyMatch(s->index.permits(s,Connections.CRAFT)&&s.request(index,key.sample(),player));}
    boolean enqueue(ItemKey key){
        var choices=patterns.get(key);if(choices==null||choices.isEmpty())return magic(key,null);
        return preferred(choices).desk().enqueue(key,null,index);
    }
    boolean enqueue(ItemKey key,java.util.UUID player){
        var choices=patterns.get(key);if(choices==null||choices.isEmpty())return magic(key,player);
        return preferred(choices).desk().enqueue(key,player,index);
    }
    PatternSource preferred(List<PatternSource> choices) {
        return choices.stream().min(Comparator.comparingInt((PatternSource s)->{
            var d=s.desk();
            if(d.assignedKeeper()==null)return 2;
            return d.role()==6 && !d.machine.ready(index,s.leaf())?1:0;
        }).thenComparingInt(s->s.desk().queued()+(s.desk().machine.active()?1:0)).thenComparing(s->s.desk().getBlockPos())).orElseThrow();
    }
    private boolean plan(ItemKey wanted){
        if(!patterns.containsKey(wanted))return false;bays.clear();working.clear();consumed.clear();steps=0;
        for(var shelf:index.shelvesFor(Connections.CRAFT))for(int i=0;i<6;i++){var b=shelf.book(i);if(!b.isEmpty())bays.add(new Bay(shelf,i,b,b.copy()));}
        external=new AppendixCrafting(index);
        reserved=order==null?new HashMap<>():new HashMap<>(order.reserve.stock);
        return craft(wanted,new HashSet<>());
    }
    private boolean commit(){
        for(var b:bays)if(b.shelf.book(b.slot)!=b.before)return false;
        var workers=new LinkedHashMap<BookKeeper,BinderyEntity>();
        for(var source:working){
            var keeper=source.desk().workingKeeper();
            if(keeper==null || !keeper.canWrite(source.desk().world(),source.desk().getBlockPos()))return false;
            var previous=workers.put(keeper,source.desk());if(previous!=null&&previous!=source.desk())return false;
        }
        if(!external.commit())return false;
        var totals=new LinkedHashMap<ItemKey,Integer>();
        for(var ingredient:consumed)totals.merge(ingredient,1,Integer::sum);
        totals.forEach((key,count)->index.record("Consumed",key.sample(),count));
        for(var work:working){var out=Patterns.output(work.leaf());index.record("Crafted",out,out.getCount());}
        for(var b:bays)if(!ItemStack.matches(b.before,b.draft))b.shelf.replaceBook(b.slot,b.draft);
        if(order!=null){order.reserve.stock.clear();order.reserve.stock.putAll(reserved);}
        if(!external.refusedOutputs.isEmpty()){
            var source=working.getLast();var product=Patterns.output(source.leaf());
            var receipt=source.desk()==orderDesk&&new ItemKey(product).equals(orderKey)?order:null;
            source.desk().filing.begin(external.refusedOutputs,product,receipt,NetworkRoute.from(index,source.desk(),index.actor));
        }
        workers.forEach((keeper,desk)->keeper.writeAt(desk.world(),desk.getBlockPos()));
        for(var source:working)source.desk().demandThrough=Long.MIN_VALUE;
        return true;
    }
    boolean craft(ItemKey target,Set<ItemKey> path){
        if(++steps>128||path.size()>=16||!path.add(target))return false;
        try{var choices=patterns.get(target);if(choices==null)return false;
            for(var source:choices){if(source.desk().filing.active()||path.size()==1&&rootDesk!=null&&source.desk()!=rootDesk)continue;var leaf=source.leaf();if(ProcessPattern.is(leaf))continue;var t=Atlases.tag(leaf);var id=ResourceLocation.tryParse(t.getString("Recipe"));if(id==null)continue;
                var holder=index.level.getRecipeManager().byKey(id).orElse(null);var in=Patterns.input(leaf);
                if(holder==null||!(holder.value() instanceof CraftingRecipe rec)||in.isEmpty()||!rec.matches(in,index.level))continue;
                var out=rec.assemble(in,index.level.registryAccess());if(out.isEmpty()||!ItemStack.matches(out,Patterns.output(leaf))||!new ItemKey(out).equals(target))continue;
                var saved=bays.stream().map(b->b.draft.copy()).toList();var externalSaved=external.checkpoint();int prior=working.size(),priorConsumption=consumed.size();boolean ok=true;
                var heldBefore=new HashMap<>(reserved);boolean owns=path.size()==1&&target.equals(orderKey)&&usesReserve(source);
                var grid=new CraftingAlternatives(this,source,in,rec);
                for(int slot=0;slot<in.items().size();slot++){
                    var sample=in.items().get(slot);if(sample.isEmpty())continue;var key=new ItemKey(sample);
                    if(owns&&PatternReserve.debit(reserved,key,1)>0||take(key)||grid.choose(slot,this::take))continue;
                    if(!craft(key,path)||!take(key)){ok=false;break;}
                }
                if(ok){for(var left:rec.getRemainingItems(grid.input()))if(!left.isEmpty()&&!file(left)){ok=false;break;}}
                if(ok&&file(out)){working.add(source);return true;}
                consumed.subList(priorConsumption,consumed.size()).clear();
                reserved=heldBefore;working.subList(prior,working.size()).clear();external.restore(externalSaved);
                for(int i=0;i<bays.size();i++){var b=bays.get(i);bays.set(i,new Bay(b.shelf,b.slot,b.before,saved.get(i)));}
            }return false;
        }finally{path.remove(target);}
    }
    private long remaining(ItemKey key){
        long count=external.draftCount(key);
        for(var bay:bays){var row=StorageVolume.inscription(bay.draft);
            if(row!=null&&row.item().equals(key)){if(bay.draft.getItem() instanceof EndlessItemVolume&&Volumes.endless())return Long.MAX_VALUE;count+=row.count();}
            if(Atlases.multi(bay.draft))for(var r:Atlases.pages(bay.draft))if(r.item().equals(key))count+=r.count();
        }return count;
    }
    boolean take(ItemKey key){
        int floor=index.floor(key);
        if(floor>0&&remaining(key)<=floor||!takeFromDraft(key))return false;
        if(!index.localRegisters.isEmpty())consumed.add(key);
        return true;
    }
    private boolean takeFromDraft(ItemKey key){for(var b:bays){if(Atlases.multi(b.draft)){if(!Atlases.take(b.draft,key,1,false).isEmpty())return true;}
            else{var bound=StorageVolume.inscription(b.draft);if(bound!=null&&bound.item().equals(key)&&!StorageVolume.extract(b.draft,1,false).isEmpty())return true;}}return external.take(key);}
    boolean file(ItemStack stack) {
        int left=stack.getCount();
        for(int priority=3;priority>=-2;priority--) for(int pass=0;pass<2;pass++) for(var b:bays) {
            if(IndexingBookmark.routingRank(b.draft)!=priority)continue;
            if(b.draft.getItem() instanceof CompactionVolume) {
                if(pass==0)left-=CompactionVolume.insert(b.draft,stack,left,false,index.level);
            } else if(Atlases.multi(b.draft)) {
                if(pass==0)left-=Atlases.insert(b.draft,stack,left,false);
            } else if((StorageVolume.inscription(b.draft)==null)==(pass==1)) left-=StorageVolume.insert(b.draft,stack,left,false);
            if(left==0)return true;
        }
        return external.file(stack,left)==left;
    }
}
