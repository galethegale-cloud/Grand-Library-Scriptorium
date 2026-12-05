package dev.scriptorium;
import java.util.*;
import java.util.function.Supplier;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.core.registries.Registries;
import net.neoforged.neoforge.registries.DeferredRegister;

final class NewContent {
    static final List<Supplier<? extends Item>> ITEMS=new ArrayList<>();
    static <I extends Item> Supplier<I> item(String id,Supplier<I> maker){var reg=Scriptorium.ITEMS.register(id,maker);ITEMS.add(reg);return reg;}
    static <B extends Block> Supplier<B> furniture(String id,Supplier<B> maker){var reg=Scriptorium.BLOCKS.register(id,maker);item(id,()->new BlockItem(reg.get(),new Item.Properties()));return reg;}
    static Item.Properties props(){return new Item.Properties();}
    static final Supplier<Item> GNOSIS=item("gnosis",()->new Item(props().component(net.minecraft.core.component.DataComponents.ENCHANTMENT_GLINT_OVERRIDE,true)));
    static final Supplier<Bookmarker> MARK=item("bookmarker",()->new Bookmarker(props().stacksTo(1)));
    static final Supplier<GnosisPress> PRESS=furniture("gnosis_press",()->new GnosisPress(BlockBehaviour.Properties.ofFullCopy(Blocks.SMITHING_TABLE)));
    static final Supplier<CraftingWing> WING=Scriptorium.BLOCKS.register("crafting_wing",()->new CraftingWing(BlockBehaviour.Properties.ofFullCopy(Blocks.CRAFTING_TABLE)));
    static final Supplier<BlockEntityType<InlayEntity>> INLAY_ENTITY=Scriptorium.ENTITIES.register("inlay_cover",()->BlockEntityType.Builder.of(InlayEntity::new,Scriptorium.INLAY.get()).build(null));
    static final Supplier<MenuType<CraftingCatalogueMenu>> CRAFT_MENU=Scriptorium.MENUS.register("crafting_catalogue",()->new MenuType<>(CraftingCatalogueMenu::new,FeatureFlags.DEFAULT_FLAGS));
    static final Supplier<MenuType<CompendiumMenu>> BAG_MENU=Scriptorium.MENUS.register("compendium",()->new MenuType<>(CompendiumMenu::new,FeatureFlags.DEFAULT_FLAGS));
    static final List<Supplier<Compendium>> BAGS=new ArrayList<>();
    static final Map<String,Supplier<Item>> CHAPTERS=new LinkedHashMap<>();
    static final DeferredRegister<RecipeSerializer<?>> RECIPES=DeferredRegister.create(Registries.RECIPE_SERIALIZER,Scriptorium.ID);
    static final Supplier<RecipeSerializer<BindingRecipe>> BIND=RECIPES.register("binding",()->new SimpleCraftingRecipeSerializer<>(BindingRecipe::new));
    static {
        String[] tiers={"copper","iron","gold","diamond"};
        for(int i=0;i<tiers.length;i++){final int tier=i;BAGS.add(item(tiers[i]+"_compendium",()->new Compendium(tier)));}
        for(String id:List.of("crafting","stonecutting","smithing","cartography","map_filling"))CHAPTERS.put(id,item("chapter_of_"+id,()->new Item(props().stacksTo(1))));
    }
    static String chapter(ItemStack stack){for(var e:CHAPTERS.entrySet())if(stack.is(e.getValue().get()))return e.getKey();return "";}
    static void init(net.neoforged.bus.api.IEventBus bus){RECIPES.register(bus);bus.addListener(NewPackets::register);}
}
