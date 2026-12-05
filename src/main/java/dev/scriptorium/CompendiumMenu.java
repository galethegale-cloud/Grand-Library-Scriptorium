package dev.scriptorium;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;

public final class CompendiumMenu extends AbstractContainerMenu {
    static final int PAGE=36, SOCKETS=Compendium.CHAPTER_SLOTS, PLAYER=PAGE+SOCKETS;
    private final ItemStack book;
    private final Inventory inv;
    private final ContainerData view;
    private final NonNullList<ItemStack> contents=NonNullList.withSize(Compendium.CHAPTER_START+SOCKETS,ItemStack.EMPTY);
    private final SimpleContainer display=new SimpleContainer(PLAYER);
    private boolean syncing;
    final ChapterWing chapters;
    final ArchiveSession archive;
    CatalogueMenu wirelessMenu;
    AtlasMenu travelMenu;
    CataloguePackets.Page remotePage;
    ItemStack chapterStack(){int slot=travelSlot();return slot<0||slot>=SOCKETS?ItemStack.EMPTY:getSlot(PAGE+slot).getItem();}
    int travelSlot(){return view.get(5)-1;}
    int travelPage(){return view.get(6);}
    private void releaseWing(){archive.close();if(wirelessMenu!=null){wirelessMenu.index.close();wirelessMenu=null;}travelMenu=null;}
    void fileCursor(Player p){if(wing()!=7||wirelessMenu==null||!wirelessMenu.stillValid(p))return;
        var held=getCarried();held.shrink(wirelessMenu.deposit(p,held));broadcastChanges();}

    public CompendiumMenu(int id,Inventory inv){this(id,inv,ItemStack.EMPTY);}
    CompendiumMenu(int id,Inventory inv,ItemStack book){
        super(NewContent.BAG_MENU.get(),id);this.book=book;this.inv=inv;
        archive=new ArchiveSession(inv.player,book);addDataSlots(archive.wireData);
        view=new SimpleContainerData(8);addDataSlots(view);
        if(book.getItem() instanceof Compendium b){view.set(1,Compendium.SIZES[b.tier]);book.getOrDefault(DataComponents.CONTAINER,ItemContainerContents.EMPTY).copyInto(contents);}
        view.set(2,Wireless.enabled(book)?1:0);
        loadPage();
        display.addListener(container->write());
        for(int i=0;i<PAGE;i++){final int local=i;
            addSlot(new Slot(display,i,35+18*(i%9),40+18*(i/9)){
                @Override public boolean mayPlace(ItemStack s){return active(local) && !(s.getItem() instanceof Compendium);}
                @Override public boolean isActive(){return active(local);}
            });
        }
        for(int i=0;i<SOCKETS;i++){final int which=i;
            addSlot(new Slot(display,PAGE+i,i<4?8:205,40+18*(i%4)){
                @Override public boolean mayPlace(ItemStack s){
                    if(!isUpgrade(s))return false;
                    for(int j=0;j<SOCKETS;j++)if(j!=which && ItemStack.isSameItem(display.getItem(PAGE+j),s))return false;
                    return true;
                }
                @Override public int getMaxStackSize(){return 1;}
            });
        }
        for(int i=0;i<36;i++){
            int slot=i<27?i+9:i-27;
            addSlot(new Slot(inv,slot,35+18*(i%9),i<27?142+18*(i/9):200){
                @Override public boolean mayPickup(Player p){return book.isEmpty() || getItem()!=book;}
            });
        }
        chapters=new ChapterWing(this,inv);
    }
    void addWingSlot(Slot s){addSlot(s);}
    int wing(){return view.get(3);}
    int stonePage(){return view.get(4);}
    @Override public void slotsChanged(Container c){super.slotsChanged(c);if(chapters!=null&&c==chapters.grid)chapters.updateCraft();}
    private void selectWing(Player p,int kind){
        if(kind==wing())return;
        chapters.clear(p,wing());releaseWing();view.set(3,kind);view.set(4,0);broadcastChanges();
    }
    private boolean mounted(int kind){if(kind>=9)return Wandering.Kind.of(kind)!=null&&Wandering.Kind.item(chapterStack())==Wandering.Kind.of(kind);if(kind==8)return wireless();if(kind==7)return wirelessMenu!=null&&wirelessMenu.category!=null?Wandering.Kind.item(chapterStack())==Wandering.Kind.CLASSIFICATION:wireless();if(kind==6){int i=travelSlot();return i>=0&&i<SOCKETS&&display.getItem(PAGE+i).getItem() instanceof AtlasVolume v&&v.kind.equals("travel");}for(int i=0;i<SOCKETS;i++)if(ChapterWing.NAMES.get(kind).equals(NewContent.chapter(display.getItem(PAGE+i))))return true;return false;}
    @Override public void broadcastChanges(){
        if(!book.isEmpty()&&wing()>0&&(!mounted(wing())||wirelessMenu!=null&&!wirelessMenu.stillValid(inv.player))){chapters.clear(inv.player,wing());releaseWing();view.set(3,0);view.set(4,0);}
        if(wirelessMenu!=null){
            wirelessMenu.broadcastChanges();
            view.set(7,wirelessMenu.index.archiveDesk()!=null?1:0);
        }
        if(wing()==8 && archive.index!=null){
            archive.update();
            if(!archiveAvailable()){releaseWing();view.set(3,0);}
        }
        if(travelMenu!=null){travelMenu.broadcastChanges();view.set(6,travelMenu.state.get(0));}
        if(chapters!=null&&wing()==2)view.set(4,Math.min(stonePage(),Math.max(0,(chapters.cutter.getNumRecipes()-1)/9)));
        super.broadcastChanges();
    }
    @Override public boolean canDragTo(Slot slot){return slot.isActive()&&super.canDragTo(slot);}
    @Override public boolean canTakeItemForPickAll(ItemStack s,Slot slot){
        return slot.isActive()&&(slot.index<ChapterWing.FIRST||wing()>0&&(wing()>=5||slot.index!=chapters.output[wing()]))&&super.canTakeItemForPickAll(s,slot);
    }
    @Override public void removed(Player p){if(!book.isEmpty())chapters.clear(p,wing());releaseWing();super.removed(p);}
    static boolean isUpgrade(ItemStack s){return !NewContent.chapter(s).isEmpty()||s.getItem() instanceof AtlasVolume v&&v.kind.equals("travel");}
    boolean archiveListed(){return view.get(7)==1;}
    boolean archiveAvailable(){
        var index=archive.index;
        if(wing()!=8 || index==null || !wireless() || !index.level.hasChunkAt(index.origin))return false;
        index.refresh();
        return index.allows(Connections.REMOTE) && index.archiveDesk()!=null && index.level.getBlockState(index.origin).getBlock() instanceof CatalogueLectern;
    }
    boolean wireless(){return view.get(2)==1;}
    int page(){return view.get(0);}
    int pages(){return Math.max(1,(view.get(1)+PAGE-1)/PAGE);}
    boolean active(int i){return page()*PAGE+i<view.get(1);}
    private void loadPage(){
        syncing=true;
        for(int i=0;i<PAGE;i++)display.setItem(i,active(i)?contents.get(page()*PAGE+i):ItemStack.EMPTY);
        for(int i=0;i<SOCKETS;i++)display.setItem(PAGE+i,contents.get(Compendium.CHAPTER_START+i));
        syncing=false;
    }
    private void write(){
        if(syncing || book.isEmpty())return;
        for(int i=0;i<PAGE;i++)if(active(i))contents.set(page()*PAGE+i,display.getItem(i));
        for(int i=0;i<SOCKETS;i++)contents.set(Compendium.CHAPTER_START+i,display.getItem(PAGE+i));
        book.set(DataComponents.CONTAINER,ItemContainerContents.fromItems(contents));inv.setChanged();
    }
    @Override public boolean stillValid(Player p){return book.isEmpty() || Compendium.carried(p,book);}
    @Override public void clicked(int slot,int button,ClickType type,Player p){
        if(!book.isEmpty() && ((!stillValid(p)) || type==ClickType.SWAP && button>=0 && button<=40 && p.getInventory().getItem(button)==book))return;
        if(slot>=ChapterWing.FIRST&&(slot>=slots.size()||!getSlot(slot).isActive()))return;
        super.clicked(slot,button,type,p);
    }
    @Override public ItemStack quickMoveStack(Player p,int n){
        if(book.isEmpty() || !stillValid(p) || n<0 || n>=slots.size())return ItemStack.EMPTY;
        if(n>=ChapterWing.FIRST){
            var slot=getSlot(n);if(!slot.isActive()||!slot.hasItem()||!slot.mayPickup(p))return ItemStack.EMPTY;
            ItemStack before=slot.getItem().copy();int room=0;
            for(int i=0;i<ChapterWing.FIRST;i++){var dest=getSlot(i);if((i>=PAGE&&i<PLAYER)||!dest.isActive()||!dest.mayPlace(before))continue;
                var stack=dest.getItem();if(stack.isEmpty()||ItemStack.isSameItemSameComponents(stack,before))room+=Math.max(0,dest.getMaxStackSize(before)-stack.getCount());}
            if(room<before.getCount())return ItemStack.EMPTY;
            var taken=slot.remove(before.getCount());slot.onTake(p,taken);
            moveItemStackTo(taken,0,Math.min(PAGE,view.get(1)-page()*PAGE),false);
            if(!taken.isEmpty())moveItemStackTo(taken,PLAYER,ChapterWing.FIRST,true);
            if(!taken.isEmpty())p.getInventory().placeItemBackInInventory(taken);
            slot.setChanged();write();return before;
        }
        Slot slot=getSlot(n);ItemStack live=slot.getItem();if(live.isEmpty()||live==book)return ItemStack.EMPTY;
        ItemStack before=live.copy();boolean moved;
        if(n<PLAYER)moved=moveItemStackTo(live,PLAYER,PLAYER+36,true);
        else if(isUpgrade(live) && moveItemStackTo(live,PAGE,PLAYER,false))moved=true;
        else moved=!(live.getItem() instanceof Compendium) && moveItemStackTo(live,0,Math.min(PAGE,view.get(1)-page()*PAGE),false);
        if(!moved)return ItemStack.EMPTY;if(live.isEmpty())slot.setByPlayer(ItemStack.EMPTY);else slot.setChanged();write();return before;
    }
    private boolean chapterAction(Player p,int action){
        var chapter=chapterStack();var k=Wandering.Kind.item(chapter);if(k==null||k.wing()!=wing()||p.isSpectator())return false;
        int limit=switch(k){case REPLENISHMENT,MENDING->9;case EQUIPMENT->2;case CLASSIFICATION->4;default->1;};
        int sel=Wandering.selection(chapter,limit);
        if(action==0&&limit>1){Atlases.edit(chapter,t->t.putInt("Selection",(sel+1)%limit));return true;}
        if(action==1&&(k==Wandering.Kind.REPLENISHMENT||k==Wandering.Kind.COLLECTION||k==Wandering.Kind.CONSTRUCTION)){
            boolean next=!Wandering.enabled(chapter);Atlases.edit(chapter,t->t.putBoolean("Active",next));return true;
        }
        if(k==Wandering.Kind.REPLENISHMENT&&action==2)return Wandering.remember(chapter,"Slot"+sel,inv.getItem(sel),p);
        if(k==Wandering.Kind.EQUIPMENT&&action==2){boolean done=Wandering.swapGear(chapter,p);if(!done)Wandering.tell(p,"gear_blocked");return done;}
        if(k==Wandering.Kind.CLASSIFICATION){
            if(action>=5&&action<=8){Atlases.edit(chapter,t->t.putInt("Selection",action-5));return true;}
            var held=getCarried().isEmpty()?p.getOffhandItem():getCarried();
            if(action==2)return Wandering.mark(chapter,held,p);
            if(action==3){
                if(!held.has(net.minecraft.core.component.DataComponents.CUSTOM_NAME)){Wandering.tell(p,"rename_hint");return false;}
                String name=held.getHoverName().getString();Atlases.edit(chapter,t->t.putString("Tab"+sel,name.substring(0,Math.min(24,name.length()))));return true;
            }
        }
        if(!(p instanceof net.minecraft.server.level.ServerPlayer sp))return false;
        try(var lib=Wireless.utilityIndex(p,book,false)){
            if(lib==null)return false;
            switch(k){
                case REPLENISHMENT->{if(action==3)return Wandering.restock(lib,p,book,chapter)>0;}
                case COLLECTION->{if(action==2)return Wandering.collect(lib,p,book)>0;}
                case RETURN->{if(action==2)return Wandering.goHome(lib,sp);}
                case MENDING->{if(action==2){boolean moved=Wandering.repair(lib,p,inv.getItem(sel));if(!moved)Wandering.tell(p,"repair_hint");return moved;}}
                case ADMINISTRATION->{
                    if(action==2||action==3){Wandering.openLedger(sp,book,lib,action==2);return true;}
                    if(action==4||action==5)return Wandering.managePattern(lib,sp,book,getCarried().isEmpty()?p.getOffhandItem():getCarried(),action==5);
                }
                case CLASSIFICATION->{if(action==4){
                    var keys=Wandering.members(chapter,sel,p);var index=new LibraryIndex(lib.level,lib.origin).identity(p.getUUID(),true);
                    selectWing(p,0);wirelessMenu=new CatalogueMenu(containerId,inv,index);wirelessMenu.wirelessBook=book;wirelessMenu.category=keys;
                    view.set(3,7);broadcastChanges();return true;
                }}
                default->{}
            }
        }return false;
    }
    @Override public boolean clickMenuButton(Player p,int button){
        if(book.isEmpty()||!stillValid(p))return false;
        if(wing()>=9 && button>=90&&button<=98){boolean ok=chapterAction(p,button-90);if(ok){write();broadcastChanges();}return ok;}
        if(button==0||button==1){int target=page()+(button==0?-1:1);if(target<0||target>=pages())return false;write();view.set(0,target);loadPage();broadcastChanges();return true;}
        if(button==2){selectWing(p,0);return true;}
        if(wing()==2&&button>=30&&button<=40){
            if(button<32){int page=stonePage()+(button==30?-1:1);if(page<0||page*9>=chapters.cutter.getNumRecipes())return false;view.set(4,page);return true;}
            int recipe=stonePage()*9+button-32;if(recipe>=chapters.cutter.getNumRecipes())return false;
            return chapters.cutter.clickMenuButton(p,recipe);
        }
        if(button==63 && wing()==7 && wirelessMenu!=null && wirelessMenu.stillValid(p)){
            var index=Wireless.pairedIndex(p,book);
            if(index==null)return false;
            index.refresh();
            if(index.archiveDesk()==null){index.close();return false;}
            selectWing(p,8);archive.connect(index);broadcastChanges();return true;
        }
        if(wing()==8 && button>=80)return archiveAvailable() && archive.control(button);
        if(button==20){
            if(wing()==7){selectWing(p,0);return true;}
            var index=Wireless.pairedIndex(p,book);if(index==null)return false;
            selectWing(p,7);wirelessMenu=new CatalogueMenu(containerId,inv,index);wirelessMenu.wirelessBook=book;broadcastChanges();return true;
        }
        if(button>=50&&button<=53&&wing()==6&&travelMenu!=null){boolean done=travelMenu.clickMenuButton(p,button-50);if(done){write();broadcastChanges();}return done;}
        if(wing()==7&&wirelessMenu!=null){if(button==62){fileCursor(p);return true;}if(button==60||button==61)return wirelessMenu.clickMenuButton(p,button-60);}
        int slot=button-10;if(slot<0||slot>=SOCKETS)return false;
        var mounted=display.getItem(PAGE+slot);
        if(mounted.getItem() instanceof AtlasVolume v&&v.kind.equals("travel")){if(wing()==6&&travelSlot()==slot){selectWing(p,0);return true;}
            view.set(5,slot+1);selectWing(p,6);travelMenu=new AtlasMenu(containerId,inv,mounted,null,book,-1);broadcastChanges();return true;}
        var utility=Wandering.Kind.item(mounted);if(utility!=null){view.set(5,slot+1);selectWing(p,wing()==utility.wing()?0:utility.wing());return true;}
        String chapter=NewContent.chapter(display.getItem(PAGE+slot));
        int kind=ChapterWing.NAMES.indexOf(chapter);if(kind<=0)return false;
        selectWing(p,wing()==kind?0:kind);return true;
    }
}
