package dev.scriptorium;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.energy.IEnergyStorage;
record VolumeEnergy(ItemStack stack,Runnable dirty) implements IEnergyStorage {
    private ResourceVolume book(){return (ResourceVolume)stack.getItem();}
    public int getEnergyStored(){return book().amount(stack);}
    public int getMaxEnergyStored(){return book().capacity();}
    public boolean canReceive(){return true;}public boolean canExtract(){return true;}
    public int receiveEnergy(int max,boolean simulate){int n=Math.max(0,Math.min(max,getMaxEnergyStored()-getEnergyStored()));if(n>0&&!simulate){book().set(stack,getEnergyStored()+n);dirty.run();}return n;}
    public int extractEnergy(int max,boolean simulate){int n=Math.max(0,Math.min(max,getEnergyStored()));if(n>0&&!simulate){book().set(stack,getEnergyStored()-n);dirty.run();}return n;}
}
