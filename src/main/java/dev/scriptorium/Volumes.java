package dev.scriptorium;
import java.util.*;
import java.util.function.*;
import net.minecraft.core.component.*;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.material.Fluids;
import com.mojang.serialization.Codec;
import net.neoforged.neoforge.capabilities.*;
import net.neoforged.neoforge.fluids.SimpleFluidContent;

final class Volumes {
    static final String[] PREFIX={"","large_","grand_","master_"};
    static final Map<String,List<Supplier<? extends Volume>>> TYPES=new LinkedHashMap<>();
    static final Map<Item,Supplier<? extends Volume>> END=new LinkedHashMap<>();
    static final Supplier<DataComponentType<Integer>> AMOUNT=Scriptorium.COMPONENTS.register("resource_amount",()->DataComponentType.<Integer>builder().persistent(Codec.intRange(0,Integer.MAX_VALUE)).networkSynchronized(ByteBufCodecs.VAR_INT).build());
    static final Supplier<DataComponentType<SimpleFluidContent>> FLUID_KEY=Scriptorium.COMPONENTS.register("fluid_identity",()->DataComponentType.<SimpleFluidContent>builder().persistent(SimpleFluidContent.CODEC).networkSynchronized(SimpleFluidContent.STREAM_CODEC).build());
    static final Supplier<MenuType<LedgerMenu>> MENU=Scriptorium.MENUS.register("resource_ledger",()->new MenuType<>(LedgerMenu::new,FeatureFlags.DEFAULT_FLAGS));
    static final Supplier<RecipeSerializer<VolumeRecipe>> RECIPE=NewContent.RECIPES.register("volume_binding",()->new SimpleCraftingRecipeSerializer<>(VolumeRecipe::new));
    static {
        family("item","storage_volume",i->new StorageVolume(new Item.Properties().stacksTo(1),i));
        family("fluid","fluid_volume",i->new ResourceVolume("fluid","mB",i));
        family("energy","electric_volume",i->new ResourceVolume("energy","FE",i));
        family("experience","experience_volume",i->new ResourceVolume("experience","XP",i));
        for(Item s:List.of(Items.COBBLESTONE,Items.END_STONE,Items.NETHERRACK,Items.WATER_BUCKET,Items.LAVA_BUCKET)){
            String id=net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(s).getPath().replace("_bucket","");
            END.put(s,NewContent.item("unending_"+id+"_volume",()->s==Items.WATER_BUCKET?new EndlessFluidVolume(Fluids.WATER):s==Items.LAVA_BUCKET?new EndlessFluidVolume(Fluids.LAVA):new EndlessItemVolume(s)));
        }
    }
    static void family(String key,String name,IntFunction<? extends Volume> factory){
        var list=new ArrayList<Supplier<? extends Volume>>();for(int i=0;i<4;i++){final int tier=i;
            list.add(key.equals("item")&&i==0?Scriptorium.VOLUME:NewContent.item(PREFIX[i]+name,()->factory.apply(tier)));}
        TYPES.put(key,list);
    }
    static Volume at(String type,int tier){return TYPES.get(type).get(tier).get();}
    static boolean endless(){return !LibraryConfig.SPEC.isLoaded()||LibraryConfig.UNENDING.get();}
    static void init(net.neoforged.bus.api.IEventBus bus){bus.addListener(Volumes::capabilities);}
    static void capabilities(RegisterCapabilitiesEvent e){
        if(OptionalVolumes.MEK)MekBridge.register(e);
        if(OptionalVolumes.ARS)ArsBridge.register(e);
        var fluids=new ArrayList<net.minecraft.world.level.ItemLike>();TYPES.get("fluid").forEach(s->fluids.add(s.get()));
        for(var s:END.values())if(s.get() instanceof EndlessFluidVolume)fluids.add(s.get());
        e.registerItem(Capabilities.FluidHandler.ITEM,(s,c)->new VolumeTank(s,()->{}),fluids.toArray(net.minecraft.world.level.ItemLike[]::new));
        for(var s:TYPES.get("energy"))e.registerItem(Capabilities.EnergyStorage.ITEM,(stack,c)->new VolumeEnergy(stack,()->{}),s.get());
        e.registerBlockEntity(Capabilities.FluidHandler.BLOCK,Scriptorium.SHELF_ENTITY.get(),(s,c)->new ShelfResources(s));
        e.registerBlockEntity(Capabilities.EnergyStorage.BLOCK,Scriptorium.SHELF_ENTITY.get(),(s,c)->new ShelfResources(s));
    }
}
