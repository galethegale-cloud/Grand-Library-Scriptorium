package dev.scriptorium;
import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder("scriptorium") @PrefixGameTestTemplate(false)
public final class ReadingRoomTests{
    static final BlockPos ROOT=new BlockPos(1,2,1);
    static UseOnContext hit(Player p,BlockPos pos){p.setPos(Vec3.atCenterOf(pos));return new UseOnContext(p,InteractionHand.MAIN_HAND,new BlockHitResult(Vec3.atCenterOf(pos),Direction.UP,pos,false));}
    @GameTest(template="room") public static void bookmarkAndShelf(GameTestHelper h){
        var l=h.getLevel();BlockPos desk=h.absolutePos(ROOT),far=desk.offset(3,0,2);
        l.setBlockAndUpdate(desk,Scriptorium.LECTERN.get().defaultBlockState());l.setBlockAndUpdate(far,Scriptorium.SHELF.get().defaultBlockState());
        Player p=h.makeMockPlayer(GameType.SURVIVAL);ItemStack mark=new ItemStack(NewContent.MARK.get());p.setItemInHand(InteractionHand.MAIN_HAND,mark);
        try(var index=new LibraryIndex(l,desk)){
            index.refresh();h.assertTrue(index.shelfCount()==0,"Separated shelf starts outside network");
            NewContent.MARK.get().onItemUseFirst(mark,hit(p,desk));NewContent.MARK.get().onItemUseFirst(mark,hit(p,far));index.refresh();
            h.assertTrue(index.shelfCount()==1,"Bookmark links across air");
            var saved=LibraryLinks.get(l).save(new net.minecraft.nbt.CompoundTag(),l.registryAccess());
            h.assertTrue(saved.getList("Threads",net.minecraft.nbt.Tag.TAG_LONG_ARRAY).size()>=1,"Link persisted");
            ItemStack vol=new ItemStack(Scriptorium.VOLUME.get());p.setItemInHand(InteractionHand.MAIN_HAND,vol);p.setShiftKeyDown(true);
            Scriptorium.VOLUME.get().onItemUseFirst(vol,hit(p,desk));h.assertTrue(vol.isEmpty()&&index.file(new ItemStack(Items.DIRT,4))==4,"Shelf volume via lectern");
            p.setShiftKeyDown(false);p.setItemInHand(InteractionHand.MAIN_HAND,mark);NewContent.MARK.get().onItemUseFirst(mark,hit(p,far));
            index.refresh();h.assertTrue(index.shelfCount()==0,"Unlinked shelf disconnected");
        }h.succeed();
    }
    @GameTest(template="room") public static void pressAndWing(GameTestHelper h){
        var level=h.getLevel();var pos=h.absolutePos(ROOT);var p=h.makeMockPlayer(GameType.SURVIVAL);level.setBlockAndUpdate(pos,NewContent.PRESS.get().defaultBlockState());p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.GOLD_INGOT));p.giveExperienceLevels(1);NewContent.PRESS.get().useItemOn(p.getMainHandItem(),level.getBlockState(pos),level,pos,p,InteractionHand.MAIN_HAND,new BlockHitResult(Vec3.atCenterOf(pos),Direction.UP,pos,false));h.assertTrue(p.experienceLevel==0&&p.getInventory().countItem(NewContent.GNOSIS.get())==1,"Gnosis costs both inputs");level.setBlockAndUpdate(pos,Scriptorium.LECTERN.get().defaultBlockState());p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(NewContent.CHAPTERS.get("crafting").get()));Scriptorium.LECTERN.get().useItemOn(p.getMainHandItem(),level.getBlockState(pos),level,pos,p,InteractionHand.MAIN_HAND,new BlockHitResult(Vec3.atCenterOf(pos),Direction.UP,pos,false));h.assertTrue(level.getBlockState(pos.east()).is(NewContent.WING.get())&&level.getBlockState(pos).getValue(CatalogueLectern.WORKBENCH),"Wing installed on reader left");try(var index=new LibraryIndex(level,pos)){var menu=new CraftingCatalogueMenu(3,p.getInventory(),index);menu.getSlot(36).set(new ItemStack(Items.OAK_LOG));h.assertTrue(menu.getSlot(45).getItem().is(Items.OAK_PLANKS),"Built-in crafting result");}level.destroyBlock(pos.east(),true);h.assertTrue(!level.getBlockState(pos).getValue(CatalogueLectern.WORKBENCH),"Wing removed");h.succeed();
    }
    @GameTest(template="room") public static void bagPersistsAndPages(GameTestHelper h){var p=h.makeMockPlayer(GameType.SURVIVAL);var book=new ItemStack(NewContent.BAGS.get(3).get());p.setItemInHand(InteractionHand.MAIN_HAND,book);var menu=new CompendiumMenu(1,p.getInventory(),book);menu.getSlot(0).set(new ItemStack(Items.BOOK,3));menu.clickMenuButton(p,1);menu.getSlot(0).set(new ItemStack(Items.DIAMOND,2));menu.clickMenuButton(p,1);menu.getSlot(35).set(new ItemStack(Items.INK_SAC,5));menu.getSlot(36).set(new ItemStack(NewContent.CHAPTERS.get("crafting").get()));var reopened=new CompendiumMenu(2,p.getInventory(),book);h.assertTrue(reopened.getSlot(0).getItem().getCount()==3&&reopened.getSlot(36).hasItem(),"Bag and chapter persisted");reopened.clickMenuButton(p,1);h.assertTrue(reopened.getSlot(0).getItem().is(Items.DIAMOND),"Second page distinct");reopened.clickMenuButton(p,1);h.assertTrue(reopened.getSlot(35).getItem().getCount()==5,"Slot 108 retained");h.succeed();}
}
