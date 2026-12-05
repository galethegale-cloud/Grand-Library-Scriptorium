package dev.scriptorium;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.*;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder("scriptorium")
@PrefixGameTestTemplate(false)
public final class ArchivistGameTests {
    private static ItemStack stack(Item item,int n) { return new ItemStack(item,n); }
    private static ItemKey key(Item i) { return new ItemKey(stack(i,1)); }
    private static final BlockPos ROOT=new BlockPos(2,2,2);
    private static LibraryIndex local(GameTestHelper h) { return new LibraryIndex(h.getLevel(),h.absolutePos(ROOT)); }
    private static void appendix(GameTestHelper h,BlockPos p,Direction target) {
        h.setBlock(p,Archivist.APPENDIX.get().defaultBlockState().setValue(AppendixLectern.TARGET,target));
    }

    @GameTest(template="room") public static void chestIsLiveAndDuplicateFacesCountOnce(GameTestHelper h) {
        h.setBlock(ROOT,Scriptorium.LECTERN.get());
        appendix(h,ROOT.east(),Direction.SOUTH);appendix(h,ROOT.south(),Direction.EAST);
        var chestPos=ROOT.east().south();h.setBlock(chestPos,Blocks.CHEST);
        ChestBlockEntity chest=h.getBlockEntity(chestPos);
        var named=stack(Items.QUARTZ,12);named.set(DataComponents.CUSTOM_NAME,Component.literal("Rose quartz"));
        chest.setItem(0,named);
        var index=local(h);index.refresh();
        var rose=new ItemKey(named);
        h.assertTrue(index.count(rose)==12 && index.matching("rose").size()==1,"One physical inventory, exact components");
        h.assertTrue(index.file(stack(Items.QUARTZ,7),true)==7 && chest.getItem(1).isEmpty(),"Simulated deposit preserves chest");
        h.assertTrue(index.file(stack(Items.QUARTZ,7))==7 && chest.getItem(1).getCount()==7,"Terminal writes directly to chest");
        h.assertTrue(index.withdraw(rose,5).getCount()==5 && chest.getItem(0).getCount()==7,"Terminal withdrawal changes the original slot");
        chest.setItem(0,stack(Items.FEATHER,19));
        h.runAfterDelay(2,()->{
            index.refresh();h.assertTrue(index.count(rose)==0 && index.count(key(Items.FEATHER))==19,"External machine edits reach an open view");
            h.setBlock(chestPos,Blocks.AIR);
            h.runAfterDelay(2,()->{index.refresh();h.assertTrue(index.count(key(Items.FEATHER))==0 && index.withdraw(key(Items.FEATHER),2).isEmpty(),"Disconnected chest is absent");index.close();h.succeed();});
        });
    }

    @GameTest(template="room") public static void aDoubleChestHasOnlyOneCatalogueBalance(GameTestHelper h) {
        h.setBlock(ROOT,Scriptorium.LECTERN.get());appendix(h,ROOT.east(),Direction.SOUTH);
        appendix(h,ROOT.east(2),Direction.SOUTH);
        var first=ROOT.east().south();var second=first.east();
        var state=Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING,Direction.NORTH);
        h.setBlock(first,state.setValue(ChestBlock.TYPE,ChestType.LEFT));h.setBlock(second,state.setValue(ChestBlock.TYPE,ChestType.RIGHT));
        h.setBlock(first,state.setValue(ChestBlock.TYPE,ChestType.LEFT));
        ChestBlockEntity a=h.getBlockEntity(first),b=h.getBlockEntity(second);
        a.setItem(0,stack(Items.QUARTZ,7));b.setItem(0,stack(Items.QUARTZ,13));
        try(var index=local(h)){index.refresh();h.assertTrue(index.count(key(Items.QUARTZ))==20,"Two linked halves counted once");
            h.assertTrue(index.withdraw(key(Items.QUARTZ),64).getCount()==20 && a.isEmpty() && b.isEmpty(),"Both halves were real");}
        h.succeed();
    }

    @GameTest(template="room") public static void compactionUsesOneReversibleBalance(GameTestHelper h) {
        h.setBlock(ROOT,Scriptorium.SHELF.get());ShelfEntity shelf=h.getBlockEntity(ROOT);
        var book=new ItemStack(Volumes.at("compaction",0));shelf.mount(0,book);
        try(var index=local(h)){
            h.assertTrue(index.file(stack(Items.IRON_INGOT,18),true)==18 && CompactionVolume.forms(book).isEmpty(),"Dry run does not bind");
            h.assertTrue(index.file(stack(Items.IRON_INGOT,18))==18,"Accept ingots");index.refresh();
            h.assertTrue(index.count(key(Items.IRON_NUGGET))==162 && index.count(key(Items.IRON_INGOT))==18 && index.count(key(Items.IRON_BLOCK))==2,"Shared denominations");
            h.assertTrue(index.withdraw(key(Items.IRON_BLOCK),1).getCount()==1 && index.withdraw(key(Items.IRON_NUGGET),7).getCount()==7,"Mixed withdrawals");
            index.refresh();h.assertTrue(index.count(key(Items.IRON_INGOT))==8 && index.count(key(Items.IRON_BLOCK))==0 && CompactionVolume.balance(book)==74,"Remainders conserved");
            var saved=shelf.saveWithoutMetadata(h.getLevel().registryAccess());shelf.loadWithComponents(saved,h.getLevel().registryAccess());
            h.assertTrue(CompactionVolume.balance(shelf.book(0))==74 && CompactionVolume.forms(shelf.book(0)).size()==3,"Persisted conversion ratios and remainder");
            var b=new ItemStack(Volumes.at("compaction",0));shelf.mount(1,b);
            h.assertTrue(shelf.insert(1,stack(Items.OAK_LOG,4),4,false)==0 && CompactionVolume.forms(b).isEmpty(),"One-way recipe rejected");
            var named=stack(Items.IRON_BLOCK,1);named.set(DataComponents.CUSTOM_NAME,Component.literal("Keepsake"));
            h.assertTrue(index.file(named)==0,"Named resources cannot silently lose their identity");
            h.assertTrue(shelf.insert(1,stack(Items.GLOWSTONE_DUST,4),4,false)==0,"Nonreversible 2x2 crafting refused");
            h.assertTrue(shelf.insert(1,stack(Items.QUARTZ,4),4,false)==0,"Quartz block has no equal reverse recipe");
        } h.succeed();
    }

    @GameTest(template="room") public static void indexingAndOblivionOnlyVoidExactOverflow(GameTestHelper h) {
        h.setBlock(ROOT,Scriptorium.SHELF.get()); ShelfEntity shelf=h.getBlockEntity(ROOT);
        var standard=new ItemStack(Scriptorium.VOLUME.get());var preferred=standard.copy();
        var mark=new ItemStack(Archivist.BOOKMARK.get());mark.set(Archivist.POLICY.get(),5);mark.set(Archivist.FILTER.get(),key(Items.GRAVEL));IndexingBookmark.apply(mark,preferred);
        shelf.mount(0,standard);shelf.mount(1,preferred);
        var voider=new ItemStack(Archivist.OBLIVION.get());shelf.mount(2,voider);
        try(var index=local(h)){
            h.assertTrue(index.file(stack(Items.GRAVEL,6))==6 && StorageVolume.inscription(standard)==null && StorageVolume.inscription(preferred).count()==6,"Preferred reserved blank precedes general volume");
            h.assertTrue(index.file(stack(Items.FLINT,4))==4 && StorageVolume.inscription(standard).item().equals(key(Items.FLINT)),"Exact filter protects reserved bay");
            var max=StorageVolume.capacity(preferred,stack(Items.GRAVEL,1));
            for(int n=6;n<max;n+=64)shelf.insert(1,stack(Items.GRAVEL,Math.min(64,max-n)),64,false);
            h.assertTrue(index.file(stack(Items.GRAVEL,5))==0,"Unconfigured voider refuses everything");
            IndexingBookmark.apply(mark,voider);shelf.contentsChanged();
            appendix(h,ROOT.east(),Direction.EAST);var barrelPos=ROOT.east(2);h.setBlock(barrelPos,Blocks.BARREL);
            BarrelBlockEntity barrel=h.getBlockEntity(barrelPos);
            for(int i=0;i<barrel.getContainerSize();i++)barrel.setItem(i,stack(Items.STONE,64));
            barrel.setItem(0,stack(Items.GRAVEL,62));
            h.assertTrue(index.file(stack(Items.GRAVEL,6),true)==6 && barrel.getItem(0).getCount()==62,"Overflow simulation is non-destructive");
            h.assertTrue(index.file(stack(Items.GRAVEL,6))==6 && barrel.getItem(0).getCount()==64,"External storage gets two before the remaining four are voided");
            var rare=stack(Items.GRAVEL,2);rare.set(DataComponents.CUSTOM_NAME,Component.literal("Relic"));
            h.assertTrue(index.file(rare)==0,"Named variant returned intact");
            mark.remove(Archivist.FILTER.get());IndexingBookmark.apply(mark,preferred);
            h.assertTrue(!IndexingBookmark.accepts(preferred,stack(Items.GRAVEL,1)),"Unassigned reserved volume accepts no general deposits");
        }h.succeed();
    }

    @GameTest(template="room") public static void binderTransfersAndUpgradesWithoutEmptying(GameTestHelper h) {
        h.setBlock(ROOT,Archivist.TABLE.get());var p=h.makeMockPlayer(GameType.SURVIVAL);var pos=h.absolutePos(ROOT);p.setPos(pos.getX()+.5,pos.getY(),pos.getZ()+.5);
        var menu=new RebindingMenu(1,p.getInventory(),ContainerLevelAccess.create(h.getLevel(),pos));
        var a=new ItemStack(Scriptorium.VOLUME.get());var b=new ItemStack(Volumes.at("item",1));
        a.set(DataComponents.CUSTOM_NAME,Component.literal("Original"));b.set(DataComponents.CUSTOM_NAME,Component.literal("Bound journal"));
        StorageVolume.insert(a,stack(Items.QUARTZ,13),13,false);StorageVolume.insert(b,stack(Items.QUARTZ,3),3,false);
        menu.books.setItem(0,a);menu.books.setItem(1,b);
        h.assertTrue(menu.clickMenuButton(p,0)&&StorageVolume.inscription(menu.books.getItem(0))==null&&StorageVolume.inscription(menu.books.getItem(1)).count()==16,"Atomic consolidation");
        h.assertTrue(menu.books.getItem(0).getHoverName().getString().equals("Original")&&menu.books.getItem(1).get(DataComponents.CUSTOM_NAME).getString().equals("Bound journal"),"Each binding keeps its name");
        a=menu.books.getItem(1);menu.books.setItem(1,ItemStack.EMPTY);menu.books.setItem(0,a);
        h.assertTrue(!menu.clickMenuButton(p,1)&&menu.books.getItem(0)==a,"No charge or mutation without ingredients");
        for(int i=0;i<3;i++)p.getInventory().setItem(i,new ItemStack(Volumes.at("item",1)));
        p.getInventory().setItem(3,new ItemStack(NewContent.GNOSIS.get()));p.getInventory().setItem(4,new ItemStack(Items.DIAMOND_BLOCK));
        h.assertTrue(menu.clickMenuButton(p,1)&&menu.books.getItem(0).is(Volumes.at("item",2))&&StorageVolume.inscription(menu.books.getItem(0)).count()==16 && p.getInventory().getItem(4).isEmpty(),"Paid upgrade keeps contents");
        var other=new ItemStack(Scriptorium.VOLUME.get());StorageVolume.insert(other,stack(Items.DIAMOND,1),1,false);menu.books.setItem(1,other);
        h.assertTrue(!menu.clickMenuButton(p,0) && StorageVolume.inscription(menu.books.getItem(0)).count()==16 && StorageVolume.inscription(other).count()==1,"Mismatched books unchanged");
        h.succeed();
    }

    @GameTest(template="room") public static void fluidLedgerSelectsItsFluidAndConservesContainers(GameTestHelper h) {
        var backing=new FluidTank(4000);backing.fill(new FluidStack(Fluids.WATER,2000),IFluidHandler.FluidAction.EXECUTE);
        var face=new ExternalStorage.Face(h.absolutePos(ROOT),Direction.UP);
        var entry=new AppendixTank(face,0,backing.getFluidInTank(0).copy(),4000);
        var p=h.makeMockPlayer(GameType.SURVIVAL);p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.BUCKET));
        h.assertTrue(entry.transfer(backing,p,true) && p.getMainHandItem().is(Items.WATER_BUCKET) && backing.getFluidAmount()==1000,"Drain into the real bucket");
        h.assertTrue(entry.transfer(backing,p,false) && p.getMainHandItem().is(Items.BUCKET) && backing.getFluidAmount()==2000,"Return same fluid");
        backing.setFluid(new FluidStack(Fluids.LAVA,3000));
        h.assertTrue(!entry.transfer(backing,p,true) && p.getMainHandItem().is(Items.BUCKET),"A stale water row cannot drain lava");
        if(net.neoforged.fml.ModList.get().isLoaded("mekanism")) {
            appendix(h,ROOT,Direction.EAST);
            var tank=BuiltInRegistries.BLOCK.get(ResourceLocation.parse("mekanism:basic_fluid_tank"));h.setBlock(ROOT.east(),tank);
            try(var index=local(h)) {index.refresh();var attached=index.external.tanks();
                h.assertTrue(attached.size()==1,"Actual Mekanism tank capability");
                var handler=attached.values().iterator().next();p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.WATER_BUCKET));
                var menu=new LedgerMenu(1,p.getInventory(),index);p.setPos(index.origin.getX()+.5,index.origin.getY(),index.origin.getZ()+.5);
                menu.update();h.assertTrue(menu.getSlot(0).getItem().is(Archivist.APPENDIX.get().asItem()) && menu.clickMenuButton(p,2) && handler.getFluidInTank(0).getAmount()==1000,"Fill real Mekanism tank from network ledger");
                h.assertTrue(menu.clickMenuButton(p,3) && p.getMainHandItem().is(Items.WATER_BUCKET) && handler.getFluidInTank(0).isEmpty(),"Drain real Mekanism tank from ledger");
            }
        } h.succeed();
    }

    @GameTest(template="room") public static void reversibleSquareAndRetiredRecipesPreserveBaseUnits(GameTestHelper h) {
        h.setBlock(ROOT,Scriptorium.SHELF.get());ShelfEntity shelf=h.getBlockEntity(ROOT);
        var book=new ItemStack(Volumes.at("compaction",0));shelf.mount(0,book);
        h.assertTrue(shelf.insert(0,stack(Items.ECHO_SHARD,11),11,false)==11,"Use the reversible 2 by 2 test-pack recipe");
        try(var index=local(h)){
            h.assertTrue(index.withdraw(key(Items.REINFORCED_DEEPSLATE),2).getCount()==2 && CompactionVolume.balance(book)==3,"Two four-unit blocks leave three shards");
        }
        var retired=new ItemStack(Volumes.at("compaction",0));
        retired.set(Atlases.PAGES.get(),List.of(new Inscription(key(Items.FEATHER),1),new Inscription(key(Items.DIAMOND_BLOCK),9)));
        retired.set(Volumes.AMOUNT.get(),13);shelf.mount(1,retired);
        h.assertTrue(CompactionVolume.forms(retired).size()==1 && CompactionVolume.take(retired,key(Items.DIAMOND_BLOCK),2,false).isEmpty(),"Unavailable reverse recipe disables the old conversion");
        h.assertTrue(shelf.extract(1,20,false).getCount()==13 && CompactionVolume.forms(retired).isEmpty(),"All original units are recoverable and the depleted book can rebind");
        h.succeed();
    }

    @GameTest(template="room") public static void bookmarkBindsRemoteFaceAndSurvivesReload(GameTestHelper h) {
        appendix(h,ROOT,Direction.DOWN);var chest=ROOT.offset(3,0,2);h.setBlock(chest,Blocks.BARREL);
        var level=h.getLevel();var player=h.makeMockPlayer(GameType.SURVIVAL);
        var mark=new ItemStack(NewContent.MARK.get());player.setItemInHand(InteractionHand.MAIN_HAND,mark);
        NewContent.MARK.get().onItemUseFirst(mark,WorkshopGameTests.hit(player,h.absolutePos(chest)));
        player.setShiftKeyDown(true);
        NewContent.MARK.get().onItemUseFirst(mark,WorkshopGameTests.hit(player,h.absolutePos(ROOT)));
        AppendixEntity be=h.getBlockEntity(ROOT);
        h.assertTrue(be.target().pos().equals(h.absolutePos(chest))&&be.target().side()==Direction.UP,"Non-touching external face");
        var data=be.saveWithoutMetadata(level.registryAccess());
        var reloaded=new AppendixEntity(h.absolutePos(ROOT),be.getBlockState());reloaded.loadWithComponents(data,level.registryAccess());
        h.assertTrue(be.target().equals(reloaded.target()),"Remote target and side survive reload");
        try(var index=local(h)){h.assertTrue(index.file(new ItemStack(Items.BLUE_SHULKER_BOX))==1,"External barrel accepts a portable container");
            h.assertTrue(index.withdraw(key(Items.BLUE_SHULKER_BOX),1).getCount()==1,"Remove the same external container");}
        NewContent.MARK.get().onItemUseFirst(mark,WorkshopGameTests.hit(player,h.absolutePos(ROOT)));
        h.assertTrue(be.target().pos().equals(h.absolutePos(ROOT).below()),"Repeat binding restores the adjacent port");
        h.succeed();
    }

    @GameTest(template="room") public static void interfaceStoresFluidBeforeVoidingExactOverflow(GameTestHelper h) {
        h.setBlock(ROOT,Bindery.PORT.get());h.setBlock(ROOT.east(),Scriptorium.SHELF.get());ShelfEntity shelf=h.getBlockEntity(ROOT.east());
        var book=new ItemStack(Volumes.at("fluid",0));shelf.mount(0,book);var volume=(ResourceVolume)book.getItem();
        var network=h.getLevel().getCapability(net.neoforged.neoforge.capabilities.Capabilities.FluidHandler.BLOCK,h.absolutePos(ROOT),Direction.UP);
        var oblivion=new ItemStack(Archivist.OBLIVION.get());shelf.mount(1,oblivion);
        var mark=new ItemStack(Archivist.BOOKMARK.get());mark.set(Archivist.FILTER.get(),key(Items.WATER_BUCKET));IndexingBookmark.apply(mark,oblivion);shelf.contentsChanged();
        var water=new FluidStack(Fluids.WATER,volume.capacity()+350);
        h.assertTrue(network!=null && network.fill(water,IFluidHandler.FluidAction.SIMULATE)==water.getAmount() && volume.amount(book)==0,"Simulate whole deposit");
        h.assertTrue(network.fill(water,IFluidHandler.FluidAction.EXECUTE)==water.getAmount() && volume.amount(book)==volume.capacity(),"Real tank fills before 350 mB are discarded");
        h.assertTrue(network.fill(new FluidStack(Fluids.LAVA,1000),IFluidHandler.FluidAction.EXECUTE)==0,"Unmatched fluid remains with sender");
        h.assertTrue(network.drain(water,IFluidHandler.FluidAction.EXECUTE).getAmount()==volume.capacity() && volume.amount(book)==0,"Only genuinely stored fluid is withdrawable");
        h.succeed();
    }

    @GameTest(template="room") public static void keeperCraftsAgainstTheRealBarrel(GameTestHelper h) {
        h.setBlock(ROOT,Bindery.COMBINER.get());appendix(h,ROOT.east(),Direction.EAST);h.setBlock(ROOT.east(2),Blocks.BARREL);
        BinderyEntity desk=h.getBlockEntity(ROOT);BarrelBlockEntity barrel=h.getBlockEntity(ROOT.east(2));
        var keeper=h.spawn(Bindery.KEEPER.get(),2,2,3);keeper.assign(h.getLevel(),desk,h.makeMockPlayer(GameType.SURVIVAL));
        var wanted=key(Items.OAK_PLANKS);
        desk.patterns.set(0,BinderyGameTests.pattern(h,List.of(stack(Items.OAK_LOG,1)),1,1));
        for(int i=0;i<barrel.getContainerSize();i++)barrel.setItem(i,stack(Items.STONE,64));
        barrel.setItem(0,stack(Items.OAK_LOG,2));barrel.setItem(1,stack(Items.OAK_PLANKS,62));
        try(var index=local(h)){
            h.assertTrue(!new LibraryCrafting(index).advance(wanted,desk) && barrel.getItem(0).getCount()==2 && barrel.getItem(1).getCount()==62,"A partial output fit consumes nothing");
            barrel.setItem(1,stack(Items.OAK_PLANKS,60));
            h.assertTrue(new LibraryCrafting(index).advance(wanted,desk) && barrel.getItem(0).getCount()==1 && barrel.getItem(1).getCount()==64,"Exactly one external input and four outputs");
        } h.succeed();
    }
}
