package dev.scriptorium;
import java.util.*;
import net.minecraft.network.chat.Component;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;
final class OrderMenu extends AbstractContainerMenu {
    final LibraryIndex index;final SimpleContainer icons=new SimpleContainer(6);final ContainerData state=new SimpleContainerData(9);boolean initialized;
    static void open(Player p,LibraryIndex lib){p.openMenu(new SimpleMenuProvider((n,i,who)->new OrderMenu(n,i,lib),Component.literal("Combiner Catalogue")));}
    OrderMenu(int n,Inventory i){this(n,i,null);}
    OrderMenu(int n,Inventory inv,LibraryIndex lib){super(Bindery.ORDERS.get(),n);index=lib==null?null:lib.as(inv.player);
        for(int j=0;j<6;j++)addSlot(new Slot(icons,j,13,29+20*j){public boolean mayPlace(ItemStack s){return false;}public boolean mayPickup(Player p){return false;}});
        addDataSlots(state);}
    private int queued(ItemKey key){
        long ordinary=index.automation().stream().mapToLong(d->d.queued(key)).sum();
        long magical=index.magical.stream().filter(s->index.permits(s,Connections.CRAFT)).flatMap(s->s.pending(index).stream()).filter(job->key.equals(new ItemKey(job.target))).count();
        return (int)Math.min(32767,ordinary+magical);
    }
    void update(){if(index==null)return;state.set(2,DeskPages.flags(index));var sys=new LibraryCrafting(index);var products=sys.products();var keys=List.copyOf(products.keySet());
        int pages=Math.max(1,(keys.size()+5)/6);int page=Math.clamp(state.get(0),0,pages-1);state.set(0,page);state.set(1,pages);
        for(int i=0;i<6;i++){int row=page*6+i;state.set(3+i,row<keys.size()?queued(keys.get(row)):0);icons.setItem(i,row<keys.size()?products.get(keys.get(row)):ItemStack.EMPTY);}initialized=true;}
    public void broadcastChanges(){if(!initialized||(index!=null&&index.level.getGameTime()%20==0))update();super.broadcastChanges();}
    public boolean stillValid(Player p){return index==null||p.level()==index.level&&index.level.hasChunkAt(index.origin)&&p.canInteractWithBlock(index.origin,4)&&index.level.getBlockState(index.origin).getBlock() instanceof LibraryBlock;}
    public ItemStack quickMoveStack(Player p,int i){return ItemStack.EMPTY;}public void clicked(int n,int b,ClickType t,Player p){}
    public boolean clickMenuButton(Player p,int id){if(index==null||!stillValid(p))return false;
        if(id>=70)return DeskPages.open(p,index,id);if(id<2&&id>=0){int n=state.get(0)+(id==0?-1:1);if(n<0||n>=state.get(1))return false;state.set(0,n);update();return true;}
        if(id>=8&&id<14){
            var icon=icons.getItem(id-8);if(icon.isEmpty())return false;
            var key=new ItemKey(icon);
            var desk=index.automation().stream().filter(d->index.permits(d,Connections.CRAFT)&&d.canCancel(key,p,index.permits(d,Connections.EDIT))).min(java.util.Comparator.comparingLong(d->d.oldest(key))).orElse(null);
            boolean result=desk!=null?desk.cancel(key,p,index.permits(desk,Connections.EDIT)):index.magical.stream().anyMatch(st->st.cancelOrder(index,key,p));update();return result;
        }
        int i=id-2;if(i<0||i>=6||icons.getItem(i).isEmpty())return false;boolean ok=new LibraryCrafting(index).enqueue(new ItemKey(icons.getItem(i)),p.getUUID());
        AtlasResearch.message(p,ok?"Crafting order queued.":"The catalogue has no available order slot or assignment.");return ok;}
    public void removed(Player p){super.removed(p);if(index!=null)index.close();}
}
