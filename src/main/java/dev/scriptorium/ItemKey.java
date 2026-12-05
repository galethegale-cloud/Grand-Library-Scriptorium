package dev.scriptorium;

import net.minecraft.world.item.ItemStack;

/** A single item and its exact component patch, independent of quantity. */
record ItemKey(ItemStack sample) {
    ItemKey {
        sample = sample.copyWithCount(1);
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof ItemKey key && ItemStack.isSameItemSameComponents(sample, key.sample);
    }

    @Override
    public int hashCode() {
        return ItemStack.hashItemAndComponents(sample);
    }
}
