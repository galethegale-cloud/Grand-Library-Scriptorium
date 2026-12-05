package dev.scriptorium;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;

final class WorkLedgerMenu extends AbstractContainerMenu {
    record Filter(int menu,String text) implements CustomPacketPayload {
        static final Type<Filter> TYPE=new Type<>(Scriptorium.id("work_filter"));
        static final StreamCodec<RegistryFriendlyByteBuf,Filter> CODEC=StreamCodec.ofMember((p,b)->{b.writeVarInt(p.menu);b.writeUtf(p.text,64);},b->new Filter(b.readVarInt(),b.readUtf(64)));
        public Type<Filter> type(){return TYPE;}
    }
    record Row(BinderyEntity desk,ItemKey key,ItemStack icon){}
    static final int ROWS=5, STRIDE=12;
    final SimpleContainer icons=new SimpleContainer(ROWS);
    final ContainerData data=new SimpleContainerData(3+ROWS*STRIDE);
    final LibraryIndex lib;
    final boolean jobs,remote;
    ItemStack compendium=ItemStack.EMPTY;
    List<Row> rows=List.of();
    String query="";
    long updated=Long.MIN_VALUE;
    static void open(Player p,ServerLevel l,BlockPos pos,boolean jobs,boolean remote) {
        p.openMenu(new SimpleMenuProvider((id,inv,who)->new WorkLedgerMenu(id,inv,new LibraryIndex(l,pos),jobs,remote),Component.literal(jobs?"Scribe's Ledger":"Master Index")));
    }
    WorkLedgerMenu(int id,Inventory inv){this(id,inv,null,false,false);}
    WorkLedgerMenu(int id,Inventory inv,LibraryIndex lib,boolean jobs,boolean remote) {
        super(Industrious.MENU.get(),id);this.lib=lib==null?null:lib.identity(inv.player.getUUID(),remote);this.jobs=jobs;this.remote=remote;
        for(int i=0;i<ROWS;i++)addSlot(new Slot(icons,i,14,48+i*24){public boolean mayPickup(Player p){return false;}public boolean mayPlace(ItemStack s){return false;}});
        addDataSlots(data);refresh();
    }
    boolean matches(ItemStack s){return s.getHoverName().getString().toLowerCase(Locale.ROOT).contains(query)||BuiltInRegistries.ITEM.getKey(s.getItem()).toString().contains(query);}
    void filter(Player p,String term){if(lib==null||!stillValid(p))return;query=term.strip().toLowerCase(Locale.ROOT);data.set(0,0);refresh();}
    void refresh(){
        if(lib==null)return;
        updated=lib.level.getGameTime();lib.refresh();
        var list=new ArrayList<Row>();
        for(var desk:lib.automation()){
            if(!desk.catalogue())continue;
            var entries=new LinkedHashMap<ItemKey,ItemStack>();
            for(var leaf:desk.recipes()) if(desk.accepts(leaf)) {var out=Patterns.output(leaf);entries.putIfAbsent(new ItemKey(out),out);}
            if(jobs){
                for(var key:desk.orders())entries.putIfAbsent(key,key.sample());
                if(desk.machine.active()){var out=desk.machine.product();entries.putIfAbsent(new ItemKey(out),out);}
            }
            for(var e:entries.entrySet()){
                boolean active=desk.machine.active()&&ItemStack.isSameItemSameComponents(e.getValue(),desk.machine.product());
                if(matches(e.getValue())&&(!jobs||active||desk.queued(e.getKey())>0))list.add(new Row(desk,e.getKey(),e.getValue()));
            }
        }
        list.sort(Comparator.comparing((Row r)->r.icon.getHoverName().getString(),String.CASE_INSENSITIVE_ORDER).thenComparing(r->r.desk.getBlockPos()));
        int pages=Math.max(1,(list.size()+ROWS-1)/ROWS),page=Math.clamp(data.get(0),0,pages-1);
        data.set(0,page);data.set(1,pages);data.set(2,jobs?1:0);
        rows=List.copyOf(list.subList(page*ROWS,Math.min((page+1)*ROWS,list.size())));
        for(int i=0;i<ROWS;i++){
            if(i>=rows.size()){icons.setItem(i,ItemStack.EMPTY);continue;}
            var row=rows.get(i);var d=row.desk;var pos=d.getBlockPos();int k=3+i*STRIDE;
            var icon=row.icon.copy();
            if(lib.isBranch(d))icon.update(net.minecraft.core.component.DataComponents.LORE,net.minecraft.world.item.component.ItemLore.EMPTY,
                lore->lore.withLineAdded(Component.literal(d.world().dimension().location().toString())));
            icons.setItem(i,icon);
            data.set(k,d.role());data.set(k+1,d.keeper==null?0:d.hasKeeper()?2:1);
            data.set(k+2,d.queued(row.key));data.set(k+3,d.machine.active()&&row.key.equals(new ItemKey(d.machine.product()))?d.machine.phase():0);
            setInt(k+4,(int)Math.min(Integer.MAX_VALUE,lib.count(row.key)));
            setInt(k+6,pos.getX());setInt(k+8,pos.getY());setInt(k+10,pos.getZ());
        }
    }
    private void setInt(int slot,int n){data.set(slot,n&65535);data.set(slot+1,n>>>16);}
    int getInt(int slot){return (data.get(slot)&65535)|(data.get(slot+1)<<16);}
    public void broadcastChanges(){if(lib!=null && lib.level.getGameTime()-updated>=10)refresh();super.broadcastChanges();}
    public boolean stillValid(Player p){
        if(lib==null)return true;
        if(!compendium.isEmpty()){
            return Compendium.carried(p,compendium)&&!Wandering.page(compendium,Wandering.Kind.ADMINISTRATION).isEmpty()
                &&Wireless.matches(compendium,lib)&&lib.level.hasChunkAt(lib.origin)&&lib.level.getBlockState(lib.origin).getBlock() instanceof CatalogueLectern&&lib.allows(Connections.REMOTE);
        }
        if(p.level()!=lib.level||!lib.level.hasChunkAt(lib.origin)||!ScribeTool.node(lib.level,lib.origin))return false;
        if(!remote)return p.canInteractWithBlock(lib.origin,4);
        return lib.allows(Connections.REMOTE)&&ScribeTool.canRead(p,lib.level,lib.origin);
    }
    public boolean clickMenuButton(Player p,int id){
        if(lib==null||!stillValid(p))return false;
        if(id==0||id==1){int page=data.get(0)+(id==0?-1:1);if(page<0||page>=data.get(1))return false;data.set(0,page);refresh();return true;}
        int i=id-2;if(i<0||i>=rows.size()||!p.mayBuild()||!lib.level.mayInteract(p,lib.origin))return false;
        var r=rows.get(i);lib.refresh();if(!lib.permits(r.desk,Connections.CRAFT)||!r.desk.world().mayInteract(p,r.desk.getBlockPos()))return false;
        boolean changed=jobs?r.desk.cancel(r.key,p,lib.permits(r.desk,Connections.EDIT)):r.desk.keeper!=null && r.desk.recipes().stream().anyMatch(s->r.desk.accepts(s)&&ItemStack.isSameItemSameComponents(Patterns.output(s),r.icon))&&r.desk.enqueue(r.key,p.getUUID(),lib);
        refresh();return changed;
    }
    public void clicked(int slot,int button,ClickType type,Player p){}
    public ItemStack quickMoveStack(Player p,int slot){return ItemStack.EMPTY;}
    public void removed(Player p){super.removed(p);if(lib!=null)lib.close();}
}
