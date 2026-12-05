package dev.scriptorium;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;

public final class ShelfEntity extends BlockEntity {
    private long charterVersion=Long.MIN_VALUE;
    private int machineRights=Connections.ALL;
    boolean automationAllows(int bit){
        if(!(level instanceof net.minecraft.server.level.ServerLevel server))return true;
        long version=LibraryIndex.permissionRevisions.getOrDefault(server,0L);
        if(version!=charterVersion){machineRights=Connections.localRights(server,worldPosition,null);charterVersion=version;}
        return (machineRights&bit)==bit;
    }
    static final int SLOTS = 6;
    private final NonNullList<ItemStack> books = NonNullList.withSize(SLOTS, ItemStack.EMPTY);
    private int researchSlots, compactionSlots;
    private net.minecraft.world.item.crafting.RecipeManager compactionRecipes;

    private void updateSlotKind(int slot) {
        int bit=1<<slot;
        var item=books.get(slot).getItem();
        if(item instanceof AtlasVolume atlas && (atlas.kind.equals("seed")||atlas.kind.equals("creature"))) researchSlots|=bit;
        else researchSlots&=~bit;
        if(item instanceof CompactionVolume) compactionSlots|=bit;
        else compactionSlots&=~bit;
    }
    void refreshCompaction() {
        if(compactionSlots==0 || !(level instanceof net.minecraft.server.level.ServerLevel server) || compactionRecipes==server.getRecipeManager())return;
        compactionRecipes=server.getRecipeManager();
        boolean changed=false;
        for(var book:books)if(book.getItem() instanceof CompactionVolume)changed|=CompactionVolume.validate(book,server);
        if(changed)contentsChanged();
    }
    private java.util.Set<LibraryIndex> readers;
    void observe(LibraryIndex index) {
        if (readers == null) readers = java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());
        readers.add(index);
    }
    void forget(LibraryIndex index) {
        if (readers == null) return;
        readers.remove(index);
        if (readers.isEmpty()) readers = null;
    }
    void notifyReaders() {
        if (readers != null) for (var reader : readers) reader.markShelfDirty(this);
    }

    private final IItemHandler handler = new ShelfItemHandler(this);

    ShelfEntity(BlockPos pos, BlockState state) { super(Scriptorium.SHELF_ENTITY.get(), pos, state); }
    IItemHandler handler() { return handler; }
    ItemStack book(int slot) { return books.get(slot); }

    void mount(int slot, ItemStack book) {
        if (!Atlases.shelfable(book) || book.getCount() != 1 || !books.get(slot).isEmpty())
            throw new IllegalArgumentException("Expected one volume and an empty bay");
        if(book.getItem() instanceof CompactionVolume && level instanceof net.minecraft.server.level.ServerLevel server)CompactionVolume.validate(book,server);
        books.set(slot, book);
        updateSlotKind(slot);
        occupancyChanged(slot, true);
    }

    void replaceBook(int slot,ItemStack book){books.set(slot,book);updateSlotKind(slot);contentsChanged();}
    ItemStack unmount(int slot) {
        ItemStack book = books.set(slot, ItemStack.EMPTY);
        updateSlotKind(slot);
        occupancyChanged(slot, false);
        return book;
    }

    void dropBooks(Level level) {
        researchSlots=compactionSlots=0;
        for (int slot = 0; slot < SLOTS; slot++) {
            ItemStack book = books.set(slot, ItemStack.EMPTY);
            if (!book.isEmpty()) Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), book);
        }
    }

    private void occupancyChanged(int slot, boolean occupied) {
        if (level != null) level.setBlock(worldPosition, getBlockState().setValue(ArchiveShelf.OCCUPIED.get(slot), occupied), Block.UPDATE_ALL);
        contentsChanged();
    }
    void contentsChanged() {
        setChanged();
        if (level != null) LibraryIndex.shelfChanged(level, this);
    }
    void tickAtlases(net.minecraft.server.level.ServerLevel server){
        if(compactionSlots!=0)refreshCompaction();
        if(researchSlots==0||Math.floorMod(server.getGameTime()+worldPosition.asLong(),20)!=0)return;
        boolean changed=false;
        for(int slot=0;slot<SLOTS;slot++)if((researchSlots&(1<<slot))!=0)
            changed|=AtlasResearch.tick(books.get(slot),server);
        if(changed)contentsChanged();
    }
    int insert(int slot, ItemStack stack, int limit, boolean simulate) {
        refreshCompaction();
        int count = book(slot).getItem() instanceof CompactionVolume ? CompactionVolume.insert(book(slot),stack,limit,simulate,level instanceof net.minecraft.server.level.ServerLevel server?server:null) : Atlases.multi(book(slot))?Atlases.insert(book(slot),stack,limit,simulate):StorageVolume.insert(book(slot), stack, limit, simulate);
        if (count > 0 && !simulate) contentsChanged();
        return count;
    }
    ItemStack extract(int slot, int limit, boolean simulate) {
        refreshCompaction();
        ItemStack b=book(slot);ItemStack result;
        if(Atlases.multi(b)){var rows=Atlases.pages(b);result=rows.isEmpty()?ItemStack.EMPTY:Atlases.take(b,rows.getFirst().item(),limit,simulate);}
        else result=StorageVolume.extract(b,limit,simulate);
        if (!result.isEmpty() && !simulate) contentsChanged();
        return result;
    }
    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ContainerHelper.saveAllItems(tag, books, registries);
    }
    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        books.clear();compactionRecipes=null;
        ContainerHelper.loadAllItems(tag, books, registries);
        for(int slot=0;slot<SLOTS;slot++)updateSlotKind(slot);
        if (level != null) LibraryIndex.shelfChanged(level, this);
    }
}
