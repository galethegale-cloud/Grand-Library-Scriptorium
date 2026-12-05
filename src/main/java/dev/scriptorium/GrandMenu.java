package dev.scriptorium;

import java.util.HashSet;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;

/** Controller dashboard, or the physical pattern slots on the shelf that was opened. */
final class GrandMenu extends AbstractContainerMenu {
    final int bays;
    final Inventory inventory;
    final ContainerData summary=new SimpleContainerData(14);
    final BlockPos origin;
    private final ServerLevel world;
    private final GrandRack rack;

    static void open(Player who,ServerLevel l,BlockPos p){
        int count=l.getBlockEntity(p) instanceof GrandRack r?r.books.size():0;
        who.openMenu(new SimpleMenuProvider((id,inv,player)->new GrandMenu(id,inv,count,p),l.getBlockState(p).getBlock().getName()),b->b.writeVarInt(count));
    }
    GrandMenu(int id,Inventory inv,int count,BlockPos pos){
        super(GrandScriptorium.MENU.get(),id);inventory=inv;bays=count;origin=pos;
        world=pos!=null&&inv.player.level() instanceof ServerLevel l?l:null;
        rack=world!=null&&world.getBlockEntity(pos) instanceof GrandRack r?r:null;
        if(count>0){
            var contents=new SimpleContainer(count){
                public ItemStack getItem(int i){return rack==null?super.getItem(i):rack.books.get(i);}
                public void setItem(int i,ItemStack s){if(rack==null)super.setItem(i,s);else{rack.books.set(i,s);rack.setChanged();}}
                public ItemStack removeItem(int i,int n){if(rack==null)return super.removeItem(i,n);var s=ContainerHelper.removeItem(rack.books,i,n);rack.setChanged();return s;}
                public ItemStack removeItemNoUpdate(int i){return rack==null?super.removeItemNoUpdate(i):rack.books.set(i,ItemStack.EMPTY);}
                public void setChanged(){if(rack!=null)rack.setChanged();else super.setChanged();}
            };
            for(int i=0;i<count;i++)addSlot(new Slot(contents,i,28+18*(i%9),37+18*(i/9)){
                public boolean mayPlace(ItemStack s){return GrandRack.accepts(s)&&editable(inventory.player);}
                public boolean mayPickup(Player p){return editable(p);}
            });
            for(int row=0;row<3;row++)for(int x=0;x<9;x++)addSlot(new Slot(inv,9+row*9+x,28+18*x,99+row*18));
            for(int x=0;x<9;x++)addSlot(new Slot(inv,x,28+18*x,157));
        }
        addDataSlots(summary);update();
    }
    private boolean editable(Player p){return world==null||p.mayBuild()&&world.mayInteract(p,origin)&&Connections.allowed(world,origin,p,Connections.EDIT);}
    public boolean stillValid(Player p){
        if(world==null)return true;
        if(p.level()!=world||!world.hasChunkAt(origin)||!p.canInteractWithBlock(origin,4))return false;
        var block=world.getBlockState(origin).getBlock();
        if(rack!=null)return world.getBlockEntity(origin)==rack;
        return block instanceof GrandPart||block instanceof GrandDeskBlock;
    }
    private void update(){
        if(world==null)return;
        var hall=GrandLayout.at(world,origin);var keepers=new HashSet<UUID>();int active=0,processing=0;
        for(var pos:hall.seats)if(world.getBlockEntity(pos) instanceof BinderyEntity desk){
            if(desk.assignedKeeper()!=null)keepers.add(desk.keeper);
            if(desk.machine.active()||desk.queued()>0||desk.filing.active())active++;
            if(desk.role()==6)processing++;
        }
        int mode=0;boolean canSwitch=false;
        if(world.getBlockState(origin).getBlock() instanceof GrandDeskBlock&&world.getBlockEntity(origin) instanceof BinderyEntity desk){
            mode=desk.role()==6?2:1;
            canSwitch=editable(inventory.player)&&desk.queued()==0&&!desk.machine.active()&&!desk.filing.active();
        }
        int[] values={hall.controllers,hall.shelves,hall.archives,hall.conduits,hall.desks.size(),hall.seats.size(),hall.capacity,
            hall.leaves(world).size(),keepers.size(),active,processing,hall.assembled()?1:0,mode,canSwitch?1:0};
        for(int i=0;i<values.length;i++)summary.set(i,Math.min(32767,values[i]));
    }
    public void broadcastChanges(){if(world!=null&&world.getGameTime()%10==0)update();super.broadcastChanges();}
    public boolean clickMenuButton(Player p,int id){
        if(world==null||!stillValid(p))return false;
        if(id==1&&world.getBlockEntity(origin) instanceof BinderyEntity desk){boolean done=GrandDeskBlock.toggle(world,desk,p);update();return done;}
        if(id!=0||!GrandLayout.at(world,origin).assembled())return false;
        p.openMenu(new SimpleMenuProvider((n,inv,who)->new OrderMenu(n,inv,new LibraryIndex(world,origin)),Component.translatable("grand.scriptorium.order_book")));return true;
    }
    public void clicked(int n,int btn,ClickType type,Player p){
        if(!stillValid(p)||bays==0||!editable(p))return;super.clicked(n,btn,type,p);
    }
    public ItemStack quickMoveStack(Player p,int slot){
        if(!stillValid(p)||!editable(p)||slot<0||slot>=slots.size())return ItemStack.EMPTY;
        var src=getSlot(slot);var stack=src.getItem();if(stack.isEmpty())return ItemStack.EMPTY;
        var prior=stack.copy();boolean ok=slot<bays?moveItemStackTo(stack,bays,slots.size(),true):GrandRack.accepts(stack)&&moveItemStackTo(stack,0,bays,false);
        if(!ok)return ItemStack.EMPTY;if(stack.isEmpty())src.set(ItemStack.EMPTY);else src.setChanged();src.onTake(p,stack);return prior;
    }
}
