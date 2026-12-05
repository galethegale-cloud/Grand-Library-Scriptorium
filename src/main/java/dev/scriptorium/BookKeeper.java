package dev.scriptorium;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.navigation.WallClimberNavigation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

final class BookKeeper extends PathfinderMob implements FamiliarWorker {
    private static final net.minecraft.network.syncher.EntityDataAccessor<Integer> CARE=net.minecraft.network.syncher.SynchedEntityData.defineId(BookKeeper.class,net.minecraft.network.syncher.EntityDataSerializers.INT);
    private static final net.minecraft.network.syncher.EntityDataAccessor<Integer> RUNES=net.minecraft.network.syncher.SynchedEntityData.defineId(BookKeeper.class,net.minecraft.network.syncher.EntityDataSerializers.INT);
    public int runeBits(){return entityData.get(RUNES);}
    public void runeBits(int bits){entityData.set(RUNES,bits);}
    final FamiliarCare care=new FamiliarCare(this);
    final FamiliarRunes runes=new FamiliarRunes(this);
    public FamiliarCare care(){return care;}
    public FamiliarRunes runes(){return runes;}
    public java.util.UUID familiarOwner(){return keeperOwner;}
    public int careFlags(){return entityData.get(CARE);}
    public void careFlags(int flags){entityData.set(CARE,flags);}
    protected void defineSynchedData(net.minecraft.network.syncher.SynchedEntityData.Builder b){super.defineSynchedData(b);b.define(CARE,0);b.define(RUNES,0);}
    public void tick(){super.tick();if(level() instanceof ServerLevel server)care.clock(server);}

    private static final byte SCRIBING = 92;
    private final Set<GlobalPos> stations = new LinkedHashSet<>();
    private UUID keeperOwner;
    private BlockPos walkingTo;
    private final java.util.Map<BlockPos,Long> blockedUntil=new java.util.HashMap<>();
    boolean assigned(ServerLevel level,BlockPos pos){return isAlive()&&stations.contains(GlobalPos.of(level.dimension(),pos));}
    UUID owner() { return keeperOwner; }
    boolean joinLibrary(Player player) {
        if(keeperOwner!=null&&!keeperOwner.equals(player.getUUID()))return false;
        keeperOwner=player.getUUID();
        return true;
    }
    int lastCraftTick = -100;
    long lastWorkTime = Long.MIN_VALUE;

    BookKeeper(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        setPersistenceRequired();
    }

    static AttributeSupplier.Builder createAttributes() {
        return createMobAttributes().add(Attributes.MAX_HEALTH, 16).add(Attributes.MOVEMENT_SPEED, 0.3);
    }

    @Override protected PathNavigation createNavigation(Level level) { return new WallClimberNavigation(this, level); }
    @Override public boolean onClimbable() { return horizontalCollision || super.onClimbable(); }
    @Override protected void playStepSound(BlockPos pos, BlockState state) { playSound(SoundEvents.SPIDER_STEP, .15f, 1); }
    @Override public void makeStuckInBlock(BlockState state, Vec3 speed) {
        if (!state.is(Blocks.COBWEB)) super.makeStuckInBlock(state, speed);
    }
    @Override public boolean canBeAffected(MobEffectInstance effect) {
        return !effect.is(MobEffects.POISON) && super.canBeAffected(effect);
    }
    @Override protected SoundEvent getAmbientSound() { return SoundEvents.SPIDER_AMBIENT; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.SPIDER_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.SPIDER_DEATH; }

    @Override protected void registerGoals() {
        goalSelector.addGoal(1, new FloatGoal(this));
        goalSelector.addGoal(4, new LookAtPlayerGoal(this, Player.class, 7));
        goalSelector.addGoal(5, new RandomLookAroundGoal(this));
    }

    @Override protected boolean shouldDespawnInPeaceful() { return false; }
    @Override public boolean removeWhenFarAway(double distance) { return false; }

    private BlockPos nearestStation(ServerLevel level,boolean workOnly) {
        BlockPos nearest = null;
        double best = Double.POSITIVE_INFINITY;
        long oldest = Long.MAX_VALUE;
        boolean supervising=false;
        for (var station : stations) {
            var pos = station.pos();
            if (!station.dimension().equals(level.dimension()) || !level.hasChunkAt(pos)) continue;
            if (!(level.getBlockEntity(pos) instanceof BinderyEntity desk) || !desk.catalogue() || !getUUID().equals(desk.keeper) || !desk.formedDesk()) continue;
            if(workOnly && (blockedUntil.getOrDefault(pos,Long.MIN_VALUE)>level.getGameTime()
                    || desk.demandThrough<level.getGameTime() && !(desk.machine.active() && desk.machine.needsKeeper())))continue;
            double distance = distanceToSqr(pos.getCenter());
            boolean inProgress=workOnly && desk.machine.active();
            if (nearest == null || inProgress && !supervising || inProgress==supervising && (distance < best || distance == best && (desk.demandSince < oldest || desk.demandSince == oldest && pos.compareTo(nearest) < 0))) {
                supervising=inProgress;
                nearest = pos;
                best = distance;
                oldest = desk.demandSince;
            }
        }
        return nearest;
    }

    BlockPos bellStation(ServerLevel level){return nearestStation(level,false);}
    void bellRecall(ServerLevel level,BlockPos station){care.bell(level);var path=WorkerPath.approach(this,station);if(path!=null)getNavigation().moveTo(path,1.0);}
    boolean onDuty(ServerLevel level){return nearestStation(level,true)!=null;}
    boolean serves(ServerLevel level, BlockPos pos) {
        if(!isAlive()||distanceToSqr(pos.getCenter())>9)return false;
        var target=nearestStation(level,true);if(target==null)target=nearestStation(level,false);
        return pos.equals(target)&&WorkerPath.inReach(this,pos);
    }

    boolean assign(ServerLevel level, BinderyEntity desk, Player player) {
        if (!mayAssign(level, desk, player)) return false;
        var station=GlobalPos.of(level.dimension(),desk.getBlockPos().immutable());
        if(desk.keeper!=null&&!getUUID().equals(desk.keeper)&&level.getEntity(desk.keeper) instanceof BookKeeper previous)
            previous.stations.remove(station);
        stations.add(station);
        keeperOwner = player.getUUID();
        desk.keeper = getUUID();
        desk.setChanged();
        return true;
    }

    private boolean unassign(ServerLevel level, BinderyEntity desk, Player player) {
        if (!mayAssign(level, desk, player) || !stations.remove(GlobalPos.of(level.dimension(), desk.getBlockPos()))) return false;
        if (getUUID().equals(desk.keeper)) {
            desk.keeper = null;
            desk.setChanged();
        }
        return true;
    }

    private boolean mayAssign(ServerLevel level, BinderyEntity desk, Player player) {
        return desk.catalogue() && player.mayBuild() && Connections.allowed(level,desk.getBlockPos(),player,Connections.EDIT) && level.mayInteract(player, desk.getBlockPos())
                && (keeperOwner == null || player.getUUID().equals(keeperOwner))
                && (desk.keeper==null || desk.keeper.equals(getUUID()) || !(level.getEntity(desk.keeper) instanceof BookKeeper previous) || previous.owner()==null || player.getUUID().equals(previous.owner()));
    }

    void bookmarkDesk(ServerLevel level,BinderyEntity desk,Player player,boolean remove){
        boolean changed=remove?unassign(level,desk,player):assign(level,desk,player);
        AtlasResearch.message(player,changed?(remove?"Removed ":"Assigned ")+desk.getBlockPos().toShortString()+". "+stations.size()+" catalogue(s).":"Assignment unavailable.");
    }
    @Override public InteractionResult mobInteract(Player player, InteractionHand hand) {
        var marker = player.getItemInHand(hand);
        var learned=runes.book(player,hand);if(learned!=InteractionResult.PASS)return learned;
        if(runes.remember(player,marker))return InteractionResult.sidedSuccess(level().isClientSide());
        if(player.getUUID().equals(owner())){
            if(marker.is(NewContent.GNOSIS.get())&&player.isShiftKeyDown()){if(!level().isClientSide())care.status(player);return InteractionResult.sidedSuccess(level().isClientSide());}
            if(marker.isEmpty()&&player.isShiftKeyDown()&&!runes.manuscripts.isEmpty()){if(!level().isClientSide())player.getInventory().placeItemBackInInventory(runes.manuscripts.removeLast());return InteractionResult.sidedSuccess(level().isClientSide());}
            if(marker.isEmpty()&&pose()==FamiliarCare.PRESENTING){if(level() instanceof ServerLevel l)care.give(l,player);return InteractionResult.sidedSuccess(level().isClientSide());}
        }
        if (!marker.is(NewContent.MARK.get())) return super.mobInteract(player, hand);
        if (level() instanceof ServerLevel level) {
            var tag = Atlases.tag(marker);
            var pos = BlockPos.of(tag.getLong("Combiner"));
            if(Bookmarker.mode(marker)!=4)AtlasResearch.message(player,"Cycle the Bookmarker to Keeper mode.");
            else if(tag.contains("Combiner")&&tag.getString("CombinerDim").equals(level.dimension().location().toString())&&level.hasChunkAt(pos)&&level.getBlockEntity(pos) instanceof BinderyEntity desk){
                bookmarkDesk(level,desk,player,player.isShiftKeyDown());
                Atlases.edit(marker,t->{t.remove("Combiner");t.remove("SelectedKeeper");});
            }else if(keeperOwner==null||keeperOwner.equals(player.getUUID())){
                Atlases.edit(marker,t->{t.putUUID("SelectedKeeper",getUUID());t.remove("SelectedScribe");t.remove("MagicDesk");t.remove("Combiner");});
                AtlasResearch.message(player,"Book Keeper selected. Mark each catalogue to assign it; sneak-use to remove.");
            }else AtlasResearch.message(player,"This Book Keeper belongs to another player.");
        }
        return InteractionResult.sidedSuccess(level().isClientSide());
    }

    private BlockPos writtenAt;
    private int writtenBatches;
    boolean canWrite(ServerLevel l,BlockPos station){
        return lastWorkTime!=l.getGameTime() || station.equals(writtenAt) && writtenBatches<=runes.rank(FamiliarRunes.Rune.MULTITASKING);
    }
    void writeAt(ServerLevel l,BlockPos station){
        if(lastWorkTime!=l.getGameTime())writtenBatches=0;
        writtenAt=station;writtenBatches++;scribe(l);
    }
    @Override protected void dropEquipment(){super.dropEquipment();for(var leaf:runes.manuscripts)spawnAtLocation(leaf);runes.manuscripts.clear();}
    int lastObserveTick=-100;
    void observe(ServerLevel level) {
        writtenAt=null;lastObserveTick=tickCount;
        lastWorkTime=level.getGameTime();
        level.broadcastEntityEvent(this,(byte)93);
    }
    void scribe(ServerLevel level) {
        lastCraftTick = tickCount;
        lastWorkTime = level.getGameTime();
        level.broadcastEntityEvent(this, SCRIBING);
    }

    @Override public void handleEntityEvent(byte event) {
        if(event==93) lastObserveTick=tickCount;
        else if (event == SCRIBING) lastCraftTick = tickCount;
        else super.handleEntityEvent(event);
    }

    @Override protected void customServerAiStep() {
        super.customServerAiStep();
        if(!FamiliarCare.pulse(tickCount,0,10,care.bonus())||!(level() instanceof ServerLevel level))return;
        var pos=nearestStation(level,true);
        if(pos==null){
            if(care.interested(level.getGameTime())&&care.idle(level)){walkingTo=null;return;}
            if(care.returnHome()){pos=nearestStation(level,false);if(pos==null||WorkerPath.inReach(this,pos))care.home();}
        }else care.working(level);
        if(pos==null||WorkerPath.inReach(this,pos)){
            if(walkingTo!=null)getNavigation().stop();
            walkingTo=null;
            if(pos!=null)getLookControl().setLookAt(pos.getX()+.5,pos.getY()+.8,pos.getZ()+.5);
            return;
        }
        if(!pos.equals(walkingTo)||getNavigation().isDone()){
            var path=WorkerPath.approach(this,pos);
            if(path==null){blockedUntil.put(pos,level.getGameTime()+80);walkingTo=null;getNavigation().stop();}
            else{walkingTo=pos;getNavigation().moveTo(path,1.0);}
        }
    }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);care.save(tag);runes.save(tag);
        var list = new ListTag();
        for (var station : stations) {
            var saved = new CompoundTag();
            saved.putString("Dimension", station.dimension().location().toString());
            saved.putLong("Pos", station.pos().asLong());
            list.add(saved);
        }
        tag.put("Stations", list);
        if (keeperOwner != null) tag.putUUID("KeeperOwner", keeperOwner);
    }

    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);care.load(tag);runes.load(tag);
        stations.clear();
        for (var entry : tag.getList("Stations", Tag.TAG_COMPOUND)) {
            var saved = (CompoundTag)entry;
            if (saved.contains("Pos", Tag.TAG_LONG)) restoreStation(saved.getString("Dimension"), saved.getLong("Pos"));
        }
        if (tag.contains("Station", Tag.TAG_LONG)) restoreStation(tag.getString("StationDim"), tag.getLong("Station"));
        keeperOwner = tag.hasUUID("KeeperOwner") ? tag.getUUID("KeeperOwner") : null;
    }

    private void restoreStation(String dimension, long pos) {
        var id = ResourceLocation.tryParse(dimension);
        if (id != null && !dimension.isEmpty()) stations.add(GlobalPos.of(ResourceKey.create(Registries.DIMENSION, id), BlockPos.of(pos)));
    }
}
