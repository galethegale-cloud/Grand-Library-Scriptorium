package dev.scriptorium;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandlerItem;

final class VolumeTank implements IFluidHandlerItem{
    final int rights;
    final ItemStack stack;final ResourceVolume book;final Runnable dirty;
    VolumeTank(ItemStack stack,Runnable dirty){this(stack,dirty,Connections.ALL);}
    VolumeTank(ItemStack stack,Runnable dirty,int rights){this.rights=rights;this.stack=stack;book=(ResourceVolume)stack.getItem();this.dirty=dirty;}
    public int getTanks(){return 1;}
    public ItemStack getContainer(){return stack;}
    public FluidStack getFluidInTank(int i){return i==0?book.fluid(stack).copyWithAmount(book.amount(stack)):FluidStack.EMPTY;}
    public int getTankCapacity(int i){return i==0?book.capacity():0;}
    public boolean isFluidValid(int i,FluidStack f){var key=book.fluid(stack);return i==0&&!f.isEmpty()&&IndexingBookmark.acceptsFluid(stack,f)&&(key.isEmpty()||FluidStack.isSameFluidSameComponents(key,f));}
    public int fill(FluidStack f,FluidAction action){
        if((rights&Connections.DEPOSIT)==0||book.infinite()||!isFluidValid(0,f))return 0;int n=Math.min(f.getAmount(),Math.max(0,book.capacity()-book.amount(stack)));
        if(n>0&&action.execute()){stack.set(Volumes.FLUID_KEY.get(),net.neoforged.neoforge.fluids.SimpleFluidContent.copyOf(f.copyWithAmount(1)));book.set(stack,book.amount(stack)+n);dirty.run();}return n;
    }
    public FluidStack drain(FluidStack f,FluidAction a){return !f.isEmpty()&&FluidStack.isSameFluidSameComponents(book.fluid(stack),f)?drain(f.getAmount(),a):FluidStack.EMPTY;}
    public FluidStack drain(int max,FluidAction action){
        if((rights&Connections.WITHDRAW)==0)return FluidStack.EMPTY;
        int n=Math.min(max,book.amount(stack));if(n<=0)return FluidStack.EMPTY;
        var result=book.fluid(stack).copyWithAmount(n);
        if(action.execute()&&!book.infinite()){book.set(stack,book.amount(stack)-n);dirty.run();}return result;
    }
}
