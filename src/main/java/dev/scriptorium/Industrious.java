package dev.scriptorium;

import java.util.function.Supplier;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;

final class Industrious {
    static final Supplier<MasterIndexBlock> INDEX=NewContent.furniture("master_index",()->new MasterIndexBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.CARTOGRAPHY_TABLE)));
    static final Supplier<ScribeTool> LEDGER=tool("scribes_ledger",ScribeTool.Kind.LEDGER);
    static final Supplier<ScribeTool> MANUSCRIPT=tool("recursive_manuscript",ScribeTool.Kind.MANUSCRIPT);
    static final Supplier<ScribeTool> QUILL=tool("enchanted_quill",ScribeTool.Kind.QUILL);
    static final Supplier<ScribeTool> SEAL=tool("fulfilment_seal",ScribeTool.Kind.SEAL);
    static final Supplier<MenuType<WorkLedgerMenu>> MENU=Scriptorium.MENUS.register("work_ledger",()->new MenuType<>(WorkLedgerMenu::new,FeatureFlags.DEFAULT_FLAGS));
    private static Supplier<ScribeTool> tool(String id,ScribeTool.Kind kind){return NewContent.item(id,()->new ScribeTool(kind));}
    static void init(){}
}
