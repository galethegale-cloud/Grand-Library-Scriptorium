package dev.scriptorium;
import java.util.function.IntFunction;
import mekanism.api.Action;
import mekanism.api.MekanismAPI;
import mekanism.api.chemical.*;
import mekanism.common.capabilities.Capabilities;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.*;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
final class MekBridge implements IChemicalHandler {
    java.util.function.IntPredicate rights=bit->true;
    final IntFunction<ItemStack> books;final int count;final Runnable dirty;
    MekBridge(IntFunction<ItemStack> books,int count,Runnable dirty){this.books=books;this.count=count;this.dirty=dirty;}
    static void register(RegisterCapabilitiesEvent e){
        for(var s:Volumes.TYPES.get("chemical"))e.registerItem(Capabilities.CHEMICAL.item(),(book,c)->new MekBridge(i->book,1,()->{}),s.get());
        e.registerBlockEntity(Capabilities.CHEMICAL.block(),Scriptorium.SHELF_ENTITY.get(),(s,c)->{var cap=new MekBridge(s::book,6,s::contentsChanged);cap.rights=s::automationAllows;return cap;});
    }
    ItemStack book(int tank){if(tank<0||tank>=count||!OptionalVolumes.enabled("chemical"))return ItemStack.EMPTY;var s=books.apply(tank);return s.getItem() instanceof Volume v&&v.kind.equals("chemical")?s:ItemStack.EMPTY;}
    public int getChemicalTanks(){return count;}
    public ChemicalStack getChemicalInTank(int tank){var s=book(tank);if(s.isEmpty())return ChemicalStack.EMPTY;var k=ResourceLocation.tryParse(Atlases.tag(s).getString("Chemical"));
        return k==null?ChemicalStack.EMPTY:new ChemicalStack(MekanismAPI.CHEMICAL_REGISTRY.get(k),((ResourceVolume)s.getItem()).amount(s));}
    public long getChemicalTankCapacity(int tank){var s=book(tank);return s.isEmpty()?0:((ResourceVolume)s.getItem()).capacity();}
    public boolean isValid(int tank,ChemicalStack v){var s=book(tank);if(s.isEmpty()||v.isEmpty())return false;String key=Atlases.tag(s).getString("Chemical");
        return key.isEmpty()||key.equals(v.getTypeRegistryName().toString());}
    public void setChemicalInTank(int tank,ChemicalStack v){var s=book(tank);if(s.isEmpty()||!v.isEmpty()&&!isValid(tank,v))return;
        if(!rights.test(v.getAmount()>=getChemicalInTank(tank).getAmount()?Connections.DEPOSIT:Connections.WITHDRAW))return;
        if(!v.isEmpty())Atlases.edit(s,t->t.putString("Chemical",v.getTypeRegistryName().toString()));((ResourceVolume)s.getItem()).set(s,(int)Math.min(getChemicalTankCapacity(tank),v.getAmount()));dirty.run();}
    public ChemicalStack insertChemical(int tank,ChemicalStack v,Action a){if(!rights.test(Connections.DEPOSIT)||!isValid(tank,v))return v;
        var old=getChemicalInTank(tank);long n=Math.min(v.getAmount(),Math.max(0,getChemicalTankCapacity(tank)-old.getAmount()));
        if(n>0&&a.execute())setChemicalInTank(tank,v.copyWithAmount(old.getAmount()+n));return v.copyWithAmount(v.getAmount()-n);}
    public ChemicalStack extractChemical(int tank,long limit,Action a){if(!rights.test(Connections.WITHDRAW))return ChemicalStack.EMPTY;var old=getChemicalInTank(tank);long n=Math.min(limit,old.getAmount());if(n<=0)return ChemicalStack.EMPTY;
        if(a.execute())setChemicalInTank(tank,old.copyWithAmount(old.getAmount()-n));return old.copyWithAmount(n);}
    static boolean transfer(ItemStack book,ItemStack hand,boolean outward){
        if(book==hand||hand.getCount()!=1)return false;var other=hand.getCapability(Capabilities.CHEMICAL.item());if(other==null)return false;
        var own=new MekBridge(i->book,1,()->{});IChemicalHandler from=outward?own:other,to=outward?other:own;
        for(int i=0;i<from.getChemicalTanks();i++){var possible=from.extractChemical(i,Integer.MAX_VALUE,Action.SIMULATE);long n=possible.getAmount()-to.insertChemical(possible,Action.SIMULATE).getAmount();
            if(n>0){var moved=from.extractChemical(i,n,Action.EXECUTE);var excess=to.insertChemical(moved,Action.EXECUTE);if(!excess.isEmpty())from.insertChemical(i,excess,Action.EXECUTE);return moved.getAmount()>excess.getAmount();}}
        return false;
    }
}
