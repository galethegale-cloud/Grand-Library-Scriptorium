package dev.scriptorium;
import java.util.*;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.*;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.capabilities.*;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
final class Bindery {
    static final Supplier<BinderyBlock> COMBINER=furniture("combiner_catalogue",0),PORT=furniture("library_interface",1),REQUESTER=furniture("requester",2), GRAND=furniture("grand_combiner_catalogue",5), PROCESSOR=furniture("processing_catalogue",6), SENTINEL=furniture("sentinel_lectern",7);
    static Supplier<BinderyBlock> furniture(String name,int role){return NewContent.furniture(name,()->role==0?new StandardCombinerBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.CHISELED_BOOKSHELF)):new BinderyBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.CHISELED_BOOKSHELF),role));}
    static final Supplier<BlockEntityType<BinderyEntity>> ENTITY=Scriptorium.ENTITIES.register("bindery",()->BlockEntityType.Builder.of(BinderyEntity::new,COMBINER.get(),PORT.get(),REQUESTER.get(),GRAND.get(),PROCESSOR.get(),SENTINEL.get(),GrandScriptorium.DESK.get()).build(null));
    static final Supplier<Item> LEAF=NewContent.item("pattern_leaf",()->new Item(new Item.Properties().stacksTo(1)));
    static final Supplier<MenuType<OrderMenu>> ORDERS=Scriptorium.MENUS.register("orders",()->new MenuType<>(OrderMenu::new,FeatureFlags.DEFAULT_FLAGS));
    static final DeferredRegister<EntityType<?>> MOBS=DeferredRegister.create(Registries.ENTITY_TYPE,Scriptorium.ID);
    static final Supplier<EntityType<BookWorm>> WORM=MOBS.register("bookworm",()->EntityType.Builder.of(BookWorm::new,MobCategory.CREATURE).sized(.72f,.59f).clientTrackingRange(8).build("scriptorium:bookworm"));
    static final Supplier<EntityType<BookKeeper>> KEEPER=MOBS.register("book_keeper",()->EntityType.Builder.of(BookKeeper::new,MobCategory.CREATURE).sized(1.05f,.72f).clientTrackingRange(8).build("scriptorium:book_keeper"));
    static final Supplier<Item> WORM_EGG=NewContent.item("bookworm_cocoon",()->new net.neoforged.neoforge.common.DeferredSpawnEggItem(WORM,0x8b734e,0x658573,new Item.Properties()));
    static final Supplier<Item> KEEPER_EGG=NewContent.item("book_keeper_binding",()->new net.neoforged.neoforge.common.DeferredSpawnEggItem(KEEPER,0x4c3841,0xc8ac67,new Item.Properties()));
    static void init(net.neoforged.bus.api.IEventBus bus){MOBS.register(bus);bus.addListener((EntityAttributeCreationEvent e)->{e.put(WORM.get(),BookWorm.attributes().build());e.put(KEEPER.get(),BookKeeper.createAttributes().build());});
        bus.addListener((RegisterCapabilitiesEvent e)->{
            e.registerBlockEntity(Capabilities.ItemHandler.BLOCK,ENTITY.get(),(b,c)->b.role()==1?b.port:null);
            e.registerBlockEntity(Capabilities.FluidHandler.BLOCK,ENTITY.get(),(b,c)->b.role()==1?b.fluids:null);
        });}
}
