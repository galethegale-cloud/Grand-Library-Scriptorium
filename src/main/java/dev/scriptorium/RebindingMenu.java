package dev.scriptorium;

import java.util.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;

final class RebindingMenu extends AbstractContainerMenu {
    private static final List<String> KEYS=List.of("Specimen","Subject","Title","Drops","Wool","Elapsed","Next","Sapling","Stops","School","Chemical");
    final SimpleContainer books=new SimpleContainer(2);
    private final ContainerLevelAccess access;
    RebindingMenu(int id,Inventory inv) { this(id,inv,ContainerLevelAccess.NULL); }
    RebindingMenu(int id,Inventory inv,ContainerLevelAccess access) {
        super(Archivist.MENU.get(),id);this.access=access;
        for(int i=0;i<2;i++) addSlot(new Slot(books,i,40+i*88,36) {
            @Override public boolean mayPlace(ItemStack s) { return supported(s); }
        });
        for(int r=0;r<3;r++) for(int c=0;c<9;c++) addSlot(new Slot(inv,9+r*9+c,9+c*18,98+r*18));
        for(int c=0;c<9;c++) addSlot(new Slot(inv,c,9+c*18,156));
    }
    static boolean supported(ItemStack s) {
        return s.getItem() instanceof Volume v && Volumes.TYPES.containsKey(v.kind) && OptionalVolumes.enabled(v.kind)
            && !(v instanceof EndlessItemVolume) && !(v instanceof EndlessFluidVolume);
    }
    @Override public boolean stillValid(Player p) { return stillValid(access,p,Archivist.TABLE.get()); }
    private static List<net.minecraft.core.component.DataComponentType<?>> payloadComponents() {
        return List.of(Scriptorium.INSCRIPTION.get(),Volumes.AMOUNT.get(),Volumes.FLUID_KEY.get(),Atlases.PAGES.get());
    }
    private static <T> void copyComponent(net.minecraft.core.component.DataComponentType<T> type,ItemStack from,ItemStack to) {
        var value=from.get(type);
        if(value==null) to.remove(type); else to.set(type,value);
    }
    private static ItemStack payload(ItemStack book) {
        var result=new ItemStack(book.getItem());
        for(var type:payloadComponents()) copyComponent(type,book,result);
        var existing=Atlases.tag(book);var data=new CompoundTag();
        for(var k:KEYS) if(existing.contains(k)) data.put(k,existing.get(k).copy());
        if(!data.isEmpty()) result.set(DataComponents.CUSTOM_DATA,CustomData.of(data));
        return result;
    }
    private static ItemStack withPayload(ItemStack original,ItemStack data) {
        var result=original.copy();
        for(var type:payloadComponents()) copyComponent(type,data,result);
        var tag=Atlases.tag(result);var content=Atlases.tag(data);
        for(var k:KEYS) {tag.remove(k);if(content.contains(k)) tag.put(k,content.get(k).copy());}
        if(tag.isEmpty()) result.remove(DataComponents.CUSTOM_DATA); else result.set(DataComponents.CUSTOM_DATA,CustomData.of(tag));
        return result;
    }
    static ItemStack transfer(ItemStack source,ItemStack dest) {
        if(!supported(source) || !supported(dest)) return ItemStack.EMPTY;
        var a=(Volume)source.getItem();var b=(Volume)dest.getItem();
        if(!a.kind.equals(b.kind)) return ItemStack.EMPTY;
        if(IndexingBookmark.reserved(dest) && IndexingBookmark.filter(dest).isEmpty()) return ItemStack.EMPTY;
        var from=payload(source);
        if(!IndexingBookmark.filter(dest).isEmpty() && b instanceof AtlasVolume &&
            Atlases.pages(from).stream().anyMatch(row -> !IndexingBookmark.accepts(dest,row.item().sample())))return ItemStack.EMPTY;
        if(!IndexingBookmark.filter(dest).isEmpty() && b instanceof CompactionVolume && CompactionVolume.balance(from)>0 &&
            CompactionVolume.forms(from).stream().noneMatch(row -> IndexingBookmark.accepts(dest,row.item().sample())))return ItemStack.EMPTY;
        if(ItemStack.isSameItemSameComponents(from,new ItemStack(a))) return ItemStack.EMPTY;
        var combined=b.combine(List.of(payload(dest),from),b);
        if(combined.isEmpty()) return ItemStack.EMPTY;
        if(b instanceof StorageVolume && StorageVolume.inscription(combined)!=null &&
            !IndexingBookmark.accepts(dest,StorageVolume.inscription(combined).item().sample())) return ItemStack.EMPTY;
        if(b instanceof ResourceVolume v && v.kind.equals("fluid") && !v.fluid(combined).isEmpty() &&
            !IndexingBookmark.acceptsFluid(dest,v.fluid(combined))) return ItemStack.EMPTY;
        return withPayload(dest,combined);
    }
    static Item catalyst(int tier) { return tier==0?Items.DIAMOND:tier==1?Items.DIAMOND_BLOCK:Items.NETHERITE_INGOT; }
    private boolean upgrade(Player player,ItemStack source) {
        if(!supported(source)) return false;
        var vol=(Volume)source.getItem();if(vol.tier>=3) return false;
        var inventory=player.getInventory();
        var costs=new LinkedHashMap<Integer,Integer>();
        int blanks=3, gnosis=1, material=1;
        var pristine=new ItemStack(vol);
        for(int i=0;i<36;i++) {
            var s=inventory.getItem(i); int take=0;
            if(blanks>0 && ItemStack.isSameItemSameComponents(s,pristine)) {take=Math.min(s.getCount(),blanks);blanks-=take;}
            else if(gnosis>0 && s.is(NewContent.GNOSIS.get())) {take=1;gnosis--;}
            else if(material>0 && s.is(catalyst(vol.tier))) {take=1;material--;}
            if(take>0) costs.put(i,take);
        }
        if(!player.hasInfiniteMaterials() && blanks+gnosis+material!=0) return false;
        var upgraded=source.transmuteCopy(Volumes.at(vol.kind,vol.tier+1),1);
        if(!player.hasInfiniteMaterials()) costs.forEach(inventory::removeItem);
        books.setItem(0,upgraded);
        return true;
    }
    @Override public boolean clickMenuButton(Player player,int id) {
        if(!stillValid(player) || player.level().isClientSide()) return false;
        var source=books.getItem(0);
        if(id==1 && upgrade(player,source)) {broadcastChanges();return true;}
        if(id==0) {
            var result=transfer(source,books.getItem(1));
            if(!result.isEmpty()) {
                books.setItem(0,withPayload(source,new ItemStack(source.getItem())));
                books.setItem(1,result);broadcastChanges();return true;
            }
        }
        if(id==0 || id==1) player.displayClientMessage(net.minecraft.network.chat.Component.translatable("rebinding.scriptorium.refused"),true);
        return false;
    }
    @Override public ItemStack quickMoveStack(Player p,int i) {
        if(i<0||i>=slots.size()||!stillValid(p)) return ItemStack.EMPTY;
        var slot=getSlot(i);var s=slot.getItem();if(s.isEmpty()) return ItemStack.EMPTY;
        var before=s.copy();
        if(i<2?!moveItemStackTo(s,2,38,true):!supported(s)||!moveItemStackTo(s,0,2,false)) return ItemStack.EMPTY;
        slot.setChanged();return before;
    }
    @Override public void removed(Player p) {
        super.removed(p);access.execute((level,pos)->clearContainer(p,books));
    }
}
