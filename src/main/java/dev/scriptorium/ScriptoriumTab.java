package dev.scriptorium;

import java.util.LinkedHashSet;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

final class ScriptoriumTab {
    private static final DeferredRegister<CreativeModeTab> TABS=DeferredRegister.create(Registries.CREATIVE_MODE_TAB,Scriptorium.ID);
    static final Supplier<CreativeModeTab> LIBRARY=TABS.register("library",()->CreativeModeTab.builder()
        .title(Component.translatable("itemGroup.scriptorium.library"))
        .icon(()->new ItemStack(Scriptorium.LECTERN.get()))
        .displayItems((parameters,output)->items().forEach(output::accept))
        .build());
    static void register(IEventBus bus){TABS.register(bus);}
    static java.util.List<Item> items(){
        var order=new LinkedHashSet<Item>();
        order.add(NewContent.PRESS.get().asItem());order.add(NewContent.GNOSIS.get());order.add(NewContent.MARK.get());
        order.add(Scriptorium.LECTERN.get().asItem());order.add(Scriptorium.SHELF.get().asItem());order.add(Scriptorium.INLAY.get().asItem());
        for(var group:Volumes.TYPES.values())for(var item:group)order.add(item.get());
        if(Volumes.endless())Volumes.END.values().forEach(item->order.add(item.get()));
        NewContent.BAGS.forEach(item->order.add(item.get()));NewContent.CHAPTERS.values().forEach(item->order.add(item.get()));
        for(var supplier:NewContent.ITEMS){Item item=supplier.get();if(Volumes.endless()||!(item instanceof EndlessItemVolume||item instanceof EndlessFluidVolume))order.add(item);}
        order.removeIf(item->item instanceof Volume v&&!OptionalVolumes.enabled(v.kind));
        return java.util.List.copyOf(order);
    }
}
