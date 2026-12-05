package dev.scriptorium;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.component.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.*;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.enchantment.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;

final class ArcaneStation extends BlockEntity {
    final Set<String> learned=new TreeSet<>();
    final List<ItemStack> leaves=new ArrayList<>(),returns=new ArrayList<>();
    final List<Job> jobs=new ArrayList<>();UUID scribe;String status="Ready";boolean retryRequired;
    final List<ItemStack> displayItems = new ArrayList<>(4);
    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        var tag = new CompoundTag();
        var display = new ListTag();
        for (var job : jobs) {
            if (!job.done && !job.item.isEmpty()) display.add(new ItemStack(job.item.getItem()).save(registries));
        }
        tag.put("Display", display);
        return tag;
    }
    @Override
    public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider registries) {
        displayItems.clear();
        for (var raw : tag.getList("Display", Tag.TAG_COMPOUND)) ItemStack.parse(registries, raw).ifPresent(displayItems::add);
    }
    @Override
    public net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }
    private void updateDisplay() {
        setChanged();
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 2);
    }
    static final class Job {
        ItemStack item,target;GlobalPos origin;UUID actor;boolean wireless,external,done,success;int ticks;
        Job(ItemStack item,ItemStack target){this.item=item.copyWithCount(1);this.target=target.copyWithCount(1);}
    }
    ArcaneStation(BlockPos p,BlockState s){super(Arcana.STATIONS.get(),p,s);}
    @Override public void onLoad(){
        super.onLoad();
        if(level instanceof ServerLevel server)ScribeAssignments.get(server).release(this,server);
    }
    boolean press(){return getBlockState().getBlock() instanceof GnosisPress;}
    boolean formed(){for(var d:Direction.Plane.HORIZONTAL){var part=worldPosition.relative(d);if(!level.hasChunkAt(part))return false;var s=level.getBlockState(part);if(!(s.is(Arcana.PLINTH.get())||s.is(Arcana.BATCH.get())||s.is(Arcana.HARMONY.get())||s.is(Arcana.CURSES.get())))return false;}return true;}
    boolean has(net.minecraft.world.level.block.Block part){if(!formed())return false;for(var d:Direction.Plane.HORIZONTAL)if(level.getBlockState(worldPosition.relative(d)).is(part))return true;return false;}
    void teach(Player p,ItemStack book){
        var entries=EnchantmentHelper.getEnchantmentsForCrafting(book);if(entries.isEmpty())return;
        int prior=learned.size();for(var e:entries.keySet())learned.add(e.getRegisteredName());
        if(learned.size()==prior){int refund=0;for(var e:entries.entrySet())refund+=Arcana.cost(Math.clamp(e.getIntValue(),1,10))/2;
            p.giveExperiencePoints(refund);AtlasResearch.message(p,"Known inscription recovered "+refund+" XP.");}
        else AtlasResearch.message(p,"The Enchanter learned "+(learned.size()-prior)+" enchantment(s).");
        book.shrink(1);setChanged();LibraryIndex.nodeChanged(level,worldPosition);
    }
    boolean install(ItemStack leaf){if(!ArcanePattern.is(leaf)||leaves.size()>=12||press())return false;leaves.add(leaf.split(1));setChanged();return true;}
    List<Job> pending(LibraryIndex index) {
        return jobs.stream().filter(job -> !job.done && !job.external && index.localNodes.contains(job.origin)).toList();
    }

    boolean cancelOrder(LibraryIndex index, ItemKey product, Player player) {
        if (!index.permits(this, Connections.CRAFT)) return false;
        boolean mayManage = index.permits(this, Connections.EDIT);
        for (var job : pending(index)) {
            if (product.equals(new ItemKey(job.target)) && (mayManage || player.getUUID().equals(job.actor))) {
                job.done = true;
                job.success = false;
                report(job, "Order canceled. Returning the reserved ingredient.");
                updateDisplay();
                return true;
            }
        }
        return false;
    }

    boolean needsWorker(){return jobs.stream().anyMatch(j->!j.done);}
    List<ItemStack> products(){
        if(scribe==null)return List.of();
        if(press())return List.of(new ItemStack(NewContent.GNOSIS.get()));if(!formed())return List.of();
        return leaves.stream().map(ArcanePattern::output).filter(x->!x.isEmpty()).toList();
    }
    ItemStack ingredient(ItemStack target){
        if(press())return target.is(NewContent.GNOSIS.get())?new ItemStack(Items.GOLD_INGOT):ItemStack.EMPTY;
        for(var leaf:leaves)if(ItemStack.isSameItemSameComponents(ArcanePattern.output(leaf),target))return ArcanePattern.input(leaf);
        return ItemStack.EMPTY;
    }
    boolean room(){return jobs.size()+returns.size()< (has(Arcana.BATCH.get())?4:1);}
    boolean request(LibraryIndex source,ItemStack target,UUID buyer){
        if(buyer==null&&retryRequired||!room()||scribe==null||!source.permits(this,Connections.CRAFT)||!press()&&!formed())return false;
        var sample=ingredient(target);if(sample.isEmpty()||!press()&&ArcanePattern.price(this,sample,target)==null)return false;
        try(var lib=new LibraryIndex(source.level,source.origin).identity(buyer,source.remoteAccess)){
            lib.production=true;lib.refresh();if(!lib.permits(this,Connections.CRAFT))return false;
            var taken=lib.withdraw(new ItemKey(sample),1);if(taken.isEmpty())return false;
            if(buyer!=null)retryRequired=false;var j=new Job(taken,target);j.origin=Connections.point(lib.level,lib.origin);j.actor=buyer;j.wireless=lib.remoteAccess;jobs.add(j);lib.record("Ordered",target,1);updateDisplay();return true;
        }
    }
    final IItemHandler port=new IItemHandler(){
        public int getSlots(){return 2;}
        public int getSlotLimit(int slot){return slot==0?1:64;}
        public ItemStack getStackInSlot(int slot){return slot==1&&!returns.isEmpty()?returns.getFirst().copy():ItemStack.EMPTY;}
        public boolean isItemValid(int slot,ItemStack s){return slot==0&&products().stream().anyMatch(t->ItemStack.isSameItemSameComponents(s,ingredient(t)));}
        public ItemStack insertItem(int slot,ItemStack s,boolean sim){
            if(slot!=0||retryRequired||s.isEmpty()||!room()||!(level instanceof ServerLevel l)||(Connections.localRights(l,worldPosition,null)&Connections.CRAFT)==0)return s;
            for(var out:products())if(ItemStack.isSameItemSameComponents(s,ingredient(out))&&(press()||ArcanePattern.price(ArcaneStation.this,s,out)!=null)){
                if(!sim){var j=new Job(s,out);j.origin=Connections.point(l,worldPosition);j.external=true;jobs.add(j);updateDisplay();}
                return s.copyWithCount(s.getCount()-1);
            }return s;
        }
        public ItemStack extractItem(int slot,int n,boolean sim){
            if(slot!=1||n<=0||returns.isEmpty()||!(level instanceof ServerLevel l)||(Connections.localRights(l,worldPosition,null)&Connections.WITHDRAW)==0)return ItemStack.EMPTY;
            var result=returns.getFirst().copy();if(!sim){returns.removeFirst();setChanged();}return result;
        }
    };
    void report(Job j,String msg){status=msg;var l=(ServerLevel)level;if(j.actor!=null){var p=l.getServer().getPlayerList().getPlayer(j.actor);if(p!=null)AtlasResearch.message(p,msg);}setChanged();}
    void cancel(Job j,String why){retryRequired=true;j.done=true;j.success=false;report(j,why);}
    void work(LibraryIndex lib,Job j){
        ArcanePattern.Price cost=press()?new ArcanePattern.Price((int)ResourceVolume.pointsAtLevel(LibraryConfig.value(LibraryConfig.GNOSIS)),0,false):
            (formed()?ArcanePattern.price(this,j.item,j.target):null);
        if(cost==null){cancel(j,"Magical pattern unavailable. Input returned.");return;}
        var banks=new ArchiveCollection(lib);
        if(banks.experience<cost.xp()){cancel(j,"Insufficient library XP. Input returned. Retry the order after replenishing XP.");return;}
        var reagent=new ItemKey(new ItemStack(NewContent.GNOSIS.get()));
        if(cost.gnosis()>0){
            if(lib.available(reagent,Connections.CRAFT)<cost.gnosis()){cancel(j,"Missing Gnosis. Input returned.");return;}
            var paid=lib.withdraw(reagent,cost.gnosis());if(paid.getCount()!=cost.gnosis()){
                paid.shrink(lib.fileRetained(paid));if(!paid.isEmpty())Containers.dropItemStack(level,worldPosition.getX()+.5,worldPosition.getY()+1,worldPosition.getZ()+.5,paid);
                cancel(j,"Missing Gnosis. Input returned.");return;}
        }
        banks.debit(cost.xp());j.done=true;j.item=j.target.copy();j.success=true;
        if(cost.fragile()){if(level.random.nextInt(10)!=0){j.item=ItemStack.EMPTY;j.success=false;report(j,"The pages dissolved under the magical energy.");}
            else reinforce(j.item);}
        setChanged();
    }
    static void reinforce(ItemStack stack){Atlases.edit(stack,t->t.putBoolean("ReinforcedEnchantment",true));stack.set(net.minecraft.core.component.DataComponents.ITEM_NAME,net.minecraft.network.chat.Component.literal("Reinforced Enchanted Book"));}
    void tick(ServerLevel l){
        if(jobs.isEmpty())return;
        var worker=scribe!=null&&l.getEntity(scribe) instanceof ArcaneScribe s?s:null;
        boolean working=worker!=null&&worldPosition.equals(worker.serving)&&worldPosition.distToCenterSqr(worker.position())<=6.25;
        for(var it=jobs.iterator();it.hasNext();){var j=it.next();
            if(!j.done&&!working)continue;
            var world=l.getServer().getLevel(j.origin.dimension());if(world==null||!world.hasChunkAt(j.origin.pos()))continue;
            if(!j.done && ++j.ticks < (worker.happy()?48:60)){
                if(j.ticks%15==0){l.sendParticles(ParticleTypes.ENCHANT,worldPosition.getX()+.5,worldPosition.getY()+1,worldPosition.getZ()+.5,8,.32,.25,.32,.6);
                    if(!press())try(var fx=new LibraryIndex(l,worldPosition).identity(j.actor,false)){fx.refresh();new ArchiveCollection(fx).glyphs(fx,worldPosition);}}
                setChanged();continue;}
            try(var lib=new LibraryIndex(world,j.origin.pos()).identity(j.actor,j.wireless)){
                lib.production=true;lib.refresh();
                if(!lib.permits(this,Connections.CRAFT)){
                    if(!j.done)cancel(j,"Magical route closed. Collect the input from the station.");
                    if(!j.item.isEmpty())returns.add(j.item);it.remove();updateDisplay();continue;
                }
                if(!j.done){work(lib,j);updateDisplay();}
                if(!j.item.isEmpty()){
                    if(j.external)returns.add(j.item.copy());
                    else{
                        j.item.shrink(lib.fileRetained(j.item));
                        if(!j.item.isEmpty()&&j.success){setChanged();continue;}
                        if(!j.item.isEmpty())j.item.shrink(ScholarComfort.storeRecovery(lib,j.item));
                        if(!j.item.isEmpty())returns.add(j.item.copy());
                    }
                }
                if(j.success&&j.actor!=null){var notices=OrderNotices.get(l);var b=new OrderNotices.Batch(l.getGameTime());notices.watch(OrderNotices.forPlayer(j.actor,j.target),b);notices.finish(b,1);}
                it.remove();setChanged();
            }
        }
    }
    void drop(){for(var leaf:leaves)drop(leaf);for(var item:returns)drop(item);for(var j:jobs)drop(j.item);leaves.clear();returns.clear();jobs.clear();}
    private void drop(ItemStack item){if(!item.isEmpty())Containers.dropItemStack(level,worldPosition.getX()+.5,worldPosition.getY()+.8,worldPosition.getZ()+.5,item);}
    CompoundTag knowledge(){var t=new CompoundTag();var list=new ListTag();for(var s:learned)list.add(StringTag.valueOf(s));t.put("Learned",list);return t;}
    void readKnowledge(CompoundTag t){learned.clear();var list=t.getList("Learned",Tag.TAG_STRING);for(int i=0;i<list.size();i++)learned.add(list.getString(i));}
    protected void collectImplicitComponents(DataComponentMap.Builder b){super.collectImplicitComponents(b);if(!learned.isEmpty())b.set(Arcana.MEMORY.get(),CustomData.of(knowledge()));}
    protected void applyImplicitComponents(DataComponentInput i){super.applyImplicitComponents(i);var v=i.get(Arcana.MEMORY.get());if(v!=null)readKnowledge(v.copyTag());}
    protected void saveAdditional(CompoundTag t,HolderLookup.Provider r){
        super.saveAdditional(t,r);t.merge(knowledge());t.putString("Status",status);t.putBoolean("RetryRequired",retryRequired);if(scribe!=null)t.putUUID("Scribe",scribe);
        var a=new ListTag();for(var s:leaves)a.add(s.save(r));t.put("Leaves",a);var b=new ListTag();for(var s:returns)b.add(s.save(r));t.put("Returns",b);
        var list=new ListTag();for(var j:jobs){var c=BranchData.point(j.origin);if(j.actor!=null)c.putUUID("Actor",j.actor);c.putBoolean("Wireless",j.wireless);c.putBoolean("External",j.external);c.putBoolean("Done",j.done);c.putBoolean("Success",j.success);c.putInt("Ticks",j.ticks);
            if(!j.item.isEmpty())c.put("Item",j.item.save(r));c.put("Target",j.target.save(r));list.add(c);}t.put("SpellJobs",list);
    }
    protected void loadAdditional(CompoundTag t,HolderLookup.Provider r){
        super.loadAdditional(t,r);readKnowledge(t);status=t.getString("Status");retryRequired=t.getBoolean("RetryRequired");scribe=t.hasUUID("Scribe")?t.getUUID("Scribe"):null;
        leaves.clear();returns.clear();jobs.clear();for(var raw:t.getList("Leaves",10))ItemStack.parse(r,raw).ifPresent(leaves::add);for(var raw:t.getList("Returns",10))ItemStack.parse(r,raw).ifPresent(returns::add);
        for(var raw:t.getList("SpellJobs",10)){var c=(CompoundTag)raw;var origin=BranchData.point(c);var target=ItemStack.parseOptional(r,c.getCompound("Target"));if(origin==null||target.isEmpty())continue;
            var j=new Job(ItemStack.parseOptional(r,c.getCompound("Item")),target);j.origin=origin;j.actor=c.hasUUID("Actor")?c.getUUID("Actor"):null;j.wireless=c.getBoolean("Wireless");j.external=c.getBoolean("External");j.done=c.getBoolean("Done");j.success=c.getBoolean("Success");j.ticks=c.getInt("Ticks");jobs.add(j);}
    }
}
