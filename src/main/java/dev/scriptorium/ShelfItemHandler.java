package dev.scriptorium;

import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;

/** Automation sees the contents of each volume. The bindings themselves stay on the shelf. */
record ShelfItemHandler(ShelfEntity shelf) implements IItemHandler {
    @Override public int getSlots() { return ShelfEntity.SLOTS; }

    @Override public ItemStack getStackInSlot(int slot) {
        if(Atlases.multi(shelf.book(slot))){var a=Atlases.pages(shelf.book(slot));return a.isEmpty()?ItemStack.EMPTY:a.getFirst().item().sample().copyWithCount(a.getFirst().count());}
        Inscription data = StorageVolume.inscription(shelf.book(slot));
        return data == null || data.count() == 0 ? ItemStack.EMPTY : data.item().sample().copyWithCount(data.count());
    }

    @Override public int getSlotLimit(int slot) {
        ItemStack book = shelf.book(slot);
        if(book.getItem() instanceof CompactionVolume) return Integer.MAX_VALUE;
        if(book.getItem() instanceof AtlasVolume a)return a.capacity();
        if(OptionalVolumes.spellbook(book))return IronBridge.capacity(book);
        if (!(book.getItem() instanceof StorageVolume v)) return 0;
        Inscription data = StorageVolume.inscription(book);
        return data == null ? 99 * LibraryConfig.value(LibraryConfig.STACKS)*v.multiple() : StorageVolume.capacity(book,data.item().sample());
    }

    @Override public boolean isItemValid(int slot, ItemStack input) {
        ItemStack book = shelf.book(slot);
        if(!shelf.automationAllows(Connections.DEPOSIT)||!IndexingBookmark.accepts(book,input))return false;
        if(Atlases.multi(book))return shelf.insert(slot,input,1,true)>0;
        if (!(book.getItem() instanceof StorageVolume) || book.getItem() instanceof EndlessItemVolume || !StorageVolume.canFile(input)) return false;
        Inscription data = StorageVolume.inscription(book);
        if (data != null) return ItemStack.isSameItemSameComponents(data.item().sample(), input);
        // A pipe walking through slots in numerical order should fill an existing volume first.
        for (int i = 0; i < getSlots(); i++) {
            if (StorageVolume.inscription(shelf.book(i)) != null && shelf.insert(i, input, input.getCount(), true) > 0) return false;
        }
        return true;
    }

    @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        if (!isItemValid(slot, stack)) return stack;
        int accepted = shelf.insert(slot, stack, stack.getCount(), simulate);
        return accepted == 0 ? stack : stack.copyWithCount(stack.getCount() - accepted);
    }
    @Override public ItemStack extractItem(int slot, int amount, boolean simulate) { return shelf.automationAllows(Connections.WITHDRAW)?shelf.extract(slot, amount, simulate):ItemStack.EMPTY; }
}
