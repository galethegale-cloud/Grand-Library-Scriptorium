package dev.scriptorium;

import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

public class CatalogueMenu extends AbstractContainerMenu {
    static final int PREVIOUS = 0, NEXT = 1, FILE_CURSOR = 2, TOGGLE_GRID = 6, FILE_ONE = 7;
    private static final String GRID_PREFERENCE = "scriptoriumCatalogueGrid";
    private boolean grid;
    final Inventory inventory;
    final net.minecraft.world.inventory.DataSlot tabs=net.minecraft.world.inventory.DataSlot.standalone();
    final int offset;
    ItemStack wirelessBook=ItemStack.EMPTY;
    @Nullable final LibraryIndex index;
    private final ContainerLevelAccess access;
    private String query = "";
    private int currentPage;
    private int ticket;
    private long lastRevision = -1, lastTitles = -1;
    private boolean pageDirty = true;
    java.util.Set<ItemKey> category;
    private List<ItemKey> matches = List.of();
    private List<ItemKey> visible = List.of();
    private CataloguePackets.Page page;

    public CatalogueMenu(int id, Inventory inventory) { this(id, inventory, null); }

    CatalogueMenu(int id, Inventory inventory, @Nullable LibraryIndex index) {
        this(Scriptorium.CATALOGUE.get(),id,inventory,index,0);
    }
    CatalogueMenu(net.minecraft.world.inventory.MenuType<?> type,int id,Inventory inventory,LibraryIndex index,int offset){
        super(type,id);
        this.offset=offset;addDataSlot(tabs);
        this.inventory = inventory;
        this.index = index == null ? null : index.as(inventory.player);
        access = index == null ? ContainerLevelAccess.NULL : ContainerLevelAccess.create(index.level, index.origin);
        grid = inventory.player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getBoolean(GRID_PREFERENCE);
        page = new CataloguePackets.Page(id, 0, 0, 1, 0, 0, 0, false, List.of());
        for (int row = 0; row < 3; row++)
            for (int col = 0; col < 9; col++) addSlot(new Slot(inventory, 9 + row * 9 + col, offset + 45 + col * 18, 141 + row * 18));
        for (int col = 0; col < 9; col++) addSlot(new Slot(inventory, col, offset + 45 + col * 18, 199));
    }

    @Override public boolean stillValid(Player player) { if(index==null)return true;
        if(!index.level.hasChunkAt(index.origin)||!(index.level.getBlockState(index.origin).getBlock() instanceof LibraryBlock))return false;
        return wirelessBook.isEmpty()?player.level()==index.level&&player.canInteractWithBlock(index.origin,4.0):index.allows(Connections.REMOTE)&&Compendium.carried(player,wirelessBook); }
    @Override public void removed(Player player) {
        super.removed(player);
        if (index != null) index.close();
    }
    void receive(CataloguePackets.Page newPage) { page = newPage; }
    CataloguePackets.Page page() { return page; }

    @Override public void broadcastChanges() {
        super.broadcastChanges();
        if (index != null && inventory.player instanceof ServerPlayer player && updatePage()) {
            PacketDistributor.sendToPlayer(player, page);
        }
    }

    boolean updatePage() {
        if (index == null) return false;
        long revision = index.refresh();tabs.set(DeskPages.flags(index)|(wirelessBook.isEmpty()?0:4));
        if (!pageDirty && revision == lastRevision) return false;
        if (lastTitles != index.titlesRevision()) {
            var pinned=ComfortTool.favourites(inventory.player);
            matches = index.matching(query).stream().sorted(java.util.Comparator.comparing(k->!pinned.contains(k))).filter(k->category==null||category.contains(k)).filter(k->!wirelessBook.isEmpty()||!index.hasMaps()||!k.sample().has(net.minecraft.core.component.DataComponents.MAP_ID)).toList();
            lastTitles = index.titlesRevision();
        }
        boolean gridView = grid && wirelessBook.isEmpty();
        int pageSize = gridView ? CataloguePackets.GRID_SIZE : CataloguePackets.PAGE_SIZE;
        int pages = Math.max(1, (matches.size() + pageSize - 1) / pageSize);
        currentPage = Math.clamp(currentPage, 0, pages - 1);
        int from = currentPage * pageSize;
        List<ItemKey> keys = matches.subList(from, Math.min(from + pageSize, matches.size()));
        if (!visible.equals(keys) || pageDirty) ticket++;
        visible = List.copyOf(keys);
        List<CataloguePackets.Row> rows = new ArrayList<>(visible.size());
        for (ItemKey key : visible) rows.add(new CataloguePackets.Row(key, index.count(key)));
        var next = new CataloguePackets.Page(containerId, ticket, currentPage, pages, index.shelfCount(), index.bookCount(),
            index.blankCount(), gridView, List.copyOf(rows));
        lastRevision = revision;
        pageDirty = false;
        boolean changed = !next.equals(page);
        page = next;
        return changed;
    }

    void search(String text) {
        if (query.equals(text)) return;
        query = text;
        currentPage = 0;
        lastTitles = -1;
        pageDirty = true;
    }

    @Override public boolean clickMenuButton(Player player, int id) {
        if (index == null || !stillValid(player)) return false;
        if(id>=70&&wirelessBook.isEmpty())return DeskPages.open(player,index,id);
        if(id==4&&wirelessBook.isEmpty()){OrderMenu.open(player,new LibraryIndex(index.level,index.origin));return true;}
        if(id==3){if(!wirelessBook.isEmpty())return false;
            player.openMenu(new net.minecraft.world.SimpleMenuProvider((n,inv,owner)->new LedgerMenu(n,inv,new LibraryIndex(index.level,index.origin)),Component.translatable("menu.scriptorium.ledger")));return true;
        }
        if (id == TOGGLE_GRID && wirelessBook.isEmpty()) {
            grid = !grid;
            var data = player.getPersistentData();
            var persisted = data.getCompound(Player.PERSISTED_NBT_TAG);
            persisted.putBoolean(GRID_PREFERENCE, grid);
            data.put(Player.PERSISTED_NBT_TAG, persisted);
            currentPage = 0;
            pageDirty = true;
            return true;
        }
        if (id == FILE_CURSOR || (id == FILE_ONE && grid && wirelessBook.isEmpty())) {
            ItemStack held = getCarried();
            if (held.isEmpty() || held == wirelessBook) return false;
            int moved = deposit(player,id == FILE_ONE ? held.copyWithCount(1) : held);
            held.shrink(moved);
            if (moved == 0 && !held.isEmpty()) notifyPlayer("no_room");
            return moved > 0;
        }
        if (id == PREVIOUS && currentPage > 0) currentPage--;
        else if (id == NEXT && currentPage + 1 < page.pages()) currentPage++;
        else return false;
        pageDirty = true;
        return true;
    }

    @Override public ItemStack quickMoveStack(Player player, int slotIndex) {
        if (index == null || !stillValid(player) || slotIndex < 0 || slotIndex >= slots.size()) return ItemStack.EMPTY;
        Slot slot = slots.get(slotIndex);
        ItemStack stack = slot.getItem();
        if (stack.isEmpty()) return ItemStack.EMPTY;
        int moved = deposit(player,stack);
        if (moved == 0) {
            notifyPlayer("no_room");
            return ItemStack.EMPTY;
        }
        ItemStack original = stack.copy();
        stack.shrink(moved);
        slot.setChanged();
        return original;
    }

    int deposit(Player p,ItemStack stack){
        if(stack==wirelessBook)return 0;int limit=Wireless.affordable(wirelessBook,p,stack.getCount());
        int moved=limit==0?0:index.file(stack.copyWithCount(limit));Wireless.charge(wirelessBook,p,moved);return moved;
    }
    void take(int displayedTicket, int row, boolean single) { take(displayedTicket,row,single,false); }

    void take(int displayedTicket, int row, boolean single, boolean toCursor) {
        if (index == null || displayedTicket != ticket || pageDirty || row < 0 || row >= visible.size()) return;
        // Resolve the exact displayed variant even if another reader recently changed the page.
        ItemKey key = visible.get(row);
        if (toCursor) {
            if (!grid || !wirelessBook.isEmpty() || !getCarried().isEmpty()) return;
            setCarried(index.withdraw(key, single ? 1 : key.sample().getMaxStackSize()));
            // Custom click payloads do not run vanilla's predicted container-click synchronization.
            if (inventory.player instanceof ServerPlayer server && server.connection != null) broadcastChanges();
            return;
        }
        int room = inventoryRoom(key.sample());
        if (room == 0) { notifyPlayer("pockets_full"); return; }
        ItemStack taken = index.withdraw(key, Wireless.affordable(wirelessBook,inventory.player,single?1:room));
        if (taken.isEmpty()) return;
        int before=taken.getCount();moveItemStackTo(taken, 0, 36, false);Wireless.charge(wirelessBook,inventory.player,before-taken.getCount());
        if (!taken.isEmpty()) {
            int restored = index.file(taken);
            taken.shrink(restored);
            if (!taken.isEmpty()) inventory.player.drop(taken, false);
        }
    }

    int inventoryRoom(ItemStack sample) {
        int limit = sample.getMaxStackSize();
        int room = 0;
        for (Slot slot : slots.subList(0,36)) {
            ItemStack existing = slot.getItem();
            if (existing.isEmpty() || ItemStack.isSameItemSameComponents(existing, sample)) {
                room += Math.max(0, slot.getMaxStackSize(sample) - existing.getCount());
                if (room >= limit) return limit;
            }
        }
        return room;
    }

    private void notifyPlayer(String message) {
        inventory.player.displayClientMessage(Component.translatable("hint.scriptorium." + message), true);
    }
}
