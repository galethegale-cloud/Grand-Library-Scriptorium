package dev.scriptorium;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.*;
final class BookWorm extends TamableAnimal implements FamiliarWorker {
    private static final net.minecraft.network.syncher.EntityDataAccessor<Integer> CARE=net.minecraft.network.syncher.SynchedEntityData.defineId(BookWorm.class,net.minecraft.network.syncher.EntityDataSerializers.INT);
    private static final net.minecraft.network.syncher.EntityDataAccessor<Integer> RUNES=net.minecraft.network.syncher.SynchedEntityData.defineId(BookWorm.class,net.minecraft.network.syncher.EntityDataSerializers.INT);
    public int runeBits(){return entityData.get(RUNES);}
    public void runeBits(int bits){entityData.set(RUNES,bits);}
    final FamiliarCare care=new FamiliarCare(this);
    final FamiliarRunes runes=new FamiliarRunes(this);
    public FamiliarCare care(){return care;}
    public FamiliarRunes runes(){return runes;}
    public java.util.UUID familiarOwner(){return getOwnerUUID();}
    public int careFlags(){return entityData.get(CARE);}
    public void careFlags(int flags){entityData.set(CARE,flags);}
    protected void defineSynchedData(net.minecraft.network.syncher.SynchedEntityData.Builder b){super.defineSynchedData(b);b.define(CARE,0);b.define(RUNES,0);}
    public void tick(){super.tick();if(level() instanceof ServerLevel server)care.clock(server);}

    final CourierTraining courier=new CourierTraining(this);
    String routeDimension="";BlockPos source,dest;Direction sourceSide=Direction.UP,destSide=Direction.UP;
    final ArrayList<ItemKey> filters=new ArrayList<>();ItemStack cargo=ItemStack.EMPTY;
    BookWorm(EntityType<? extends TamableAnimal> type,Level level){super(type,level);setPersistenceRequired();}
    static AttributeSupplier.Builder attributes(){return createMobAttributes().add(Attributes.MAX_HEALTH,12).add(Attributes.MOVEMENT_SPEED,.29).add(Attributes.SCALE,1.25);}
    protected void registerGoals(){goalSelector.addGoal(0,new FloatGoal(this));goalSelector.addGoal(7,new LookAtPlayerGoal(this,Player.class,5));}
    void bellRecall(ServerLevel level,BlockPos station){
        if(isOrderedToSit())setOrderedToSit(false);care.bell(level);var path=WorkerPath.approach(this,station);if(path!=null)getNavigation().moveTo(path,1.0);
    }
    public boolean isFood(ItemStack stack){return false;}
    public AgeableMob getBreedOffspring(ServerLevel l,AgeableMob parent){return null;}
    public boolean removeWhenFarAway(double d){return false;}
    public InteractionResult mobInteract(Player p,InteractionHand hand){
        var held=p.getItemInHand(hand);
        var learned=runes.book(p,hand);if(learned!=InteractionResult.PASS)return learned;
        if(isTame()&&p.getUUID().equals(getOwnerUUID())){
            if(hand==InteractionHand.MAIN_HAND&&p.isShiftKeyDown()&&held.isEmpty()&&!p.getOffhandItem().isEmpty()&&runes.rank(FamiliarRunes.Rune.CONSERVATION)>0){
                if(!level().isClientSide())courier.reserve(p,p.getOffhandItem());return InteractionResult.sidedSuccess(level().isClientSide());
            }
            if(held.is(NewContent.GNOSIS.get())&&p.isShiftKeyDown()){if(!level().isClientSide())care.status(p);return InteractionResult.sidedSuccess(level().isClientSide());}
            if(!held.isEmpty() && p.isShiftKeyDown()&&!held.is(NewContent.MARK.get())&&runes.rank(FamiliarRunes.Rune.CONSERVATION)>0){
                if(!level().isClientSide())courier.reserve(p,held);return InteractionResult.sidedSuccess(level().isClientSide());
            }
            if(held.isEmpty()&&!p.isShiftKeyDown()&&pose()==FamiliarCare.ASKING){if(level() instanceof ServerLevel l)care.scritch(l,p);return InteractionResult.sidedSuccess(level().isClientSide());}
        }
        if(!isTame()&&held.is(NewContent.GNOSIS.get())){
            if(!level().isClientSide()){tame(p);held.consume(1,p);level().broadcastEntityEvent(this,(byte)7);}return InteractionResult.sidedSuccess(level().isClientSide());}
        if(held.is(NewContent.MARK.get())){
            if(level() instanceof ServerLevel server){
                if(!isTame())AtlasResearch.message(p,"Tame this Bookworm with Gnosis first.");
                else if(!p.getUUID().equals(getOwnerUUID()))AtlasResearch.message(p,"Only this Bookworm's owner may set its route.");
                else{
                    int mode=Bookmarker.mode(held);var t=Atlases.tag(held);var sample=p.getOffhandItem();
                    if(mode==3||mode==0&&!sample.isEmpty()&&hand==InteractionHand.MAIN_HAND){
                        if(sample.isEmpty()||sample.is(NewContent.MARK.get()))AtlasResearch.message(p,"Hold the filter sample in your offhand.");
                        else if(mode==3 && p.isShiftKeyDown() && runes.rank(FamiliarRunes.Rune.DISCERNMENT)>0)courier.rule(p,sample);
                        else {var key=new ItemKey(sample);if(filters.remove(key)){courier.rules.remove(key);AtlasResearch.message(p,"Item removed from whitelist.");}
                            else if(filters.size()<32){filters.add(key);AtlasResearch.message(p,"Item added to whitelist.");}else AtlasResearch.message(p,"All 32 filter entries are filled.");}
                    }else if(mode==1||mode==2||mode==0&&t.contains("Route")){
                        if(t.contains("Route")&&t.getString("RouteDim").equals(server.dimension().location().toString())&&(mode==0||!t.contains("RouteMode")||mode==t.getInt("RouteMode"))){
                            var pos=BlockPos.of(t.getLong("Route"));var side=Direction.from3DDataValue(t.getInt("Side"));
                            route(server,p,pos,side,mode==0?(p.isShiftKeyDown()?1:2):mode);
                            Atlases.edit(held,tag->{tag.remove("Route");tag.remove("SelectedWorm");});
                        }else{Atlases.edit(held,tag->tag.putUUID("SelectedWorm",getUUID()));AtlasResearch.message(p,"Bookworm selected. Mark the "+(mode==1?"pickup":"delivery")+" inventory face.");}
                    }else AtlasResearch.message(p,"Choose Pull, Push or Filter with the Bookmarker.");
                }
            }
            return InteractionResult.sidedSuccess(level().isClientSide());
        }
        if(isTame()&&p.getUUID().equals(getOwnerUUID())&&held.isEmpty()){if(!level().isClientSide()){setOrderedToSit(!isOrderedToSit());getNavigation().stop();AtlasResearch.message(p,isOrderedToSit()?"Bookworm resting.":"Bookworm working.");}return InteractionResult.sidedSuccess(level().isClientSide());}
        return super.mobInteract(p,hand);
    }
    void route(ServerLevel level,Player player,BlockPos pos,Direction side,int mode){
        if(!player.getUUID().equals(getOwnerUUID())||!level.hasChunkAt(pos)||!level.mayInteract(player,pos)||level.getCapability(Capabilities.ItemHandler.BLOCK,pos,side)==null){
            AtlasResearch.message(player,"The marked inventory face is unavailable.");return;
        }
        String dimension=level.dimension().location().toString();
        if(!routeDimension.isEmpty()&&!routeDimension.equals(dimension)){source=null;dest=null;}
        routeDimension=dimension;if(mode==1){source=pos.immutable();sourceSide=side;}else{dest=pos.immutable();destSide=side;}
        setOrderedToSit(false);getNavigation().stop();
        AtlasResearch.message(player,(mode==1?"Pull from ":"Push into ")+pos.toShortString()+" ("+side.getName()+").");
    }
    boolean allowed(ItemStack s){return !s.isEmpty()&&courier.matches(s);}
    @Override protected void customServerAiStep(){super.customServerAiStep();if(!FamiliarCare.pulse(tickCount,0,8,care.bonus()))return;
        var scale=getAttribute(Attributes.SCALE);if(scale!=null){double value=LibraryConfig.WORM_SIZE.get();if(scale.getBaseValue()!=value)scale.setBaseValue(value);}
        setInSittingPose(isOrderedToSit());
        if(isTame()&&level() instanceof ServerLevel server){
            if(isOrderedToSit()){if(pose()==FamiliarCare.ASKING)care.working(server);return;}
            if(care.interested(server.getGameTime())){if(hasDeliveryWork(server))care.working(server);else if(care.idle(server))return;}
            step(server);
        }}
    boolean hasDeliveryWork(ServerLevel server){
        if(!cargo.isEmpty())return true;
        if(dest==null||!routeDimension.isEmpty()&&!routeDimension.equals(server.dimension().location().toString())||!server.hasChunkAt(dest))return false;
        var delivery=server.getCapability(Capabilities.ItemHandler.BLOCK,dest,destSide);if(delivery==null)return false;
        var pickup=source==null?blockPosition():source;if(!server.hasChunkAt(pickup))return false;
        if(source!=null&&!source.equals(dest)){var port=server.getCapability(Capabilities.ItemHandler.BLOCK,source,sourceSide);
            if(port!=null&&collectFrom(port,delivery,true))return true;}
        return !server.getEntitiesOfClass(ItemEntity.class,new AABB(pickup).inflate(courier.radius()),e->e.isAlive()&&e.getTarget()==null&&!e.hasPickUpDelay()&&allowed(e.getItem())&&deliveryRoom(delivery,e.getItem())>0).isEmpty();
    }
    void step(ServerLevel server){
        if(dest==null||!routeDimension.isEmpty()&&!routeDimension.equals(server.dimension().location().toString()))return;BlockPos pickup=source==null?blockPosition():source;
        BlockPos target=cargo.isEmpty()?pickup:dest;if(!server.hasChunkAt(target))return;
        if(!WorkerPath.inReach(this,target)){if(courier.recall(server,target))return;if(getNavigation().isDone()){var path=WorkerPath.approach(this,target);if(path!=null)getNavigation().moveTo(path,1.0);}return;}
        getNavigation().stop();
        if(!cargo.isEmpty()){var port=server.getCapability(Capabilities.ItemHandler.BLOCK,dest,destSide);if(port!=null)cargo=ItemHandlerHelper.insertItemStacked(port,cargo,false);return;}
        if(!server.hasChunkAt(dest))return;
        var delivery=server.getCapability(Capabilities.ItemHandler.BLOCK,dest,destSide);
        if(delivery==null)return;
        if(source!=null&&!source.equals(dest)){var port=server.getCapability(Capabilities.ItemHandler.BLOCK,source,sourceSide);
            if(port!=null&&collectFrom(port,delivery,false))return;}
        for(var drop:server.getEntitiesOfClass(ItemEntity.class,new AABB(pickup).inflate(courier.radius()),e->e.isAlive()&&e.getTarget()==null&&allowed(e.getItem())&&!e.hasPickUpDelay())){
            var rest=drop.getItem().copy();int room=deliveryRoom(delivery,rest);
            if(room==0)continue;
            cargo=rest.split(room);if(rest.isEmpty())drop.discard();else drop.setItem(rest);return;}
    }
    boolean collectFrom(IItemHandler source,IItemHandler destination,boolean simulate){
        int slots=source.getSlots(),capacity=courier.capacity();
        var totals=new HashMap<ItemKey,Long>();
        ItemStack refused=ItemStack.EMPTY;
        for(int i=0;i<slots;i++){
            var sample=source.extractItem(i,capacity,true);
            if(!allowed(sample)||ItemStack.matches(refused,sample))continue;
            int available=courier.available(source,sample,totals,slots);
            if(available<=0)continue;
            int room=deliveryRoom(destination,sample);
            if(room<=0){refused=sample.copy();continue;}
            if(simulate)return true;
            cargo=source.extractItem(i,Math.min(available,room),false);
            if(!cargo.isEmpty())return true;
        }
        return false;
    }
    private int deliveryRoom(IItemHandler port,ItemStack stack) {
        var parcel=stack.copyWithCount(Math.min(courier.capacity(),stack.getCount()));
        return parcel.getCount()-ItemHandlerHelper.insertItemStacked(port,parcel,true).getCount();
    }
    public void addAdditionalSaveData(CompoundTag t){super.addAdditionalSaveData(t);care.save(t);runes.save(t);courier.save(t);if(source!=null)t.putLong("Pickup",source.asLong());if(dest!=null)t.putLong("Delivery",dest.asLong());
        t.putString("RouteDimension",routeDimension);t.putInt("PickupSide",sourceSide.get3DDataValue());t.putInt("DeliverySide",destSide.get3DDataValue());
        if(!cargo.isEmpty())t.put("Parcel",cargo.save(registryAccess()));var f=new ListTag();for(var k:filters)f.add(k.sample().save(registryAccess()));t.put("Filter",f);}
    public void readAdditionalSaveData(CompoundTag t){super.readAdditionalSaveData(t);care.load(t);runes.load(t);courier.load(t);source=t.contains("Pickup")?BlockPos.of(t.getLong("Pickup")):null;dest=t.contains("Delivery")?BlockPos.of(t.getLong("Delivery")):null;
        routeDimension=t.getString("RouteDimension");sourceSide=Direction.from3DDataValue(t.getInt("PickupSide"));destSide=Direction.from3DDataValue(t.getInt("DeliverySide"));cargo=ItemStack.parseOptional(registryAccess(),t.getCompound("Parcel"));filters.clear();
        for(var n:t.getList("Filter",10))ItemStack.parse(registryAccess(),n).ifPresent(s->filters.add(new ItemKey(s)));}
    @Override protected void dropEquipment(){super.dropEquipment();if(!cargo.isEmpty()){spawnAtLocation(cargo);cargo=ItemStack.EMPTY;}}
}
