package dev.scriptorium;
import java.util.*;
import net.minecraft.core.component.*;
import net.minecraft.network.chat.Component;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.*;
import net.neoforged.neoforge.fluids.capability.*;
import net.neoforged.neoforge.energy.IEnergyStorage;

class ResourceVolume extends Volume {
    final String unit;
    ResourceVolume(String kind,String unit,int tier){super(new Properties().stacksTo(1),kind,tier);this.unit=unit;}
    int capacity(){return multiple()*switch(kind){case "fluid"->LibraryConfig.value(LibraryConfig.FLUID);case "energy"->LibraryConfig.value(LibraryConfig.ENERGY);case "experience"->LibraryConfig.value(LibraryConfig.XP);default->8000;};}
    int amount(ItemStack s){return s.getOrDefault(Volumes.AMOUNT.get(),0);}
    void set(ItemStack s,int amount){s.set(Volumes.AMOUNT.get(),Math.max(0,amount));}
    boolean infinite(){return false;}
    FluidStack fluid(ItemStack s){return s.getOrDefault(Volumes.FLUID_KEY.get(),SimpleFluidContent.EMPTY).copy();}
    @Override boolean ledger(){return true;}
    @Override public void appendHoverText(ItemStack s,TooltipContext c,List<Component> t,TooltipFlag f){
        if(kind.equals("fluid")&&!fluid(s).isEmpty())t.add(fluid(s).getHoverName());
        t.add(Component.literal(infinite()?"∞ "+unit:amount(s)+" / "+capacity()+" "+unit));
    }
    @Override ItemStack combine(List<ItemStack> in,Volume next){
        ItemStack made=new ItemStack(next);long total=0;FluidStack first=FluidStack.EMPTY;
        for(var s:in){total+=amount(s);var f=fluid(s);if(!f.isEmpty()){if(!first.isEmpty()&&!FluidStack.isSameFluidSameComponents(f,first))return ItemStack.EMPTY;first=f;}}
        if(total>((ResourceVolume)next).capacity())return ItemStack.EMPTY;
        set(made,(int)total);if(!first.isEmpty())made.set(Volumes.FLUID_KEY.get(),SimpleFluidContent.copyOf(first.copyWithAmount(1)));return made;
    }
    @Override boolean transfer(ItemStack book,Player player,boolean out){
        ItemStack hand=player.getMainHandItem();if(hand==book)return false;
        if(kind.equals("experience"))return xp(book,player,out);
        if(kind.equals("fluid")){
            IFluidHandlerItem tank=new VolumeTank(book,()->{});
            var result=out?FluidUtil.tryFillContainer(hand.copyWithCount(1),tank,Integer.MAX_VALUE,player,true)
                :FluidUtil.tryEmptyContainer(hand.copyWithCount(1),tank,Integer.MAX_VALUE,player,true);
            if(!result.isSuccess())return false;
            hand.shrink(1);if(hand.isEmpty())player.setItemInHand(InteractionHand.MAIN_HAND,result.getResult());else player.getInventory().placeItemBackInInventory(result.getResult());return true;
        }
        if(kind.equals("energy")){
            IEnergyStorage other=hand.getCapability(Capabilities.EnergyStorage.ITEM);if(other==null)return false;
            var bank=new VolumeEnergy(book,()->{});var src=out?bank:other;var dst=out?other:bank;
            int possible=dst.receiveEnergy(src.extractEnergy(Integer.MAX_VALUE,true),true);
            if(possible<=0)return false;
            int extracted=src.extractEnergy(possible,false);int placed=dst.receiveEnergy(extracted,false);
            if(placed<extracted)src.receiveEnergy(extracted-placed,false);return placed>0;
        }return false;
    }
    static double pointsAtLevel(int l) {
        return l<17?(double)l*l+6*l:l<32?2.5*l*l-40.5*l+360:4.5*l*l-162.5*l+2220;
    }
    static int playerPoints(Player p){
        double base=pointsAtLevel(p.experienceLevel);
        return (int)Math.min(Integer.MAX_VALUE,base+Math.round(p.experienceProgress*p.getXpNeededForNextLevel()));
    }
    boolean xp(ItemStack s,Player p,boolean out){
        int n=out?Math.min(amount(s),p.getXpNeededForNextLevel()):Math.min(Math.min(playerPoints(p),p.getXpNeededForNextLevel()),Math.max(0,capacity()-amount(s)));
        if(n<=0)return false;set(s,amount(s)+(out?-n:n));p.giveExperiencePoints(out?n:-n);return true;
    }
    @Override public InteractionResultHolder<ItemStack> use(Level level,Player p,InteractionHand hand){
        ItemStack book=p.getItemInHand(hand);if(!kind.equals("experience"))return super.use(level,p,hand);
        if(!level.isClientSide())xp(book,p,p.isShiftKeyDown());return InteractionResultHolder.sidedSuccess(book,level.isClientSide());
    }
}
