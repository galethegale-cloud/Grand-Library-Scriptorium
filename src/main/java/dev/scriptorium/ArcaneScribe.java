package dev.scriptorium;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.*;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.allay.Allay;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;

final class ArcaneScribe extends Allay implements FamiliarWorker {
    private static final EntityDataAccessor<Integer> CARE=SynchedEntityData.defineId(ArcaneScribe.class,EntityDataSerializers.INT),RUNES=SynchedEntityData.defineId(ArcaneScribe.class,EntityDataSerializers.INT);
    UUID owner;
    final Set<GlobalPos> desks=new LinkedHashSet<>();
    final FamiliarCare care=new FamiliarCare(this);final FamiliarRunes runes=new FamiliarRunes(this);
    BlockPos serving;long lastPulse=Long.MIN_VALUE;
    ArcaneScribe(EntityType<? extends Allay> type,Level l){super(type,l);}
    public UUID familiarOwner(){return owner;}public FamiliarCare care(){return care;}public FamiliarRunes runes(){return runes;}
    public int runeBits(){return entityData.get(RUNES);}public void runeBits(int n){entityData.set(RUNES,n);}
    public int careFlags(){return entityData.get(CARE);}public void careFlags(int n){entityData.set(CARE,n);}
    protected void defineSynchedData(SynchedEntityData.Builder b){super.defineSynchedData(b);b.define(CARE,0);b.define(RUNES,0);}
    @Override public void remove(RemovalReason reason){
        if(reason==RemovalReason.KILLED&&!isRemoved()&&level() instanceof ServerLevel l&&!desks.isEmpty())
            ScribeAssignments.get(l).died(l,getUUID(),desks);
        super.remove(reason);
    }
    boolean assign(ArcaneStation station,Player p){
        var l=(ServerLevel)level();var pos=station.getBlockPos();
        if(!p.getUUID().equals(owner)||!p.mayBuild()||!l.mayInteract(p,pos)||!Connections.allowed(l,pos,p,Connections.EDIT))return false;
        var home=GlobalPos.of(l.dimension(),pos.immutable());
        if(getUUID().equals(station.scribe)&&p.isShiftKeyDown()){desks.remove(home);station.scribe=null;}
        else {if(station.scribe!=null&&!getUUID().equals(station.scribe))return false;desks.add(home);station.scribe=getUUID();}
        station.setChanged();return true;
    }
    protected InteractionResult mobInteract(Player p,InteractionHand hand){
        var item=p.getItemInHand(hand);
        if(!p.getUUID().equals(owner))return InteractionResult.PASS;
        if(item.is(NewContent.MARK.get())&&Bookmarker.mode(item)==4){
            if(level() instanceof ServerLevel l){var t=Atlases.tag(item);
                if(t.contains("MagicDesk")&&l.dimension().location().toString().equals(t.getString("MagicDimension"))&&l.hasChunkAt(BlockPos.of(t.getLong("MagicDesk")))&&l.getBlockEntity(BlockPos.of(t.getLong("MagicDesk"))) instanceof ArcaneStation st)assign(st,p);
                Atlases.edit(item,v->{v.putUUID("SelectedScribe",getUUID());v.remove("SelectedKeeper");v.remove("MagicDesk");});AtlasResearch.message(p,"Scribe selected. Mark an Archive or a Gnosis Press.");}
            return InteractionResult.sidedSuccess(level().isClientSide());}
        if(item.isEmpty()&&level() instanceof ServerLevel l){if(care.scritch(l,p)){l.sendParticles(net.minecraft.core.particles.ParticleTypes.ENCHANT,getX(),getY()+.4,getZ(),10,.25,.15,.25,.1);return InteractionResult.CONSUME;}
            care.status(p);return InteractionResult.CONSUME;}
        return InteractionResult.PASS;
    }
    public boolean canPickUpLoot(){return false;}
    public void tick(){
        super.tick();if(!(level() instanceof ServerLevel l))return;care.clock(l);
        if(tickCount%5!=0)return;
        serving=desks.stream().filter(d->d.dimension().equals(l.dimension())).map(GlobalPos::pos).filter(l::hasChunkAt).filter(p->l.getBlockEntity(p) instanceof ArcaneStation st&&getUUID().equals(st.scribe)&&st.needsWorker()).min(Comparator.comparingDouble(p->p.distToCenterSqr(position()))).orElse(null);
        if(serving==null){care.idle(l);return;}care.working(l);
        getLookControl().setLookAt(serving.getX()+.5,serving.getY()+.85,serving.getZ()+.5);
        if(serving.distToCenterSqr(position())>6.25)getMoveControl().setWantedPosition(serving.getX()+.5,serving.getY()+1.05,serving.getZ()+.5,happy()?1.35:1.05);
    }
    public void addAdditionalSaveData(CompoundTag t){
        super.addAdditionalSaveData(t);if(owner!=null)t.putUUID("ScribeOwner",owner);
        var list=new net.minecraft.nbt.ListTag();for(var desk:desks)list.add(BranchData.point(desk));t.put("ScribeStations",list);
        care.save(t);runes.save(t);
    }
    public void readAdditionalSaveData(CompoundTag t){
        super.readAdditionalSaveData(t);owner=t.hasUUID("ScribeOwner")?t.getUUID("ScribeOwner"):null;desks.clear();
        for(var value:t.getList("ScribeStations",net.minecraft.nbt.Tag.TAG_COMPOUND)){
            var desk=BranchData.point((CompoundTag)value);if(desk!=null)desks.add(desk);
        }
        for(long p:t.getLongArray("MagicDesks"))desks.add(GlobalPos.of(level().dimension(),BlockPos.of(p)));
        care.load(t);runes.load(t);
    }
}
