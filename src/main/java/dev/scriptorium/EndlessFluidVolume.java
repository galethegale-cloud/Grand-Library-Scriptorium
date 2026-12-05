package dev.scriptorium;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;
final class EndlessFluidVolume extends ResourceVolume {
    final Fluid source;
    EndlessFluidVolume(Fluid f){super("fluid","mB",3);source=f;}
    @Override boolean infinite(){return true;}
    @Override int capacity(){return Integer.MAX_VALUE;}
    @Override int amount(ItemStack s){return Volumes.endless()?Integer.MAX_VALUE:0;}
    @Override FluidStack fluid(ItemStack s){return new FluidStack(source,1);}
    @Override ItemStack blank(){return new ItemStack(Volumes.at("fluid",3));}
}
