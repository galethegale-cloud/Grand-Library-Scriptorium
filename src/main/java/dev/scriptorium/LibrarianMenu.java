package dev.scriptorium;

import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;

final class LibrarianMenu extends AbstractContainerMenu {
    final GrandLibrarian librarian;
    final ContainerData data=new SimpleContainerData(16);
    final SimpleContainer preview=new SimpleContainer(1);
    private long scanned=Long.MIN_VALUE;

    LibrarianMenu(int id,Inventory i){this(id,i,null);}
    LibrarianMenu(int id,Inventory i,GrandLibrarian librarian){
        super(LibrarianChapter.REGISTER.get(),id);this.librarian=librarian;
        addSlot(new Slot(preview,0,164,36){
            public boolean mayPickup(Player player){return false;}
            public boolean mayPlace(ItemStack stack){return false;}
        });
        addDataSlots(data);update();
    }
    private void setLong(int offset,long n,int parts){for(int i=0;i<parts;i++)data.set(offset+i,(int)(n>>>(16*i))&65535);}
    private long readLong(int offset,int parts){long n=0;for(int i=0;i<parts;i++)n|=(data.get(offset+i)&65535L)<<(16*i);return n;}
    long stock(){return readLong(11,4);}
    int desired(){return (int)readLong(9,2);}
    void update(){
        if(librarian==null)return;
        scanned=librarian.level().getGameTime();var lib=librarian.library();
        data.set(0,lib==null?0:1);data.set(1,librarian.supervise?1:0);data.set(15,lib!=null&&lib.allows(Connections.EDIT)?1:0);
        preview.setItem(0,librarian.title.copy());setLong(9,librarian.desired,2);
        if(lib==null){for(int i=2;i<=8;i++)data.set(i,0);setLong(11,0,4);return;}
        var r=librarian.report(lib);
        int[] counts={r.shelves(),r.blankBooks(),r.emptyBays(),r.catalogues(),r.backlog(),r.missing(),r.idle()};
        for(int i=0;i<counts.length;i++)data.set(2+i,Math.min(32767,counts[i]));
        setLong(11,r.stock(),4);
    }
    public boolean stillValid(Player p){return librarian==null||librarian.controlled(p)&&p.level().mayInteract(p,librarian.blockPosition());}
    public boolean clickMenuButton(Player p,int id){
        if(librarian==null||!p.mayBuild()||!stillValid(p))return false;
        var lib=librarian.library();if(lib==null||!lib.allows(Connections.EDIT))return false;
        boolean ok=true;
        switch(id){
            case 0->librarian.supervise=!librarian.supervise;
            case 1->ok=librarian.supplyBlank(lib,false);
            case 2->ok=librarian.dispatch(lib,p);
            case 3->ok=librarian.replenish(lib,true);
            case 4->librarian.desired=Math.max(1,librarian.desired/2);
            case 5->librarian.desired=Math.min(65536,librarian.desired*2);
            case 6->{librarian.title=ItemStack.EMPTY;librarian.desired=1;}
            case 7->ok=librarian.assignVolume(lib);
            default->{return false;}
        }
        if(!ok)p.displayClientMessage(LibrarianChapter.tr("action_"+id),true);
        update();broadcastChanges();return ok;
    }
    public void broadcastChanges(){if(librarian!=null&&librarian.level().getGameTime()-scanned>=20)update();super.broadcastChanges();}
    public void clicked(int slot,int button,ClickType type,Player p){}
    public ItemStack quickMoveStack(Player player,int i){return ItemStack.EMPTY;}
}
