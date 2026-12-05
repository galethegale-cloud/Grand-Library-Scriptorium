package dev.scriptorium;

import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import java.util.function.Supplier;

@Mod(Scriptorium.ID)
public final class Scriptorium {
    public static final String ID = "scriptorium";
    static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ID);
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ID);
    static final DeferredRegister<BlockEntityType<?>> ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ID);
    static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, ID);
    static final DeferredRegister<DataComponentType<?>> COMPONENTS = DeferredRegister.create(Registries.DATA_COMPONENT_TYPE, ID);

    public static final Supplier<ArchiveShelf> SHELF = BLOCKS.register("archive_shelf", () ->
        new ArchiveShelf(BlockBehaviour.Properties.ofFullCopy(Blocks.CHISELED_BOOKSHELF)));
    public static final Supplier<CatalogueLectern> LECTERN = BLOCKS.register("catalogue_lectern", () ->
        new CatalogueLectern(BlockBehaviour.Properties.ofFullCopy(Blocks.LECTERN).lightLevel(s -> 3)));
    public static final Supplier<LibraryBlock> INLAY = BLOCKS.register("index_inlay", () ->
        new CamouflageInlay(BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_PLANKS)));
    public static final Supplier<StorageVolume> VOLUME = ITEMS.register("storage_volume", () ->
        new StorageVolume(new Item.Properties().stacksTo(1)));
    static {
        ITEMS.register("archive_shelf", () -> new BlockItem(SHELF.get(), new Item.Properties()));
        ITEMS.register("catalogue_lectern", () -> new BlockItem(LECTERN.get(), new Item.Properties()));
        ITEMS.register("index_inlay", () -> new BlockItem(INLAY.get(), new Item.Properties()));
    }
    public static final Supplier<BlockEntityType<ShelfEntity>> SHELF_ENTITY = ENTITIES.register("archive_shelf",
        () -> BlockEntityType.Builder.of(ShelfEntity::new, SHELF.get()).build(null));
    public static final Supplier<MenuType<CatalogueMenu>> CATALOGUE = MENUS.register("catalogue",
        () -> new MenuType<>(CatalogueMenu::new, FeatureFlags.DEFAULT_FLAGS));
    public static final Supplier<DataComponentType<Inscription>> INSCRIPTION = COMPONENTS.register("inscription",
        () -> DataComponentType.<Inscription>builder().persistent(Inscription.CODEC)
            .networkSynchronized(Inscription.STREAM_CODEC).build());

    public Scriptorium(IEventBus bus, net.neoforged.fml.ModContainer container) {
        container.registerConfig(net.neoforged.fml.config.ModConfig.Type.SERVER,LibraryConfig.SPEC);
        NewContent.init(bus);
        Volumes.init(bus);
        ScriptoriumTab.register(bus);
        Atlases.init();Bindery.init(bus);Armillaries.init();Workshop.init();ArchiveTable.init();Arcana.init(bus);Wandering.init();GrandScriptorium.init();SpatialChapter.init();WordsOfCreation.init();LibrarianChapter.init(bus);bus.addListener(Armillaries::registerTickets);LostArchive.init(bus);ScholarComfort.init(bus);
        NeoForge.EVENT_BUS.addListener((ChunkEvent.Load e)->{if(e.getLevel() instanceof net.minecraft.server.level.ServerLevel l){
            var chunk=e.getChunk().getPos();l.getServer().execute(()->ArmillarySite.get(l).chunkReady(l,chunk));
        }});Armaments.init(bus);FamiliarRecovery.init();FamiliarChapter.init(bus);Connections.init(bus);Archivist.init();Industrious.init();
        bus.addListener((net.neoforged.neoforge.event.AddPackFindersEvent e)->{
            if(net.neoforged.fml.ModList.get().isLoaded("fusion"))e.addPackFinders(id("resourcepacks/fusion"),net.minecraft.server.packs.PackType.CLIENT_RESOURCES,net.minecraft.network.chat.Component.literal("Scriptorium · Connected Shelves"),net.minecraft.server.packs.repository.PackSource.BUILT_IN,false,net.minecraft.server.packs.repository.Pack.Position.TOP);
        });
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.tick.LevelTickEvent.Post e)->{if(e.getLevel() instanceof net.minecraft.server.level.ServerLevel l)LibraryLinks.shimmer(l);});
        BLOCKS.register(bus);
        ITEMS.register(bus);
        COMPONENTS.register(bus);
        ENTITIES.register(bus);
        MENUS.register(bus);
        if(net.neoforged.fml.ModList.get().isLoaded("curios"))NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.tick.PlayerTickEvent.Post event)->{
            var player=event.getEntity();
            if(!player.level().isClientSide()&&player.level().getGameTime()%20==0){
                var book=CurioBook.find(player);if(!book.isEmpty())Compendium.mapTick(book,player.level(),player);
            }
        });
        bus.addListener(Scriptorium::creativeTabs);
        bus.addListener(Scriptorium::capabilities);
        bus.addListener(CataloguePackets::register);
        NeoForge.EVENT_BUS.addListener((ChunkEvent.Load e) -> LibraryIndex.chunkChanged(e.getLevel(), e.getChunk().getPos().toLong()));
        NeoForge.EVENT_BUS.addListener((ChunkEvent.Unload e) -> LibraryIndex.chunkChanged(e.getLevel(), e.getChunk().getPos().toLong()));
    }

    public static ResourceLocation id(String name) {
        return ResourceLocation.fromNamespaceAndPath(ID, name);
    }

    private static void creativeTabs(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) {
            event.accept(LECTERN.get());
            event.accept(SHELF.get());
            event.accept(INLAY.get());
            event.accept(VOLUME.get());
            NewContent.ITEMS.forEach(v->{if((!(v.get() instanceof Volume vol)||OptionalVolumes.enabled(vol.kind))&&(Volumes.endless()||!(v.get() instanceof EndlessFluidVolume||v.get() instanceof EndlessItemVolume)))event.accept(v.get());});
        }
    }

    private static void capabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, SHELF_ENTITY.get(), (shelf, side) -> shelf.handler());
    }
}
