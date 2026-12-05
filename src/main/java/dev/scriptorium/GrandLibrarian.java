package dev.scriptorium;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.*;
import net.minecraft.world.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

final class GrandLibrarian extends PathfinderMob {
    private static final EntityDataAccessor<ItemStack> SHOWING=SynchedEntityData.defineId(GrandLibrarian.class,EntityDataSerializers.ITEM_STACK);
    UUID custodian;
    GlobalPos home;
    boolean supervise;
    ItemStack title=ItemStack.EMPTY;
    int desired=1;
    long nextVisit;
    private int poseTicks;
    private LibraryIndex index;

    GrandLibrarian(EntityType<? extends PathfinderMob> type,Level level){super(type,level);setPersistenceRequired();}
    static AttributeSupplier.Builder attributes(){return createMobAttributes().add(Attributes.MAX_HEALTH,110).add(Attributes.ARMOR,12).add(Attributes.KNOCKBACK_RESISTANCE,1).add(Attributes.MOVEMENT_SPEED,.20);}
    protected void defineSynchedData(SynchedEntityData.Builder b){super.defineSynchedData(b);b.define(SHOWING,ItemStack.EMPTY);}
    protected void registerGoals(){goalSelector.addGoal(1,new FloatGoal(this));goalSelector.addGoal(5,new LookAtPlayerGoal(this,Player.class,9));goalSelector.addGoal(6,new RandomLookAroundGoal(this));}
    @Override public boolean removeWhenFarAway(double distance){return false;}
    @Override protected SoundEvent getHurtSound(DamageSource source){return SoundEvents.IRON_GOLEM_HURT;}
    @Override protected SoundEvent getDeathSound(){return SoundEvents.IRON_GOLEM_DEATH;}
    @Override protected void playStepSound(BlockPos p,net.minecraft.world.level.block.state.BlockState s){playSound(SoundEvents.IRON_GOLEM_STEP,.55f,.75f);}
    void bind(Player p,BlockPos at){releaseIndex();custodian=p.getUUID();home=GlobalPos.of(p.level().dimension(),at.immutable());nextVisit=p.level().getGameTime()+1500+random.nextInt(1200);}
    boolean controlled(Player p){return isAlive()&&!p.isSpectator()&&p.getUUID().equals(custodian)&&p.level()==level()&&p.distanceToSqr(this)<=64;}
    void releaseIndex(){if(index!=null){index.close();index=null;}}
    @Override public void onRemovedFromLevel(){releaseIndex();super.onRemovedFromLevel();}
    LibraryIndex library(){
        if(!(level() instanceof ServerLevel l)||home==null||custodian==null||home.dimension()!=l.dimension()||home.pos().distToCenterSqr(position())>48*48||!l.hasChunkAt(home.pos())||!(l.getBlockState(home.pos()).getBlock() instanceof CatalogueLectern)){releaseIndex();return null;}
        if(index==null)index=new LibraryIndex(l,home.pos()).identity(custodian,false);index.refresh();return index;
    }
    @Override public InteractionResult mobInteract(Player p,InteractionHand hand){
        var held=p.getItemInHand(hand);
        if(!p.getUUID().equals(custodian))return super.mobInteract(p,hand);
        if(held.is(FamiliarRecovery.WAND.get()))return InteractionResult.PASS;
        if(!(level() instanceof ServerLevel l))return InteractionResult.SUCCESS;
        if(!controlled(p)||!l.mayInteract(p,blockPosition()))return InteractionResult.FAIL;
        if(held.is(NewContent.MARK.get())){
            var tag=Atlases.tag(held);var pos=BlockPos.of(tag.getLong("Desk"));
            if(Bookmarker.mode(held)==4&&tag.hasUUID("SelectedKeeper")){
                var lib=library();
                if(lib!=null&&p.mayBuild()&&lib.allows(Connections.EDIT)&&l.getEntity(tag.getUUID("SelectedKeeper")) instanceof BookKeeper keeper
                    &&keeper.distanceToSqr(this)<=32*32&&l.mayInteract(p,keeper.blockPosition())&&keeper.joinLibrary(p)){
                    Atlases.edit(held,t->t.remove("SelectedKeeper"));p.displayClientMessage(LibrarianChapter.tr("enrolled"),true);
                }else p.displayClientMessage(LibrarianChapter.tr("recruit_failed"),true);
                return InteractionResult.CONSUME;
            }
            if(tag.contains("Desk")&&l.dimension().location().toString().equals(tag.getString("Dimension"))&&pos.distToCenterSqr(position())<=32*32&&l.hasChunkAt(pos)&&l.getBlockState(pos).getBlock() instanceof CatalogueLectern&&Connections.allowed(l,pos,p,Connections.EDIT)){
                bind(p,pos);p.displayClientMessage(LibrarianChapter.tr("signed"),true);
            }else p.displayClientMessage(LibrarianChapter.tr("need_lectern"),true);
            return InteractionResult.CONSUME;
        }
        var lib=library();
        if(!p.isShiftKeyDown()&&held.getItem() instanceof StorageVolume&&StorageVolume.inscription(held)==null){
            if(lib!=null&&mountBlank(lib,held))p.displayClientMessage(LibrarianChapter.tr("shelved"),true);
            else p.displayClientMessage(LibrarianChapter.tr("no_bay"),true);
            return InteractionResult.CONSUME;
        }
        if(p.isShiftKeyDown()&&!held.isEmpty()){
            if(lib==null||!lib.allows(Connections.EDIT)||!StorageVolume.canFile(held))return InteractionResult.FAIL;
            title=held.copyWithCount(1);desired=held.getCount();p.displayClientMessage(LibrarianChapter.tr("target",desired,title.getHoverName()),true);return InteractionResult.CONSUME;
        }
        if(held.isEmpty()&&poseTicks>0&&!p.isShiftKeyDown()){
            p.displayClientMessage(LibrarianChapter.tr("share",showing().getHoverName()),true);endVisit();return InteractionResult.CONSUME;
        }
        p.openMenu(new SimpleMenuProvider((id,inv,who)->new LibrarianMenu(id,inv,this),getDisplayName()));return InteractionResult.CONSUME;
    }

    record Report(int shelves,int blankBooks,int emptyBays,int catalogues,int backlog,int missing,int idle,long stock){}
    List<BinderyEntity> desks(LibraryIndex lib){
        return lib.automation().stream().filter(d->d.catalogue()&&d.formedDesk()&&!lib.isBranch(d)).sorted(Comparator.comparing(BinderyEntity::getBlockPos)).toList();
    }
    List<BookKeeper> staff(ServerLevel l){
        if(home==null)return List.of();
        return l.getEntitiesOfClass(BookKeeper.class,new AABB(home.pos()).inflate(32),k->k.isAlive()&&custodian.equals(k.owner()));
    }
    Report report(LibraryIndex lib){
        int empty=0,blank=0,missing=0,jobs=0;var desks=desks(lib);
        for(var shelf:lib.connectedShelves())for(int i=0;i<ShelfEntity.SLOTS;i++){
            var book=shelf.book(i);if(book.isEmpty())empty++;else if(blank(book))blank++;
        }
        for(var d:desks){jobs+=d.queued();if(d.machine.active()||d.filing.active())jobs++;if(d.assignedKeeper()==null)missing++;}
        var l=(ServerLevel)level();int idle=(int)staff(l).stream().filter(k->!k.onDuty(l)).count();
        return new Report(lib.shelfCount(),blank,empty,desks.size(),jobs,missing,idle,title.isEmpty()?0:lib.count(new ItemKey(title)));
    }
    private static boolean blank(ItemStack book){return book.getItem() instanceof StorageVolume&&!(book.getItem() instanceof EndlessItemVolume)&&StorageVolume.inscription(book)==null;}
    boolean mountBlank(LibraryIndex lib,ItemStack held){
        if(!blank(held)||!lib.allows(Connections.EDIT|Connections.DEPOSIT))return false;
        for(var s:lib.shelvesFor(Connections.EDIT|Connections.DEPOSIT))for(int i=0;i<ShelfEntity.SLOTS;i++)
            if(s.book(i).isEmpty()){s.mount(i,held.split(1));return true;}
        return false;
    }
    boolean assignVolume(LibraryIndex lib){
        if(!StorageVolume.canFile(title)||!lib.allows(Connections.EDIT|Connections.DEPOSIT))return false;
        var shelves=lib.shelvesFor(Connections.EDIT|Connections.DEPOSIT);var key=new ItemKey(title);
        for(var shelf:shelves)for(int i=0;i<ShelfEntity.SLOTS;i++){
            var entry=StorageVolume.inscription(shelf.book(i));if(entry!=null&&entry.item().equals(key)&&shelf.insert(i,title,1,true)>0)return false;
        }
        for(var shelf:shelves)for(int i=0;i<ShelfEntity.SLOTS;i++){
            var book=shelf.book(i);if(blank(book)&&shelf.insert(i,title,1,true)>0){
                book.set(Scriptorium.INSCRIPTION.get(),new Inscription(key,0));shelf.contentsChanged();return true;
            }
        }
        return supplyBlank(lib,true);
    }
    boolean supplyBlank(LibraryIndex lib,boolean reserve){
        if(!lib.allows(Connections.EDIT|Connections.DEPOSIT|Connections.WITHDRAW))return false;
        for(var s:lib.shelvesFor(Connections.EDIT|Connections.DEPOSIT))for(int i=0;i<ShelfEntity.SLOTS;i++)if(s.book(i).isEmpty()){
            var book=lib.withdraw(new ItemKey(new ItemStack(Scriptorium.VOLUME.get())),1);
            if(book.isEmpty())return false;
            if(reserve)book.set(Scriptorium.INSCRIPTION.get(),new Inscription(new ItemKey(title),0));
            s.mount(i,book);return true;
        }
        return false;
    }
    boolean dispatch(LibraryIndex lib,Player owner){
        if(owner==null||!custodian.equals(owner.getUUID())||!lib.allows(Connections.EDIT))return false;
        var l=(ServerLevel)level();var desks=desks(lib);var workers=staff(l);Map<UUID,Integer> assignments=new HashMap<>();
        for(var d:desks)if(d.keeper!=null)assignments.merge(d.keeper,1,Integer::sum);
        var ordered=new ArrayList<>(desks);ordered.sort(Comparator.comparingInt((BinderyEntity d)->-d.queued()));
        for(var d:ordered){
            if(!lib.permits(d,Connections.EDIT)||d.machine.active()||d.filing.active())continue;
            if(d.keeper!=null&&(assignments.getOrDefault(d.keeper,0)<2||d.queued()==0||d.assignedKeeper()==null))continue;
            var candidate=workers.stream().filter(k->!k.getUUID().equals(d.keeper)&&!k.onDuty(l)&&k.distanceToSqr(d.getBlockPos().getCenter())<=32*32)
                .filter(k->d.keeper==null||assignments.getOrDefault(k.getUUID(),0)==0)
                .min(Comparator.comparingInt((BookKeeper k)->assignments.getOrDefault(k.getUUID(),0)).thenComparingDouble(k->k.distanceToSqr(d.getBlockPos().getCenter())));
            if(candidate.isPresent()&&candidate.get().assign(l,d,owner))return true;
        }
        return false;
    }
    boolean replenish(LibraryIndex lib,boolean manual){
        if(title.isEmpty()||!lib.allows(Connections.CRAFT))return false;
        var key=new ItemKey(title);if(lib.count(key)>=desired)return false;
        for(var d:lib.automation()){
            if(d.batches(key).stream().anyMatch(b->lib.sameDestination(b.route,d))||
                d.machine.active()&&lib.sameDestination(d.machine.route,d)&&key.equals(new ItemKey(d.machine.product()))||
                d.filing.active()&&lib.sameDestination(d.filing.route,d)&&key.equals(new ItemKey(d.filing.product)))return false;
        }
        for(var station:lib.magical)for(var job:station.jobs){
            if(!job.external&&lib.localNodes.contains(job.origin)&&ItemStack.isSameItemSameComponents(job.target,title))return false;
        }
        var craft=new LibraryCrafting(lib);var sources=craft.patterns.get(key);
        if(sources!=null&&!sources.isEmpty())return craft.preferred(sources).desk().enqueue(key,custodian,lib);
        for(var station:lib.magical)if((manual||!station.retryRequired)&&lib.permits(station,Connections.CRAFT)&&station.request(lib,title,custodian))return true;
        return false;
    }
    ItemStack showing(){return entityData.get(SHOWING);}
    private void endVisit(){poseTicks=0;entityData.set(SHOWING,ItemStack.EMPTY);}
    boolean present(LibraryIndex lib,Player p){
        if(!controlled(p)||!hasLineOfSight(p)||distanceToSqr(p)>16)return false;
        ItemStack chosen=ItemStack.EMPTY;int n=0;
        for(var shelf:lib.connectedShelves())for(int i=0;i<ShelfEntity.SLOTS;i++){
            var actual=shelf.book(i);if(!actual.isEmpty()&&random.nextInt(++n)==0)chosen=actual;
        }
        if(chosen.isEmpty())return false;
        // The social pose needs only the cover. The server keeps the actual volume and its contents on the shelf.
        var cover=new ItemStack(chosen.getItem());cover.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,chosen.getHoverName());
        if(chosen.hasFoil())cover.set(net.minecraft.core.component.DataComponents.ENCHANTMENT_GLINT_OVERRIDE,true);
        entityData.set(SHOWING,cover);poseTicks=80;
        getNavigation().stop();getLookControl().setLookAt(p,35,25);playSound(SoundEvents.BOOK_PAGE_TURN,.65f,.75f);return true;
    }
    @Override public void tick(){
        super.tick();if(!(level() instanceof ServerLevel l)||custodian==null||home==null)return;
        if(poseTicks>0){if(--poseTicks==0)endVisit();return;}
        if(tickCount%20!=0)return;
        var lib=library();if(lib==null)return;
        var owner=l.getPlayerByUUID(custodian);
        if(supervise&&tickCount%100==0&&lib.allows(Connections.EDIT)){
            if(!title.isEmpty()&&lib.count(new ItemKey(title))<desired){assignVolume(lib);replenish(lib,false);}
            dispatch(lib,owner);
        }
        long now=l.getGameTime();if(now<nextVisit)return;
        if(owner!=null&&owner.isAlive()&&!owner.isSpectator()&&owner.distanceToSqr(this)<=16*16&&owner.distanceToSqr(home.pos().getCenter())<=28*28){
            if(present(lib,owner)){nextVisit=now+1800+random.nextInt(1800);return;}
            if(distanceToSqr(owner)>16&&getNavigation().moveTo(owner,.75)){nextVisit=now+40;return;}
        }
        nextVisit=now+400;
    }
    public void addAdditionalSaveData(CompoundTag t){
        super.addAdditionalSaveData(t);if(custodian!=null)t.putUUID("Custodian",custodian);
        if(home!=null)t.put("Library",BranchData.point(home));if(!title.isEmpty())t.put("Title",title.save(registryAccess()));
        t.putBoolean("Supervise",supervise);t.putInt("Desired",desired);t.putLong("NextVisit",nextVisit);
    }
    public void readAdditionalSaveData(CompoundTag t){
        super.readAdditionalSaveData(t);releaseIndex();custodian=t.hasUUID("Custodian")?t.getUUID("Custodian"):null;
        home=BranchData.point(t.getCompound("Library"));title=ItemStack.parseOptional(registryAccess(),t.getCompound("Title"));
        supervise=t.getBoolean("Supervise");desired=Math.clamp(t.getInt("Desired"),1,65536);nextVisit=t.getLong("NextVisit");
    }
}
