package dev.scriptorium;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;

public final class AtlasMenu extends AbstractContainerMenu{
    final SimpleContainer visible=new SimpleContainer(2);final ContainerData state=new SimpleContainerData(5);
    final Inventory inventory;final ItemStack book;final LibraryIndex index;final ItemStack bag;final int socket;
    private long revision=-1;private int page=-1;
    static void open(Player p,ItemStack book,LibraryIndex index,ItemStack bag){open(p,book,index,bag,-1);}
    static void open(Player p,ItemStack book,LibraryIndex index,ItemStack bag,int socket){
        p.openMenu(new SimpleMenuProvider((n,inv,who)->new AtlasMenu(n,inv,book,index,bag,socket),index!=null?Component.translatable("block.scriptorium.cartographic_lectern"):book.getHoverName()));
    }
    public AtlasMenu(int id,Inventory inv){this(id,inv,ItemStack.EMPTY,null,null,-1);}
    AtlasMenu(int n,Inventory inv,ItemStack book,LibraryIndex index,ItemStack bag,int socket){
        super(Atlases.MENU.get(),n);this.inventory=inv;this.book=book;this.index=index==null?null:index.as(inv.player);this.bag=bag;this.socket=socket;
        for(int i=0;i<2;i++)addSlot(new Slot(visible,i,13+i*107,29){public boolean mayPickup(Player p){return false;}public boolean mayPlace(ItemStack s){return false;}});
        for(int i=0;i<36;i++)addSlot(new Slot(inv,i<27?i+9:i-27,34+(i%9)*18,i<27?171+18*(i/9):227){public boolean mayPickup(Player p){return book.isEmpty()||getItem()!=book;}});
        state.set(4,index==null?0:1);state.set(2,book.getItem() instanceof AtlasVolume a&&a.kind.equals("travel")?1:0);addDataSlots(state);
    }
    public boolean stillValid(Player p){if(index!=null)return DeskPages.local(index,p);
        if(bag!=null)return Compendium.carried(p,bag);return book.isEmpty()||p.getMainHandItem()==book||p.getOffhandItem()==book;}
    public ItemStack quickMoveStack(Player p,int n){if(n<2||n>=slots.size()||!stillValid(p)||state.get(2)==1)return ItemStack.EMPTY;var source=getSlot(n).getItem();if(!source.has(DataComponents.MAP_ID))return ItemStack.EMPTY;
        int put=index!=null?index.file(source):Atlases.insert(book,source,source.getCount(),false);if(put<=0)return ItemStack.EMPTY;var before=source.copy();source.shrink(put);getSlot(n).setChanged();commit();return before;}
    public void clicked(int slot,int button,ClickType type,Player p){if(slot>=0&&slot<2)return;super.clicked(slot,button,type,p);}
    private ListTag stops(){return Atlases.tag(book).getList("Stops",Tag.TAG_COMPOUND);}
    private void commit(){if(bag!=null&&socket>=0){
        var contents=NonNullList.withSize(Compendium.CHAPTER_START+Compendium.CHAPTER_SLOTS,ItemStack.EMPTY);
        bag.getOrDefault(DataComponents.CONTAINER,net.minecraft.world.item.component.ItemContainerContents.EMPTY).copyInto(contents);
        contents.set(Compendium.CHAPTER_START+socket,book.copy());bag.set(DataComponents.CONTAINER,net.minecraft.world.item.component.ItemContainerContents.fromItems(contents));}
        inventory.setChanged();revision=-1;
    }
    private void update(){
        if(!(inventory.player instanceof ServerPlayer p))return;long rev=index==null?0:index.refresh();if(page==state.get(0)&&revision==rev)return;
        var list=new ArrayList<ItemStack>();
        if(state.get(2)==1){for(var stop:stops()){var t=(CompoundTag)stop;var pos=BlockPos.of(t.getLong("Pos"));
            var line=new ItemStack(Items.PAPER);line.set(DataComponents.CUSTOM_NAME,Component.literal(t.getString("Dimension")+"  "+pos.getX()+", "+pos.getY()+", "+pos.getZ()));list.add(line);}}
        else if(index==null){for(var row:Atlases.pages(book))if(row.item().sample().has(DataComponents.MAP_ID))list.add(row.item().sample());}
        else {state.set(3,DeskPages.flags(index));for(var key:index.matching(""))if(key.sample().has(DataComponents.MAP_ID)&&index.count(key)>0)list.add(key.sample());}
        int width=state.get(2)==1?1:2,pages=Math.max(1,(list.size()+width-1)/width);
        page=Math.clamp(state.get(0),0,pages-1);state.set(0,page);state.set(1,pages);revision=rev;
        for(int i=0;i<2;i++){int ix=page*width+i;var v=i<width&&ix<list.size()?list.get(ix):ItemStack.EMPTY;visible.setItem(i,v.copy());
            var id=v.get(DataComponents.MAP_ID);if(id==null)continue;var data=MapItem.getSavedData(v,p.level());if(data==null)continue;
            var decorations=new ArrayList<net.minecraft.world.level.saveddata.maps.MapDecoration>();data.getDecorations().forEach(decorations::add);
            p.connection.send(new net.minecraft.network.protocol.game.ClientboundMapItemDataPacket(id,data.scale,data.locked,decorations,new MapItemSavedData.MapPatch(0,0,128,128,data.colors.clone())));
        }
    }
    @Override public void broadcastChanges(){update();super.broadcastChanges();}
    @Override public boolean clickMenuButton(Player who,int button){
        if(!(who instanceof ServerPlayer p)||!stillValid(p))return false;
        if(index!=null&&button>=70)return DeskPages.open(p,index,button);
        if((button==4||button==5)&&state.get(2)==0){int slot=button-4;var shown=visible.getItem(slot);if(!shown.has(DataComponents.MAP_ID)||p.getInventory().getFreeSlot()<0&&p.getInventory().getSlotWithRemainingSpace(shown)<0)return false;
            var key=new ItemKey(shown);var taken=index!=null?index.withdraw(key,1):Atlases.take(book,key,1,false);if(taken.isEmpty())return false;p.getInventory().placeItemBackInInventory(taken);commit();update();return true;}
        if(button==0||button==1){int n=state.get(0)+(button==0?-1:1);if(n<0||n>=state.get(1))return false;state.set(0,n);update();return true;}
        if(state.get(2)!=1)return false;var stops=stops();
        if(button==2){var pos=p.blockPosition();String dimension=p.level().dimension().location().toString();
            for(var el:stops){var t=(CompoundTag)el;if(t.getLong("Pos")==pos.asLong()&&dimension.equals(t.getString("Dimension")))return false;}
            if(stops.size()>=64*((Volume)book.getItem()).multiple())return false;var t=new CompoundTag();t.putLong("Pos",pos.asLong());t.putString("Dimension",dimension);stops.add(t);
            Atlases.edit(book,tag->tag.put("Stops",stops));commit();state.set(0,stops.size()-1);update();return true;
        }
        if(button!=3||page<0||page>=stops.size())return false;
        CompoundTag t=stops.getCompound(page);var id=ResourceLocation.tryParse(t.getString("Dimension"));if(id==null)return false;
        ServerLevel dest=p.getServer().getLevel(ResourceKey.create(Registries.DIMENSION,id));BlockPos pos=BlockPos.of(t.getLong("Pos"));if(dest==null||!dest.getWorldBorder().isWithinBounds(pos))return false;
        var fee=p.getInventory().items.stream().filter(s->s.is(NewContent.GNOSIS.get())).findFirst().orElse(ItemStack.EMPTY);
        if(fee.isEmpty()&&!p.getAbilities().instabuild){AtlasResearch.message(p,"Travel requires one Gnosis.");return false;}
        dest.getChunkAt(pos);
        var location=p.getBoundingBox().move(pos.getX()+.5-p.getX(),pos.getY()-p.getY(),pos.getZ()+.5-p.getZ());
        if(!dest.noCollision(null,location)||!dest.getFluidState(pos).isEmpty()||dest.getBlockState(pos.below()).getCollisionShape(dest,pos.below()).isEmpty()){
            AtlasResearch.message(p,"The marked landing is obstructed or has no floor.");return false;}
        p.closeContainer();p.teleportTo(dest,pos.getX()+.5,pos.getY(),pos.getZ()+.5,p.getYRot(),p.getXRot());fee.consume(1,p);return true;
    }
    @Override public void removed(Player p){super.removed(p);if(index!=null)index.close();}
}
