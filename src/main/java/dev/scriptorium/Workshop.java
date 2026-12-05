package dev.scriptorium;
import java.util.function.Supplier;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockBehaviour;
final class Workshop {
 static final Supplier<ScribeBlock> SCRIBE=NewContent.furniture("scribes_table",()->new ScribeBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.CARTOGRAPHY_TABLE)));
 static final Supplier<MenuType<ScribeMenu>> PATTERN=Scriptorium.MENUS.register("pattern_desk",()->new MenuType<>(ScribeMenu::new,FeatureFlags.DEFAULT_FLAGS));
 static final Supplier<MenuType<LibraryCraftMenu>> CRAFT=Scriptorium.MENUS.register("library_crafting",()->new MenuType<>(LibraryCraftMenu::new,FeatureFlags.DEFAULT_FLAGS));
 static final Supplier<MenuType<FurnitureMenu>> FURNITURE=Scriptorium.MENUS.register("furniture",()->net.neoforged.neoforge.common.extensions.IMenuTypeExtension.create((id,inv,buf)->new FurnitureMenu(id,inv,buf.readVarInt(),null)));
 static void init(){}
}
