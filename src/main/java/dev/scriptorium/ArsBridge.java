package dev.scriptorium;
import com.hollingsworth.arsnouveau.api.source.ISourceCap;
import com.hollingsworth.arsnouveau.setup.registry.CapabilityRegistry;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.InteractionResult;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import java.util.function.IntFunction;
final class ArsBridge implements ISourceCap {
    java.util.function.IntPredicate rights=bit->true;
    final IntFunction<ItemStack> books;final int count;final Runnable dirty;
    ArsBridge(IntFunction<ItemStack> b,int n,Runnable d){books=b;count=n;dirty=d;}
    static void register(RegisterCapabilitiesEvent e){e.registerBlockEntity(CapabilityRegistry.SOURCE_CAPABILITY,Scriptorium.SHELF_ENTITY.get(),(s,c)->{var cap=new ArsBridge(s::book,6,s::contentsChanged);cap.rights=s::automationAllows;return cap;});}
    int run(int op,int limit,boolean sim){if(!OptionalVolumes.enabled("source"))return 0;int total=0;
        for(int i=0;i<count;i++){var s=books.apply(i);if(!(s.getItem() instanceof OptionalResource v)||!v.kind.equals("source"))continue;
            int stored=v.amount(s);int n=switch(op){case 0->stored;case 1->v.capacity();case 2->Math.clamp(limit-total,0,Math.max(0,v.capacity()-stored));default->Math.clamp(limit-total,0,stored);};
            if(!sim&&n>0){v.set(s,stored+(op==2?n:-n));dirty.run();}total+=n;
        }return total;}
    public boolean canAcceptSource(int n){return receiveSource(n,true)==n;}
    public boolean canProvideSource(int n){return extractSource(n,true)==n;}
    public int getSource(){return run(0,0,true);}public int getSourceCapacity(){return run(1,0,true);}
    public int getMaxExtract(){return getSource();}public int getMaxReceive(){return Math.max(0,getSourceCapacity()-getSource());}
    public void setSource(int amount){int diff=amount-getSource();if(diff>0)receiveSource(diff,false);else if(diff<0)extractSource(-diff,false);}
    public void setMaxSource(int n){} // Capacity is determined by the installed bindings.
    public int receiveSource(int n,boolean sim){return rights.test(Connections.DEPOSIT)?run(2,n,sim):0;}public int extractSource(int n,boolean sim){return rights.test(Connections.WITHDRAW)?run(3,n,sim):0;}
    static InteractionResult onBlock(UseOnContext c){
        var target=c.getLevel().getCapability(CapabilityRegistry.SOURCE_CAPABILITY,c.getClickedPos(),c.getClickedFace());if(target==null)return InteractionResult.PASS;
        if(!c.getLevel().isClientSide()){var own=new ArsBridge(i->c.getItemInHand(),1,()->{});boolean out=c.getPlayer().isShiftKeyDown();ISourceCap from=out?own:target,to=out?target:own;
            int n=to.receiveSource(from.extractSource(Integer.MAX_VALUE,true),true);if(n>0){int moved=from.extractSource(n,false);int accepted=to.receiveSource(moved,false);if(accepted<moved)from.receiveSource(moved-accepted,false);}}
        return InteractionResult.sidedSuccess(c.getLevel().isClientSide());
    }
}
