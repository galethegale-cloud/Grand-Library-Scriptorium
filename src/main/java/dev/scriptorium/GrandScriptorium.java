package dev.scriptorium;

import java.util.function.Supplier;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;

final class GrandScriptorium {
    enum Part { LECTERN, SHELF, CONDUIT, NEST, ARCHIVE }
    static final Supplier<GrandPart> LECTERN=part("scriptorium_lectern",Part.LECTERN), SHELF=part("scriptorium_shelf",Part.SHELF),
        CONDUIT=part("gnosis_conduit",Part.CONDUIT), NEST=part("book_keeper_nest",Part.NEST), ARCHIVE=part("manuscript_archive",Part.ARCHIVE);
    static final Supplier<GrandDeskBlock> DESK=NewContent.furniture("scribes_desk",()->new GrandDeskBlock(properties()));
    static final Supplier<BlockEntityType<GrandRack>> RACK=Scriptorium.ENTITIES.register("scriptorium_pattern_rack",
        ()->BlockEntityType.Builder.of(GrandRack::new,SHELF.get(),ARCHIVE.get()).build(null));
    static final Supplier<MenuType<GrandMenu>> MENU=Scriptorium.MENUS.register("grand_scriptorium",
        ()->IMenuTypeExtension.create((id,inv,buf)->new GrandMenu(id,inv,buf.readVarInt(),null)));
    private static BlockBehaviour.Properties properties(){return BlockBehaviour.Properties.ofFullCopy(Blocks.CHISELED_BOOKSHELF).noOcclusion();}
    private static Supplier<GrandPart> part(String name,Part kind){return NewContent.furniture(name,()->new GrandPart(properties(),kind));}
    static void init(){}
}
