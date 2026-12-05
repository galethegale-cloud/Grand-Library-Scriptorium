package dev.scriptorium;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import java.util.UUID;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.chunk.LevelChunk;

/** An open lectern's view. Shelf inventories remain the only authoritative storage. */
final class LibraryIndex implements AutoCloseable {
    private static final Set<LibraryIndex> OPEN = Collections.newSetFromMap(new WeakHashMap<>());
    final ServerLevel level;
    final BlockPos origin;
    private final Map<ServerLevel,Set<Long>> watchedChunks = new HashMap<>();
    private final Map<BlockEntity,Integer> access = new HashMap<>();
    private final Set<BinderyEntity> branchDesks=new HashSet<>();
    final Set<GlobalPos> localNodes=new HashSet<>();
    boolean sameDestination(NetworkRoute route,BinderyEntity d){return route==null?!isBranch(d):localNodes.contains(route.home());}
    UUID actor;
    boolean remoteAccess,production;
    int localRights=Connections.ALL;
    LibraryIndex as(Player p){return identity(p.getUUID(),remoteAccess);}
    LibraryIndex identity(UUID id,boolean remote){
        if(!java.util.Objects.equals(actor,id)||remote!=remoteAccess){actor=id;remoteAccess=remote;topologyDirty=true;}
        return this;
    }
    boolean allows(int bits){refresh();return (localRights&bits)==bits;}
    boolean permits(BlockEntity be,int bits){return (access.getOrDefault(be,0)&bits)==bits;}
    boolean isBranch(BinderyEntity desk){return branchDesks.contains(desk);}
    void watch(ServerLevel l,BlockPos p){watchedChunks.computeIfAbsent(l,k->new HashSet<>()).add(ChunkPos.asLong(p));}
    void localStations(BranchTopology.Room r){crafting=r.crafting;archiveDesk=r.archive;cartography=r.maps;}
    final Set<ComfortRegister> registers=new LinkedHashSet<>(),localRegisters=new LinkedHashSet<>();
    int floor(ItemKey key){int n=0;for(var r:registers)n=Math.max(n,r.floors.getOrDefault(key,0));return n;}
    void record(String action,ItemStack item,int amount){for(var r:localRegisters)r.note(action,item,amount,actor);}
    final Set<ArcaneStation> magical=new LinkedHashSet<>();
    void include(BranchTopology.Room r,boolean local){
        if((r.patterns&Connections.VIEW)!=0)for(var s:r.magical){magical.add(s);access.put(s,r.patterns);}
        if((r.storage&Connections.VIEW)!=0){
            for(var reg:r.registers){registers.add(reg);access.put(reg,r.storage);if(local)localRegisters.add(reg);}
            for(var shelf:r.shelves){shelves.put(Connections.point(r.level,shelf.getBlockPos()),shelf);access.put(shelf,r.storage);shelf.observe(this);readShelf(shelf);}
            for(var a:r.appendices)external.add(r.level,a.target(),r.storage);
        }
        if((r.patterns&Connections.VIEW)!=0)for(var desk:r.desks){
            if(!local&&!desk.catalogue())continue;
            workstations.add(desk);access.put(desk,r.patterns);if(!local)branchDesks.add(desk);
        }
    }
    java.util.Collection<ShelfEntity> shelvesFor(int needed){return shelves.values().stream().filter(s->permits(s,needed)).toList();}
    int debitRight(){return production?Connections.CRAFT:Connections.WITHDRAW;}
    int creditRight(){return production?Connections.CRAFT:Connections.DEPOSIT;}
    private final Map<GlobalPos, ShelfEntity> shelves = new LinkedHashMap<>();
    final ExternalStorage external;
    private final Set<Bay> overflow = new LinkedHashSet<>();
    private BlockPos crafting;private boolean cartography;
    private BlockPos archiveDesk;
    BlockPos archiveDesk() { return archiveDesk; }
    boolean hasMaps(){return cartography;}boolean hasCrafting(){return crafting!=null;}
    private final Set<BinderyEntity> workstations=new LinkedHashSet<>();
    java.util.Collection<BinderyEntity> automation(){return java.util.Collections.unmodifiableSet(workstations);}
    private final Set<ShelfEntity> dirtyShelves = new LinkedHashSet<>();
    private final Map<Bay, BookState> books = new HashMap<>();
    private final Set<Bay> blanks = new LinkedHashSet<>();
    private final Map<ItemKey, Title> titles = new LinkedHashMap<>();
    private final Map<Bay,List<Inscription>> multiBooks=new LinkedHashMap<>();
    private final Map<ItemKey,Long> extraCounts=new LinkedHashMap<>();
    private boolean topologyDirty = true;
    private long revision, titlesRevision;
    long titlesRevision() { return titlesRevision; }
    private long orderedRevision = Long.MIN_VALUE;
    private List<ItemKey> orderedKeys = List.of();

    private record Bay(ShelfEntity shelf, int slot) {}
    private record BookState(ItemKey key, int count, boolean blank) {}
    private static final class Title {
        final ItemKey key;
        final String name;
        final String id;
        final Set<Bay> bays = new LinkedHashSet<>();
        long count;
        Title(ItemKey key) {
            this.key = key;
            name = key.sample().getHoverName().getString().toLowerCase(Locale.ROOT);
            id = BuiltInRegistries.ITEM.getKey(key.sample().getItem()).toString();
        }
    }

    LibraryIndex(ServerLevel level, BlockPos origin) {
        this.level = level;
        external = new ExternalStorage(level);
        this.origin = origin.immutable();
        OPEN.add(this);
    }
    @Override public void close() {
        OPEN.remove(this);
        for (var shelf : shelves.values()) shelf.forget(this);
    }

    static void chunkChanged(LevelAccessor access, long chunk) {
        if (!(access instanceof ServerLevel server)) return;
        if (!server.getServer().isSameThread()) {
            server.getServer().execute(() -> chunkChanged(server, chunk));
            return;
        }
        permissionRevisions.merge(server,1L,Long::sum);
        for (LibraryIndex index : OPEN) {
            if (index.watchedChunks.getOrDefault(server,Set.of()).contains(chunk)) index.topologyDirty = true;
        }
    }
    static final java.util.Map<ServerLevel,Long> permissionRevisions=new java.util.WeakHashMap<>();
    static void nodeChanged(LevelAccessor level,BlockPos pos){
        if(!(level instanceof ServerLevel server))return;
        if(!server.getServer().isSameThread()){server.getServer().execute(()->nodeChanged(server,pos));return;}
        chunkChanged(server,ChunkPos.asLong(pos));
        if(CharterGraph.get(server).hasRules())charterChanged(server);
    }
    static void charterChanged(ServerLevel server){
        // A saved Charter may be on the far side of a sleeping chunk, outside a view's loaded storage area.
        for(var view:OPEN)if(view.watchedChunks.containsKey(server))view.topologyDirty=true;
    }
    static void shelfChanged(LevelAccessor level, ShelfEntity shelf) {
        if (!(level instanceof ServerLevel server)) return;
        if (server.getServer().isSameThread()) shelf.notifyReaders();
        else server.getServer().execute(shelf::notifyReaders);
    }

    void markShelfDirty(ShelfEntity shelf) { dirtyShelves.add(shelf); }

    long refresh() {
        if (topologyDirty) {
            rebuild();
            revision++;
        } else if (!dirtyShelves.isEmpty()) {
            for (ShelfEntity shelf : dirtyShelves) readShelf(shelf);
            dirtyShelves.clear();
            revision++;
        }
        if(external.refresh()) { revision++; titlesRevision++; }
        return revision;
    }

    private void rebuild() {
        topologyDirty = false;
        watchedChunks.clear();
        for (var shelf : shelves.values()) shelf.forget(this);
        shelves.clear();external.clear();overflow.clear();workstations.clear();crafting=null;cartography=false;archiveDesk=null;
        dirtyShelves.clear();
        titles.clear();
        titlesRevision++;
        books.clear();multiBooks.clear();extraCounts.clear();
        blanks.clear();
        access.clear();registers.clear();localRegisters.clear();magical.clear();branchDesks.clear();localNodes.clear();
        new BranchTopology(this).build();
    }

    private void readShelf(ShelfEntity shelf) {
        shelf.refreshCompaction();
        for (int slot = 0; slot < ShelfEntity.SLOTS; slot++) {
            Bay bay = new Bay(shelf, slot);
            ItemStack book = shelf.book(slot);
            if(book.is(Archivist.OBLIVION.get())) overflow.add(bay); else overflow.remove(bay);
            boolean many=Atlases.multi(book);
            List<Inscription> previous=multiBooks.get(bay), current=many?Atlases.pages(book):null;
            if(!java.util.Objects.equals(previous,current)){
                if(previous!=null)for(var row:previous) extraCounts.compute(row.item(),(k,n)->n==null||n<=row.count()?null:n-row.count());
                if(current!=null){multiBooks.put(bay,current);for(var row:current)extraCounts.merge(row.item(),(long)row.count(),Long::sum);}
                else multiBooks.remove(bay);
                titlesRevision++;
            }
            Inscription data = StorageVolume.inscription(book);
            BookState next = book.isEmpty() ? null : new BookState(data == null ? null : data.item(), data == null ? 0 : data.count(), book.getItem() instanceof StorageVolume && !(book.getItem() instanceof EndlessItemVolume) && data==null);
            BookState old = books.get(bay);
            if (java.util.Objects.equals(old, next)) continue;
            if (old != null && next != null && old.key != null && old.key.equals(next.key)) {
                titles.get(old.key).count += (long) next.count - old.count;
                books.put(bay, next);
                continue;
            }
            if (old != null) {
                books.remove(bay);
                if (old.key == null) blanks.remove(bay);
                else {
                    Title title = titles.get(old.key);
                    title.count -= old.count;
                    title.bays.remove(bay);
                    if (title.bays.isEmpty()) { titles.remove(old.key); titlesRevision++; }
                }
            }
            if (next != null) {
                books.put(bay, next);
                if (next.key == null) { if(book.getItem() instanceof StorageVolume && !(book.getItem() instanceof EndlessItemVolume))blanks.add(bay); }
                else {
                    Title title = titles.computeIfAbsent(next.key, key -> { titlesRevision++; return new Title(key); });
                    title.bays.add(bay);
                    title.count += next.count;
                }
            }
        }
    }

    boolean shelve(ItemStack stack) {
        if(!Atlases.shelfable(stack))return false;
        refresh();
        for(ShelfEntity shelf:shelvesFor(creditRight()))for(int i=0;i<ShelfEntity.SLOTS;i++)if(shelf.book(i).isEmpty()){
            shelf.mount(i,stack.split(1));return true;
        }
        return false;
    }
    java.util.Collection<ShelfEntity> connectedShelves(){return java.util.Collections.unmodifiableCollection(shelves.values());}
    int shelfCount() { return shelves.size(); }
    int bookCount() { return books.size(); }
    int blankCount() { return blanks.size(); }

    List<ItemKey> matching(String query) {
        String term = query.strip().toLowerCase(Locale.ROOT);
        if (term.isEmpty() && orderedRevision == titlesRevision) return orderedKeys;
        var catalogue=new LinkedHashMap<>(titles);
        for(var k:extraCounts.keySet())catalogue.computeIfAbsent(k,Title::new);
        for(var k:external.counts().keySet())catalogue.computeIfAbsent(k,Title::new);
        var result = catalogue.values().stream().filter(t -> t.name.contains(term) || t.id.contains(term))
            .sorted(Comparator.comparing((Title t) -> t.name).thenComparing(t -> t.id)).map(t -> t.key).toList();
        if (term.isEmpty()) {
            orderedKeys = result;
            orderedRevision = titlesRevision;
        }
        return result;
    }

    long count(ItemKey key) {
        Title title = titles.get(key);
        if(title!=null)for(var bay:title.bays)if(bay.shelf.book(bay.slot).getItem() instanceof EndlessItemVolume&&Volumes.endless())return Long.MAX_VALUE;
        return (title == null ? 0L : title.count)+extraCounts.getOrDefault(key,0L)+external.counts().getOrDefault(key,0L);
    }

    long available(ItemKey key,int needed){
        refresh();var title=titles.get(key);long n=0;
        if(title!=null)for(var bay:title.bays)if(permits(bay.shelf,needed)){
            if(bay.shelf.book(bay.slot).getItem() instanceof EndlessItemVolume&&Volumes.endless())return Long.MAX_VALUE;
            n+=books.get(bay).count();
        }
        for(var e:multiBooks.entrySet())if(permits(e.getKey().shelf,needed))
            for(var row:e.getValue())if(row.item().equals(key))n+=row.count();
        return n+external.count(key,needed);
    }

    boolean voidsFluid(net.neoforged.neoforge.fluids.FluidStack fluid) {
        for(var bay:overflow) {
            var book=bay.shelf.book(bay.slot);
            if(permits(bay.shelf,creditRight()) && !IndexingBookmark.filter(book).isEmpty() && IndexingBookmark.acceptsFluid(book,fluid))return true;
        }
        return false;
    }
    int file(ItemStack stack){return file(stack,false);}
    int file(ItemStack stack,boolean simulate) { return file(stack,simulate,true); }
    int fileRetained(ItemStack stack,boolean simulate){return file(stack,simulate,false);}
    int fileRetained(ItemStack stack) { return file(stack,false,false); }
    boolean canRetain(ItemStack stack) { return file(stack,true,false)>0; }
    private int file(ItemStack stack,boolean simulate,boolean allowVoid){
        int amount=fileInternal(stack,simulate,allowVoid);
        if(!simulate&&amount>0)record(production?"Returned":"Deposited",stack,amount);
        return amount;
    }
    private int fileInternal(ItemStack stack,boolean simulate,boolean allowVoid) {
        if (stack.isEmpty()) return 0;
        refresh();
        if (!StorageVolume.canFile(stack)) return external.insert(stack,stack.getCount(),simulate,creditRight());
        int accepted = 0;
        var candidates=new ArrayList<Bay>();
        candidates.addAll(multiBooks.keySet());
        Title title=titles.get(new ItemKey(stack));
        if(title!=null) candidates.addAll(title.bays);
        candidates.addAll(blanks);
        // Stable sorting retains the existing specialized, bound, then blank order within each priority.
        candidates.sort(Comparator.comparingInt(b -> -IndexingBookmark.routingRank(b.shelf.book(b.slot))));
        for(var bay:candidates) {
            if(!permits(bay.shelf,creditRight()))continue;
            accepted+=bay.shelf.insert(bay.slot,stack,stack.getCount()-accepted,simulate);
            if(accepted==stack.getCount()) return accepted;
        }
        accepted+=external.insert(stack,stack.getCount()-accepted,simulate,creditRight());
        if(allowVoid && accepted<stack.getCount()) for(var bay:overflow) {
            var filter=IndexingBookmark.filter(bay.shelf.book(bay.slot));
            if(permits(bay.shelf,creditRight()) && !filter.isEmpty() && ItemStack.isSameItemSameComponents(filter,stack)) return stack.getCount();
        }
        return accepted;
    }


    ItemStack withdraw(ItemKey key,int requested){return withdraw(key,requested,false);}
    ItemStack withdraw(ItemKey key,int requested,boolean simulate) {
        refresh();
        Title title = titles.get(key);
        if (requested <= 0) return ItemStack.EMPTY;
        int limit = Math.min(requested, key.sample().getMaxStackSize());
        if(production){
            int floor=floor(key);
            if(floor>0)limit=(int)Math.min(limit,Math.max(0,available(key,Connections.CRAFT)-floor));
            if(limit==0)return ItemStack.EMPTY;
        }
        int gathered = 0;
        if(title!=null)for (Bay bay : title.bays) {
            if(!permits(bay.shelf,debitRight()))continue;
            gathered += bay.shelf.extract(bay.slot, limit - gathered, simulate).getCount();
            if (gathered == limit) break;
        }
        if(gathered<limit)for(var e:multiBooks.entrySet()){
            if(!permits(e.getKey().shelf,debitRight())||e.getValue().stream().noneMatch(r->r.item().equals(key)))continue;
            Bay bay=e.getKey();int n=Atlases.take(bay.shelf.book(bay.slot),key,limit-gathered,simulate).getCount();
            if(n>0){gathered+=n;if(!simulate)bay.shelf.contentsChanged();}if(gathered==limit)break;
        }
        gathered+=external.extract(key,limit-gathered,debitRight(),simulate);
        if(!simulate&&gathered>0)record(production?"Consumed":"Withdrew",key.sample(),gathered);
        return gathered == 0 ? ItemStack.EMPTY : key.sample().copyWithCount(gathered);
    }
}
