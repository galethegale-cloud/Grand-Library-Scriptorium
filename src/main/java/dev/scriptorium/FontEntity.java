package dev.scriptorium;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.fluids.*;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.items.ItemStackHandler;

final class FontEntity extends BlockEntity {
    static final int DOSE=100, PER_XP=20, CAPACITY=4000, RANGE=8;
    final ItemStackHandler food=new ItemStackHandler(1){
        public boolean isItemValid(int slot,ItemStack s){return s.is(NewContent.GNOSIS.get());}
        protected void onContentsChanged(int slot){setChanged();}
    };
    final FluidTank tank=new FluidTank(CAPACITY,f->f.is(FamiliarChapter.FOOD)){
        protected void onContentsChanged(){syncLevel();setChanged();}
    };
    private void syncLevel(){
        if(!(level instanceof ServerLevel)||isRemoved())return;
        var state=level.getBlockState(worldPosition);if(!(state.getBlock() instanceof FamiliarFont))return;
        int amount=tank.getFluidAmount(),height=(3*amount+CAPACITY-1)/CAPACITY;
        if(state.getValue(FamiliarFont.FULLNESS)!=height)level.setBlock(worldPosition,state.setValue(FamiliarFont.FULLNESS,height),net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
    }
    public void onLoad(){super.onLoad();syncLevel();}
    private LibraryIndex index;
    private final NetworkFluids fluids=new NetworkFluids(this::library);
    boolean useLibrary;
    FontEntity(BlockPos p,BlockState s){super(FamiliarChapter.ENTITY.get(),p,s);}
    private LibraryIndex library(){if(index==null)index=new LibraryIndex((ServerLevel)level,worldPosition);index.refresh();return index;}
    public void setRemoved(){if(index!=null){index.close();index=null;}super.setRemoved();}
    int pour(ResourceVolume book,ItemStack stack){
        var xp=new FluidStack(FamiliarChapter.SOURCE.get(),CAPACITY);
        int points=Math.min(book.amount(stack),tank.fill(xp,FluidAction.SIMULATE)/PER_XP);
        if(points>0){int stored=tank.fill(xp.copyWithAmount(points*PER_XP),FluidAction.EXECUTE);points=stored/PER_XP;book.set(stack,book.amount(stack)-points);}
        return points;
    }
    List<FamiliarWorker> nearby(ServerLevel l){
        return l.getEntitiesOfClass(PathfinderMob.class,new AABB(worldPosition).inflate(RANGE),m->m instanceof FamiliarWorker f&&f.familiarOwner()!=null&&m.isAlive()&&worldPosition.distToCenterSqr(m.position())<=RANGE*RANGE).stream().map(m->(FamiliarWorker)m).toList();
    }
    private boolean portion(boolean take){
        if(tank.getFluidAmount()>=DOSE){if(take)tank.drain(DOSE,FluidAction.EXECUTE);return true;}
        if(!food.getStackInSlot(0).isEmpty()){if(take)food.extractItem(0,1,false);return true;}
        if(!useLibrary)return false;
        var lib=library();int needed=DOSE-tank.getFluidAmount();
        for(int i=0,n=fluids.getTanks();i<n;i++){
            var f=fluids.getFluidInTank(i);if(!f.is(FamiliarChapter.FOOD)||tank.fill(f.copyWithAmount(needed),FluidAction.SIMULATE)<needed)continue;
            var wanted=f.copyWithAmount(needed);
            if(fluids.drain(wanted,FluidAction.SIMULATE).getAmount()<needed)continue;
            if(!take)return true;
            var moved=fluids.drain(wanted,FluidAction.EXECUTE);if(!moved.isEmpty())tank.fill(moved,FluidAction.EXECUTE);
            if(tank.getFluidAmount()>=DOSE){tank.drain(DOSE,FluidAction.EXECUTE);return true;}
            break;
        }
        var banks=new ArchiveCollection(lib,Connections.WITHDRAW);
        if(banks.experience>=DOSE/PER_XP){if(take)banks.debit(DOSE/PER_XP);return true;}
        var gnosis=new ItemKey(new ItemStack(NewContent.GNOSIS.get()));
        return take?!lib.withdraw(gnosis,1).isEmpty():lib.count(gnosis)>0;
    }
    boolean serve(FamiliarWorker f,boolean idle){
        if(!(level instanceof ServerLevel l)||!f.care().hungry(l)||!WorkerPath.inReach(f.mob(),worldPosition)||!portion(true))return false;
        f.care().fed(l,idle);return true;
    }
    void tick(ServerLevel l){
        if(Math.floorMod(l.getGameTime()+worldPosition.asLong(),20)!=0)return;
        var workers=new ArrayList<>(nearby(l));
        workers.removeIf(f->!f.care().hungry(l));
        if(workers.isEmpty()||!portion(false))return;
        workers.sort(Comparator.comparingDouble(f->worldPosition.distToCenterSqr(f.mob().position())));
        for(var f:workers){
            if(WorkerPath.inReach(f.mob(),worldPosition)){
                boolean idle=f instanceof BookKeeper k?!k.onDuty(l):f instanceof BookWorm worm?!worm.hasDeliveryWork(l):!(f instanceof ArcaneScribe s)||s.serving==null;
                if(!serve(f,idle))break;
            }else f.care().invite(l,worldPosition);
        }
    }
    protected void collectImplicitComponents(DataComponentMap.Builder b){
        super.collectImplicitComponents(b);if(!tank.isEmpty())b.set(Volumes.FLUID_KEY.get(),SimpleFluidContent.copyOf(tank.getFluid()));
    }
    protected void applyImplicitComponents(DataComponentInput input){
        super.applyImplicitComponents(input);var fluid=input.get(Volumes.FLUID_KEY.get());
        if(fluid!=null){var f=fluid.copy();if(f.is(FamiliarChapter.FOOD)){tank.setFluid(f.copyWithAmount(Math.min(f.getAmount(),CAPACITY)));syncLevel();}}
    }
    protected void saveAdditional(CompoundTag t,HolderLookup.Provider r){
        super.saveAdditional(t,r);t.put("Tank",tank.writeToNBT(r,new CompoundTag()));t.put("Gnosis",food.serializeNBT(r));t.putBoolean("UseLibrary",useLibrary);
    }
    protected void loadAdditional(CompoundTag t,HolderLookup.Provider r){
        super.loadAdditional(t,r);tank.readFromNBT(r,t.getCompound("Tank"));if(t.contains("Gnosis"))food.deserializeNBT(r,t.getCompound("Gnosis"));useLibrary=t.getBoolean("UseLibrary");
    }
}
