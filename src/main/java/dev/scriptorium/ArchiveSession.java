package dev.scriptorium;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

final class ArchiveSession {
    static final int PREVIOUS_ENTRY=80, NEXT_ENTRY=81, LOWER=82, HIGHER=83, PREVIOUS_TOOL=84, NEXT_TOOL=85;
    static final int TOOL=0, ENTRY=1, LEVEL=2, MAX=3, SHELVES=4, COST=5, STATUS=6, TICKET=7, FLAGS=8, REAGENT=9, PERSONAL=10, REMOVABLE=11;
    static final int READY=0, NO_SOURCE=1, NO_TARGET=2, UNSUITABLE=3, CONFLICT=4, NO_GAIN=5, NEED_GNOSIS=6, NEED_XP=7, OFFLINE=8;
    final ContainerData data = new SimpleContainerData(12);
    // Vanilla menu properties travel as signed shorts. Preserve full registry IDs, costs and preview tickets.
    final ContainerData wireData = new ContainerData() {
        public int getCount() { return data.getCount() * 2; }
        public int get(int slot) {
            int shift = (slot & 1) * 16;
            return (data.get(slot / 2) >>> shift) & 0xffff;
        }
        public void set(int slot, int value) {
            int key = slot / 2;
            int shift = (slot & 1) * 16;
            data.set(key, (data.get(key) & ~(0xffff << shift)) | ((value & 0xffff) << shift));
        }
    };
    private final Player player;
    private final ItemStack openBook;
    LibraryIndex index;
    private ArchiveCollection collection;
    private long revision = Long.MIN_VALUE;
    private Holder<Enchantment> selection;
    private ItemStack preview = ItemStack.EMPTY;
    private int requested = 1;

    ArchiveSession(Player player) { this(player, ItemStack.EMPTY); }

    ArchiveSession(Player player, ItemStack openBook) {
        this.openBook = openBook;
        this.player = player;
        data.set(TOOL, player.getInventory().selected);
        data.set(STATUS, OFFLINE);
    }

    void connect(LibraryIndex fresh) {
        close();
        index = fresh==null?null:fresh.as(player);
        selection = null;
        requested = 1;
        update();
    }

    void close() {
        if (index != null) index.close();
        index = null;
        collection = null;
        revision = Long.MIN_VALUE;
    }

    private ItemStack target() { return player.getInventory().getItem(data.get(TOOL)); }
    private int existing() { return EnchantmentHelper.getEnchantmentsForCrafting(target()).getLevel(selection); }

    private java.util.List<Holder<Enchantment>> choices=java.util.List.of();
    private boolean personal(){return !player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getBoolean("ScriptoriumNoPersonalXp");}
    void update() {
        if (index == null) return;
        long current = index.refresh();
        if (current != revision) {
            collection = new ArchiveCollection(index);
            revision = current;
        }
        var station=Arcana.station(index);
        var registry=index.level.registryAccess().registryOrThrow(Registries.ENCHANTMENT);
        var known=new java.util.HashSet<Holder<Enchantment>>(collection.entries);
        if(station!=null)for(var id:station.learned){
            var name=net.minecraft.resources.ResourceLocation.tryParse(id);
            if(name!=null)registry.getHolder(net.minecraft.resources.ResourceKey.create(Registries.ENCHANTMENT,name)).ifPresent(known::add);
        }
        known.addAll(EnchantmentHelper.getEnchantmentsForCrafting(target()).keySet());
        choices=known.stream().sorted(java.util.Comparator.comparing(Holder::getRegisteredName)).toList();
        if(selection==null||!choices.contains(selection)){selection=choices.isEmpty()?null:choices.getFirst();requested=1;}
        boolean taught=selection!=null&&station!=null&&station.learned.contains(selection.getRegisteredName());
        int maximum=selection==null?0:taught?Arcana.cap(selection):Math.min(Arcana.cap(selection),ArchiveCollection.limit(selection.value(),collection.levels.getOrDefault(selection,0),existing(),collection.fullShelves.size()));
        data.set(PERSONAL,personal()?1:0);
        data.set(REMOVABLE,selection!=null&&target()!=openBook&&target().getCount()==1&&existing()>0&&(!Arcana.cursed(selection)||station!=null&&station.has(Arcana.CURSES.get()))?1:0);
        int minimum = selection == null ? 1 : Math.min(maximum, existing() + 1);
        requested = Math.clamp(requested, Math.max(1,minimum), Math.max(1,maximum));

        int prior = selection == null ? 0 : Math.min(requested,existing());
        int cost = (int)(ResourceVolume.pointsAtLevel(requested * 10) - ResourceVolume.pointsAtLevel(prior * 10));
        boolean reagent = selection != null && requested > selection.value().getMaxLevel();
        data.set(REAGENT, reagent ? 1 : 0);
        int ticket = data.get(TICKET);
        int state = status(maximum, cost);
        int entry = selection == null ? 0 : registry.getId(selection.value()) + 1;
        if (data.get(ENTRY) != entry || data.get(LEVEL) != requested || data.get(COST) != cost || data.get(STATUS) != state ||
            !ItemStack.matches(preview, target())) {
            preview = target().copy();
            ticket++;
        }
        data.set(ENTRY, entry);
        data.set(LEVEL, requested);
        data.set(MAX, maximum);
        data.set(SHELVES, collection.fullShelves.size());
        data.set(COST, cost);
        data.set(STATUS, state);
        data.set(TICKET, ticket);
        data.set(FLAGS, DeskPages.flags(index));
    }

    private int status(int maximum, int cost) {
        if (index.archiveDesk() == null) return OFFLINE;
        if (selection == null) return NO_SOURCE;
        ItemStack item = target();
        if (item.isEmpty()) return NO_TARGET;
        if (item == openBook) return UNSUITABLE;
        var station=Arcana.station(index);
        if(item.getCount()!=1||!Arcana.supports(station,item,selection))return !Arcana.book(item)&&!item.supportsEnchantment(selection)?UNSUITABLE:CONFLICT;
        if (requested <= existing() || requested > maximum) return NO_GAIN;
        if (player.isCreative()) return READY;
        if (data.get(REAGENT) != 0 && gnosisSlot() < 0) return NEED_GNOSIS;
        return collection.experience + (personal()?ResourceVolume.playerPoints(player):0) < cost ? NEED_XP : READY;
    }

    private int gnosisSlot() {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++)
            if (player.getInventory().getItem(i).is(NewContent.GNOSIS.get())) return i;
        return -1;
    }

    boolean control(int action) {
        update();
        if (index == null || index.archiveDesk() == null) return false;
        switch (action) {
            case PREVIOUS_ENTRY, NEXT_ENTRY -> {
                if (choices.isEmpty()) return false;
                int offset = action == NEXT_ENTRY ? 1 : -1;
                int page = Math.floorMod(choices.indexOf(selection) + offset, choices.size());
                selection = choices.get(page);
                requested = 1;
            }
            case 86 -> {
                var root=player.getPersistentData();var persist=root.getCompound(Player.PERSISTED_NBT_TAG);persist.putBoolean("ScriptoriumNoPersonalXp",personal());root.put(Player.PERSISTED_NBT_TAG,persist);
            }
            case 87 -> {return removeEnchantment();}
            case LOWER -> requested--;
            case HIGHER -> requested++;
            case PREVIOUS_TOOL, NEXT_TOOL -> {
                int slot = Math.floorMod(data.get(TOOL) + (action == NEXT_TOOL ? 1 : -1), 9);
                data.set(TOOL, slot);
                data.set(TICKET, data.get(TICKET) + 1);
                requested = 1;
            }
            default -> { return false; }
        }
        update();
        return true;
    }

    private boolean removeEnchantment(){
        if(data.get(REMOVABLE)==0||player.isSpectator()||!index.allows(Connections.CRAFT))return false;
        boolean duplicate=false;
        for(var shelf:index.shelvesFor(Connections.CRAFT))for(int i=0;i<ShelfEntity.SLOTS;i++){
            var book=shelf.book(i);var stored=StorageVolume.inscription(book);
            if(Arcana.book(book)&&EnchantmentHelper.getEnchantmentsForCrafting(book).getLevel(selection)>0
                ||stored!=null&&stored.count()>0&&Arcana.book(stored.item().sample())&&EnchantmentHelper.getEnchantmentsForCrafting(stored.item().sample()).getLevel(selection)>0)duplicate=true;
        }
        int old=existing();var clean=target().copy();EnchantmentHelper.updateEnchantments(clean,e->e.set(selection,0));
        if(clean.is(Items.ENCHANTED_BOOK)&&EnchantmentHelper.getEnchantmentsForCrafting(clean).isEmpty()){clean=clean.transmuteCopy(Items.BOOK,1);clean.remove(net.minecraft.core.component.DataComponents.STORED_ENCHANTMENTS);}
        player.getInventory().setItem(data.get(TOOL),clean);
        if(duplicate)player.giveExperiencePoints(Arcana.cost(Math.min(old,10))/2);
        else player.getInventory().placeItemBackInInventory(Arcana.inscribed(new ItemStack(Items.BOOK),selection,old));
        player.getInventory().setChanged();update();return true;
    }
    boolean apply(int expectedTicket) {
        update();
        if (index == null || !index.allows(Connections.CRAFT) || data.get(STATUS) != READY || data.get(TICKET) != expectedTicket || player.isSpectator()) return false;
        var original = target();
        var result = original.is(Items.BOOK) ? original.transmuteCopy(Items.ENCHANTED_BOOK, 1) : original.copy();
        var written = EnchantmentHelper.updateEnchantments(result, enchants -> enchants.set(selection, requested));
        if (written.getLevel(selection) != requested) return false;
        if (!player.isCreative()) {
            if (data.get(REAGENT) != 0) player.getInventory().removeItem(gnosisSlot(), 1);
            int remainder = collection.debit(data.get(COST));
            if (remainder > 0) player.giveExperiencePoints(-remainder);
        }
        if(Arcana.book(original)&&requested>selection.value().getMaxLevel()){
            if(index.level.random.nextInt(10)==0)ArcaneStation.reinforce(result);
            else {result=ItemStack.EMPTY;AtlasResearch.message(player,"The pages dissolved under the magical energy.");}
        }
        player.getInventory().setItem(data.get(TOOL), result);
        player.getInventory().setChanged();
        collection.flourish(index);
        update();
        return true;
    }
}
