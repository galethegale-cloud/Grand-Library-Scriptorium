package dev.scriptorium;

import java.util.function.Supplier;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;

final class Archivist {
    static final Supplier<AppendixLectern> APPENDIX = NewContent.furniture("appendix_lectern",
        () -> new AppendixLectern(BlockBehaviour.Properties.ofFullCopy(Blocks.LECTERN).noOcclusion()));
    static final Supplier<net.minecraft.world.level.block.entity.BlockEntityType<AppendixEntity>> APPENDIX_ENTITY=
        Scriptorium.ENTITIES.register("appendix_lectern",()->net.minecraft.world.level.block.entity.BlockEntityType.Builder.of(AppendixEntity::new,APPENDIX.get()).build(null));
    static final Supplier<RebindingTable> TABLE = NewContent.furniture("rebinding_table",
        () -> new RebindingTable(BlockBehaviour.Properties.ofFullCopy(Blocks.CARTOGRAPHY_TABLE)));
    static final Supplier<MenuType<RebindingMenu>> MENU = Scriptorium.MENUS.register("rebinding",
        () -> new MenuType<>(RebindingMenu::new,FeatureFlags.DEFAULT_FLAGS));
    static final Supplier<IndexingBookmark> BOOKMARK = NewContent.item("indexing_bookmark",IndexingBookmark::new);
    static final Supplier<Volume> OBLIVION = NewContent.item("volume_of_oblivion",
        () -> new Volume(new Item.Properties().stacksTo(1),"oblivion",0) {});
    static final Supplier<DataComponentType<ItemKey>> FILTER = Scriptorium.COMPONENTS.register("index_filter",
        () -> DataComponentType.<ItemKey>builder().persistent(ItemStack.SINGLE_ITEM_CODEC.xmap(ItemKey::new,ItemKey::sample)).networkSynchronized(ItemStack.STREAM_CODEC.map(ItemKey::new,ItemKey::sample)).build());
    static final Supplier<DataComponentType<Integer>> POLICY = Scriptorium.COMPONENTS.register("index_policy",
        () -> DataComponentType.<Integer>builder().persistent(com.mojang.serialization.Codec.intRange(0,7)).networkSynchronized(ByteBufCodecs.VAR_INT).build());
    static void init() {
        Volumes.family("compaction","compaction_volume",CompactionVolume::new);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(Archivist::tooltip);
    }
    private static void tooltip(net.neoforged.neoforge.event.entity.player.ItemTooltipEvent event) {
        var stack=event.getItemStack();
        if(stack.is(OBLIVION.get())) event.getToolTip().add(net.minecraft.network.chat.Component.translatable("oblivion.scriptorium.hint"));
        if(stack.getItem() instanceof Volume && (IndexingBookmark.policy(stack)!=0 || !IndexingBookmark.filter(stack).isEmpty()))
            event.getToolTip().add(IndexingBookmark.settings(stack));
    }
}
