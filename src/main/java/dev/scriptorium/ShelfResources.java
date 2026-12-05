package dev.scriptorium;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.energy.IEnergyStorage;

record ShelfResources(ShelfEntity shelf) implements IFluidHandler,IEnergyStorage{
    private VolumeTank tank(int i){if(i<0||i>=ShelfEntity.SLOTS)return null;ItemStack s=shelf.book(i);return s.getItem() instanceof ResourceVolume v && v.kind.equals("fluid")?new VolumeTank(s,shelf::contentsChanged):null;}
    public int getTanks(){return 6;}
    public FluidStack getFluidInTank(int i){var t=tank(i);return t==null?FluidStack.EMPTY:t.getFluidInTank(0);}
    public int getTankCapacity(int i){var t=tank(i);return t==null?0:t.getTankCapacity(0);}
    public boolean isFluidValid(int i,FluidStack f){var t=tank(i);return t!=null&&t.isFluidValid(0,f);}
    public int fill(FluidStack f,FluidAction a){if(!shelf.automationAllows(Connections.DEPOSIT))return 0;int done=0;
        for(int rank=3;rank>=-2 && done<f.getAmount();rank--)for(int pass=0;pass<2;pass++)for(int i=0;i<6&&done<f.getAmount();i++){var t=tank(i);if(t!=null && IndexingBookmark.routingRank(t.stack)==rank && t.book.fluid(t.stack).isEmpty()==(pass==1))done+=t.fill(f.copyWithAmount(f.getAmount()-done),a);}
        return done;}
    public FluidStack drain(FluidStack f,FluidAction a){if(f.isEmpty()||!shelf.automationAllows(Connections.WITHDRAW))return FluidStack.EMPTY;int done=0;for(int i=0;i<6&&done<f.getAmount();i++){var t=tank(i);if(t!=null)done+=t.drain(f.copyWithAmount(f.getAmount()-done),a).getAmount();}return done==0?FluidStack.EMPTY:f.copyWithAmount(done);}
    public FluidStack drain(int n,FluidAction a){for(int i=0;i<6;i++){var f=getFluidInTank(i);if(!f.isEmpty())return drain(f.copyWithAmount(n),a);}return FluidStack.EMPTY;}
    private int energy(int op,int max,boolean sim){
        long total=0;for(int i=0;i<6;i++){var s=shelf.book(i);if(!(s.getItem() instanceof ResourceVolume v)||!v.kind.equals("energy"))continue;
            var e=new VolumeEnergy(s,shelf::contentsChanged);int left=(int)Math.max(0,max-total);
            total+=switch(op){case 0->e.getEnergyStored();case 1->e.getMaxEnergyStored();case 2->e.receiveEnergy(left,sim);default->e.extractEnergy(left,sim);};}
        return (int)Math.min(total,Integer.MAX_VALUE);}
    public int getEnergyStored(){return energy(0,0,true);}public int getMaxEnergyStored(){return energy(1,0,true);}
    public boolean canReceive(){return shelf.automationAllows(Connections.DEPOSIT);}public boolean canExtract(){return shelf.automationAllows(Connections.WITHDRAW);}
    public int receiveEnergy(int n,boolean s){return canReceive()?energy(2,n,s):0;}public int extractEnergy(int n,boolean s){return canExtract()?energy(3,n,s):0;}
}
