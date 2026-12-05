package dev.scriptorium;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;

final class ComfortMenu extends AbstractContainerMenu {
    static final int LOCKS=0,REGISTER=1,HISTORY=2,PINS=3,BILL=4,PORTABLE_BILL=5;
    private record Row(ItemStack item,String text){}
    final SimpleContainer rows=new SimpleContainer(6);
    final ContainerData data=new SimpleContainerData(6);
    final Player viewer;
    final LibraryIndex library;
    final int initial;
    int page;
    ComfortMenu(int id,Inventory inv){this(id,inv,null,REGISTER);}
    private ComfortMenu(int id,Inventory inv,LibraryIndex library,int initial){
        super(ScholarComfort.MENU.get(),id);this.viewer=inv.player;this.library=library;this.initial=initial;data.set(0,initial);
        for(int i=0;i<6;i++)addSlot(new Slot(rows,i,9,29+i*18){public boolean mayPlace(ItemStack s){return false;}public boolean mayPickup(Player p){return false;}});
        addDataSlots(data);if(library!=null||initial==PORTABLE_BILL)refresh();
    }
    static void open(Player p,BlockPos pos,int initial){
        if(p.level() instanceof ServerLevel level)p.openMenu(new SimpleMenuProvider((id,inv,who)->new ComfortMenu(id,inv,initial==PORTABLE_BILL?null:new LibraryIndex(level,pos).as(p),initial),
            Component.literal(switch(initial){case LOCKS->"Deposit Lectern";case HISTORY->"Chronicle of Transactions";case PINS->"Favourite Bookmarks";case BILL,PORTABLE_BILL->"Architect’s Index";default->"Library Register";})));
    }
    ItemStack architect(){return viewer.getMainHandItem().is(ScholarComfort.ARCHITECT.get())?viewer.getMainHandItem():viewer.getOffhandItem();}
    public boolean stillValid(Player p){
        if(p.level().isClientSide())return true;
        if(initial==PORTABLE_BILL)return architect().is(ScholarComfort.ARCHITECT.get());
        return library!=null&&p.level()==library.level&&library.level.hasChunkAt(library.origin)&&p.canInteractWithBlock(library.origin,4)
            &&library.level.getBlockState(library.origin).getBlock() instanceof LibraryBlock&&library.allows(Connections.VIEW);
    }
    private void refresh(){
        var entries=new ArrayList<Row>();int mode=data.get(0);if(library!=null)library.refresh();
        if(mode==LOCKS){
            long locks=ScholarComfort.locks(viewer);
            for(int i=0;i<36;i++){var item=viewer.getInventory().getItem(i);String area=i<9?"Hotbar "+(i+1):"Slot "+(i+1);
                entries.add(new Row(item.isEmpty()?new ItemStack(Items.PAPER):item,area+((locks&(1L<<i))!=0?" · locked":" · deposits")));}
        }else if(mode==REGISTER){
            long used=0,capacity=0;int books=0,empty=0;var resources=new TreeMap<String,long[]>();
            for(var shelf:library.shelvesFor(Connections.VIEW))for(int i=0;i<ShelfEntity.SLOTS;i++){
                var book=shelf.book(i);if(book.isEmpty())continue;books++;
                if(book.getItem() instanceof ResourceVolume v&&!v.infinite()){
                    var total=resources.computeIfAbsent(v.kind,k->new long[2]);total[0]+=v.amount(book);total[1]+=v.capacity();
                }
                if(book.getItem() instanceof StorageVolume&&!(book.getItem() instanceof EndlessItemVolume)){var row=StorageVolume.inscription(book);
                    if(row==null)empty++;else used+=row.count();var sample=row==null?new ItemStack(Items.STONE):row.item().sample();capacity+=StorageVolume.capacity(book,sample);}
            }
            entries.add(row(Scriptorium.SHELF.get().asItem(),library.shelfCount()+" connected shelves"));
            entries.add(row(Items.BOOK,books+" mounted volumes / books"));entries.add(row(Scriptorium.VOLUME.get(),empty+" unassigned item volumes"));
            entries.add(row(Items.CHEST,used+" / "+capacity+" ordinary item capacity"));entries.add(row(Items.LECTERN,Math.max(0,6*library.shelfCount()-books)+" vacant bays"));
            resources.forEach((kind,values)->entries.add(row(Items.WRITABLE_BOOK,kind+" · "+values[0]+" / "+values[1])));
            Map<ItemKey,Integer> floors=new LinkedHashMap<>();for(var r:library.registers)if(library.permits(r,Connections.VIEW))r.floors.forEach((k,v)->floors.merge(k,v,Math::max));
            for(var e:floors.entrySet())entries.add(new Row(e.getKey().sample(),"Keep "+e.getValue()+" · "+e.getKey().sample().getHoverName().getString()));
        }else if(mode==HISTORY){
            var register=library.localRegisters.stream().min(Comparator.comparingDouble((ComfortRegister r)->r.getBlockPos().distSqr(library.origin)).thenComparing(ComfortRegister::getBlockPos));
            var events=register.map(r->List.copyOf(r.recent)).orElseGet(List::of);
            for(var e:events){String actor=e.actor()==null?"automation":java.util.Optional.ofNullable(viewer.level().getServer().getPlayerList().getPlayer(e.actor())).map(p->p.getGameProfile().getName()).orElse(e.actor().toString().substring(0,8));
                entries.add(new Row(e.item(),e.action()+" "+e.amount()+" × "+e.item().getHoverName().getString()+" · "+actor+" · day "+(1+e.tick()/24000)));}
        }else if(mode==PINS){
            for(var key:ComfortTool.favourites(viewer))entries.add(new Row(key.sample(),library.count(key)+" × "+key.sample().getHoverName().getString()));
        }else{
            var bill=Atlases.tag(architect()).getCompound("Bill");
            for(String name:new TreeSet<>(bill.getAllKeys()))BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(name)).ifPresent(item->{
                var stack=new ItemStack(item);int n=bill.getInt(name);String detail=library==null?"":" · "+library.count(new ItemKey(stack))+" filed";
                entries.add(new Row(stack,n+" × "+stack.getHoverName().getString()+detail));
            });
        }
        int pages=Math.max(1,(entries.size()+5)/6);page=Math.clamp(page,0,pages-1);
        data.set(1,page);data.set(2,pages);data.set(3,entries.size());data.set(4,initial==REGISTER?1:0);
        for(int i=0;i<6;i++){int pos=page*6+i;if(pos>=entries.size()){rows.setItem(i,ItemStack.EMPTY);continue;}
            var e=entries.get(pos);var icon=e.item().copyWithCount(1);icon.set(DataComponents.CUSTOM_NAME,Component.literal(e.text()));rows.setItem(i,icon);}
    }
    private static Row row(Item item,String text){return new Row(new ItemStack(item),text);}
    public boolean clickMenuButton(Player p,int id){
        if(!stillValid(p)||library==null&&initial!=PORTABLE_BILL)return false;
        if(id==0)page--;else if(id==1)page++;else if(id>=10&&id<16&&data.get(0)==LOCKS)ScholarComfort.toggleLock(p,page*6+id-10);
        else if(id>=20&&id<=22&&initial==REGISTER){data.set(0,id==20?REGISTER:id==21?HISTORY:PINS);page=0;}else return false;
        refresh();return true;
    }
    public void broadcastChanges(){if(!viewer.level().isClientSide()&&viewer.level().getGameTime()%20==0&&stillValid(viewer))refresh();super.broadcastChanges();}
    public ItemStack quickMoveStack(Player p,int n){return ItemStack.EMPTY;}
    public void clicked(int n,int button,ClickType type,Player p){}
    public void removed(Player p){super.removed(p);if(library!=null)library.close();}
}
