package dev.scriptorium;

import java.util.List;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;

record LibraryPort(BinderyEntity owner) implements IItemHandler {
    private int titles(LibraryIndex library) {
        if (library == null) return 0;
        return owner.focus.isEmpty() ? library.matching("").size() : 1;
    }

    private ItemKey keyAt(LibraryIndex library, int slot) {
        if (library == null || slot < 0) return null;
        if (!owner.focus.isEmpty()) return slot == 0 ? new ItemKey(owner.focus) : null;
        List<ItemKey> keys = library.matching("");
        return slot < keys.size() ? keys.get(slot) : null;
    }

    public int getSlots() { return titles(owner.index()) + 1; }
    public int getSlotLimit(int slot) { return 99; }
    public ItemStack getStackInSlot(int slot) {
        var library = owner.index();
        var key = keyAt(library, slot);
        if (key == null) return ItemStack.EMPTY;
        int count = (int)Math.min(key.sample().getMaxStackSize(), library.count(key));
        return count > 0 ? key.sample().copyWithCount(count) : ItemStack.EMPTY;
    }
    public boolean isItemValid(int slot, ItemStack stack) {
        if (StorageVolume.canFile(stack)) return true;
        var library = owner.index();
        return library != null && !stack.isEmpty() && library.external.insert(stack, 1, true) > 0;
    }
    public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        var library = owner.index();
        if (library == null || slot < 0 || slot > titles(library) || !isItemValid(slot, stack)) return stack;
        int accepted = library.file(stack, simulate);
        return accepted == 0 ? stack : stack.copyWithCount(stack.getCount()-accepted);
    }
    public ItemStack extractItem(int slot, int amount, boolean simulate) {
        if (amount <= 0) return ItemStack.EMPTY;
        var library = owner.index();
        var key = keyAt(library, slot);
        return key == null ? ItemStack.EMPTY : library.withdraw(key, amount, simulate);
    }
}
