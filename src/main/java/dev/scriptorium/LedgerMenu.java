package dev.scriptorium;
import java.util.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.BlockPos;

public final class LedgerMenu extends AbstractContainerMenu {
    record Entry(ShelfEntity shelf,int bay,ItemStack identity,AppendixTank external){}
    final LibraryIndex index;private final SimpleContainer icons=new SimpleContainer(6);
    final ContainerData nav=new SimpleContainerData(3);
    private List<Entry> visible=List.of();private long last=-1;private boolean hadTanks;
    public LedgerMenu(int id,Inventory inv){this(id,inv,null);}
    LedgerMenu(int id,Inventory inv,LibraryIndex index){
        super(Volumes.MENU.get(),id);this.index=index==null?null:index.as(inv.player);
        for(int i=0;i<6;i++)addSlot(new Slot(icons,i,12,29+23*i){
            @Override public boolean mayPickup(Player p){return false;}@Override public boolean mayPlace(ItemStack s){return false;}
        });
        for(int i=0;i<9;i++)addSlot(new Slot(inv,i,15+18*i,188));
        addDataSlots(nav);
    }
    @Override public boolean stillValid(Player p){return DeskPages.local(index,p);}
    @Override public ItemStack quickMoveStack(Player p,int n){return ItemStack.EMPTY;}
    void update(){
        if(index==null)return;long v=index.refresh();nav.set(2,DeskPages.flags(index));var tanks=index.external.tanks();
        if(v==last && tanks.isEmpty() && !hadTanks)return;
        hadTanks=!tanks.isEmpty();last=v;
        List<Entry> all=new ArrayList<>();for(var shelf:index.connectedShelves())for(int i=0;i<6;i++){
            var book=shelf.book(i);if(book.getItem() instanceof Volume vol && vol.ledger())all.add(new Entry(shelf,i,book,null));}
        for(var e:tanks.entrySet()) for(int i=0;i<e.getValue().getTanks();i++) {
            var tank=new AppendixTank(e.getKey(),i,e.getValue().getFluidInTank(i).copy(),e.getValue().getTankCapacity(i));
            all.add(new Entry(null,i,tank.icon(),tank));
        }
        int pages=Math.max(1,(all.size()+5)/6);nav.set(1,pages);nav.set(0,Math.min(nav.get(0),pages-1));
        visible=List.copyOf(all.subList(6*nav.get(0),Math.min(all.size(),6*nav.get(0)+6)));
        for(int i=0;i<6;i++)icons.setItem(i,i<visible.size()?visible.get(i).identity.copy():ItemStack.EMPTY);
    }
    @Override public void broadcastChanges(){update();super.broadcastChanges();}
    @Override public void clicked(int slot,int button,ClickType type,Player p){if(slot>=0&&slot<6)return;super.clicked(slot,button,type,p);}
    @Override public boolean clickMenuButton(Player p,int id){
        if(index==null||!stillValid(p))return false;if(id>=70)return DeskPages.open(p,index,id);
        if(id==0||id==1){int next=nav.get(0)+(id==0?-1:1);if(next<0||next>=nav.get(1))return false;nav.set(0,next);last=-1;update();return true;}
        int row=(id-2)/2;if(id<2||row>=visible.size())return false;
        Entry e=visible.get(row);int required=(id&1)==1?Connections.WITHDRAW:Connections.DEPOSIT;
        if(!index.allows(required))return false;
        if(e.external!=null) {
            boolean moved=e.external.transfer(index.external.tanks(required).get(e.external.face()),p,(id&1)==1);
            if(!moved) Bookmarker.message(p,"transfer_failed");
            last=-1;update();return moved;
        }
        if(!index.permits(e.shelf,required)||e.shelf.book(e.bay)!=e.identity)return false;
        if(((Volume)e.identity.getItem()).transfer(e.identity,p,(id&1)==1)){e.shelf.contentsChanged();return true;}
        Bookmarker.message(p,"transfer_failed");return false;
    }
    @Override public void removed(Player p){super.removed(p);if(index!=null)index.close();}
}
