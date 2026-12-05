package dev.scriptorium;
import java.util.*;
import java.util.function.Supplier;
import net.minecraft.core.component.*;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.item.crafting.*;

final class Atlases {
    static final Supplier<DataComponentType<List<Inscription>>> PAGES=Scriptorium.COMPONENTS.register("atlas_pages",()->DataComponentType.<List<Inscription>>builder()
        .persistent(Inscription.CODEC.listOf()).networkSynchronized(Inscription.STREAM_CODEC.apply(ByteBufCodecs.list(8192))).build());
    static final Supplier<CartographicDesk> DESK=NewContent.furniture("cartographic_lectern",()->new CartographicDesk(net.minecraft.world.level.block.state.BlockBehaviour.Properties.ofFullCopy(Blocks.LECTERN)));
    static final Supplier<MenuType<AtlasMenu>> MENU=Scriptorium.MENUS.register("atlas",()->new MenuType<>(AtlasMenu::new,FeatureFlags.DEFAULT_FLAGS));
    static final Supplier<RecipeSerializer<WirelessBinding>> WIRELESS=NewContent.RECIPES.register("wireless_binding",()->new SimpleCraftingRecipeSerializer<>(WirelessBinding::new));
    static void init(){
        for(String type:List.of("creature","transport","seed","map","travel")){
            String id=switch(type){case "transport"->"creature_transporting_atlas";case "travel"->"atlas_of_travel";default->type+"_atlas";};
            Volumes.family(type,id,t->new AtlasVolume(type,t));
        }
        OptionalVolumes.init();
    }
    static CompoundTag tag(ItemStack s){return s.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();}
    static void edit(ItemStack s,java.util.function.Consumer<CompoundTag> f){CustomData.update(DataComponents.CUSTOM_DATA,s,f);}
    static boolean shelfable(ItemStack s){return s.getItem() instanceof Volume v?v.acceptsMount():s.is(Items.ENCHANTED_BOOK)||OptionalVolumes.spellbook(s);}
    static boolean multi(ItemStack s){return s.getItem() instanceof CompactionVolume || s.getItem() instanceof AtlasVolume || OptionalVolumes.spellbook(s);}
    static List<Inscription> pages(ItemStack s){return s.getItem() instanceof CompactionVolume ? CompactionVolume.available(s) : OptionalVolumes.spellbook(s)?IronBridge.pages(s):s.getOrDefault(PAGES.get(),List.of());}
    static void write(ItemStack s,Map<ItemKey,Integer> map){s.set(PAGES.get(),map.entrySet().stream().filter(e->e.getValue()>0).map(e->new Inscription(e.getKey(),e.getValue())).toList());}
    static LinkedHashMap<ItemKey,Integer> contents(ItemStack s){var m=new LinkedHashMap<ItemKey,Integer>();for(var row:pages(s))m.put(row.item(),row.count());return m;}
    static int insert(ItemStack book,ItemStack item,int limit,boolean sim){
        if(!IndexingBookmark.accepts(book,item))return 0;
        if(book.getItem() instanceof CompactionVolume)return CompactionVolume.insert(book,item,limit,sim,null);
        if(OptionalVolumes.spellbook(book))return IronBridge.insert(book,item,limit,sim);
        if(!(book.getItem() instanceof AtlasVolume v)||!v.allows(book,item)||limit<=0)return 0;
        return add(book,item,limit,v.capacity(),sim);
    }
    static int add(ItemStack book,ItemStack item,int limit,int capacity,boolean sim){
        var m=contents(book);int total=m.values().stream().mapToInt(Integer::intValue).sum();
        int moved=Math.min(Math.min(item.getCount(),limit),Math.max(0,capacity-total));
        if(moved>0&&!sim){m.merge(new ItemKey(item),moved,Integer::sum);write(book,m);}return moved;
    }
    static ItemStack take(ItemStack book,ItemKey key,int limit,boolean sim){
        if(book.getItem() instanceof CompactionVolume)return CompactionVolume.take(book,key,limit,sim);
        if(OptionalVolumes.spellbook(book))return IronBridge.take(book,key,limit,sim);
        var m=contents(book);int n=Math.min(Math.min(limit,key.sample().getMaxStackSize()),m.getOrDefault(key,0));if(n<=0)return ItemStack.EMPTY;
        if(!sim){m.compute(key,(k,v)->v-n);write(book,m);}return key.sample().copyWithCount(n);
    }
}
