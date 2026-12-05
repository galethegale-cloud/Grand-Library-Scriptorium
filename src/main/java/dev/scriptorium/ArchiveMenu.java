package dev.scriptorium;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

final class ArchiveMenu extends AbstractContainerMenu {
    final ArchiveSession archive;
    ArchiveMenu(int id, Inventory inv) { this(id, inv, null); }
    ArchiveMenu(int id, Inventory inv, LibraryIndex index) {
        super(ArchiveTable.MENU.get(), id);
        archive = new ArchiveSession(inv.player);
        if (index != null) archive.connect(index);
        addDataSlots(archive.wireData);
        for (int i = 0; i < 36; i++) {
            int slot = i < 27 ? i + 9 : i - 27;
            addSlot(new Slot(inv, slot, 16 + 18 * (i % 9), i < 27 ? 155 + 18 * (i / 9) : 213));
        }
    }

    static void open(Player player, ServerLevel level, BlockPos pos) {
        player.openMenu(new SimpleMenuProvider((id, inv, p) -> new ArchiveMenu(id, inv, new LibraryIndex(level, pos)),
            Component.translatable("block.scriptorium.enchanters_archive")));
    }
    @Override public void broadcastChanges() { archive.update(); super.broadcastChanges(); }
    @Override public boolean stillValid(Player player) {
        var index = archive.index;
        if (index == null) return player.level().isClientSide();
        index.refresh();
        return DeskPages.local(index, player) && index.archiveDesk() != null;
    }
    @Override public boolean clickMenuButton(Player player, int action) {
        if (archive.index == null || !stillValid(player)) return false;
        return action >= 80 ? archive.control(action) : DeskPages.open(player, archive.index, action);
    }
    @Override public ItemStack quickMoveStack(Player player, int slot) {
        if (slot < 0 || slot >= slots.size()) return ItemStack.EMPTY;
        var from = getSlot(slot);
        var stack = from.getItem();
        var before = stack.copy();
        if (stack.isEmpty() || !moveItemStackTo(stack, slot < 27 ? 27 : 0, slot < 27 ? 36 : 27, false)) return ItemStack.EMPTY;
        if (stack.isEmpty()) from.set(ItemStack.EMPTY);
        else from.setChanged();
        return before;
    }
    @Override public void removed(Player player) { archive.close(); super.removed(player); }
}
