package dev.scriptorium;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.phys.*;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder("scriptorium") @PrefixGameTestTemplate(false)
public final class IndustriousGameTests {
    static final BlockPos ORIGIN=new BlockPos(2,2,2);
    static ItemStack s(Item item){return new ItemStack(item);}
    static ItemKey key(Item item){return new ItemKey(s(item));}
    static ItemStack leaf(ItemStack in,ItemStack out,ItemStack by){
        var slots=NonNullList.withSize(9,ItemStack.EMPTY);slots.set(0,in);slots.set(6,out);slots.set(7,by);
        var leaf=s(Bindery.LEAF.get());if(!ProcessPattern.write(leaf,slots))throw new IllegalStateException("Invalid test pattern");return leaf;
    }
    record Rig(BinderyEntity bench,ShelfEntity shelf,BookKeeper keeper,Player player,BlockPos machine){
        LibraryIndex lib(){return bench.index();}
        long count(Item item){return lib().count(key(item));}
    }
    static Rig rig(GameTestHelper h,Block machine){
        var l=h.getLevel();var pos=h.absolutePos(ORIGIN);
        l.setBlockAndUpdate(pos,Bindery.PROCESSOR.get().defaultBlockState());
        l.setBlockAndUpdate(pos.west(),Scriptorium.SHELF.get().defaultBlockState());
        var target=pos.south();l.setBlockAndUpdate(target,machine.defaultBlockState());
        var shelf=(ShelfEntity)l.getBlockEntity(pos.west());for(int i=0;i<5;i++)shelf.mount(i,s(Scriptorium.VOLUME.get()));
        var bench=(BinderyEntity)l.getBlockEntity(pos);
        var keeper=h.spawn(Bindery.KEEPER.get(),2,3,2);keeper.setNoAi(true);keeper.setNoGravity(true);
        keeper.setPos(pos.getX()+.65,pos.getY()+1.1,pos.getZ()+.5);
        var player=h.makeMockPlayer(GameType.SURVIVAL);player.setPos(pos.getCenter());
        h.assertTrue(keeper.assign(l,bench,player),"Keeper accepts processor");
        return new Rig(bench,shelf,keeper,player,target);
    }
    static BinderyEntity combiner(GameTestHelper h,Rig r){
        var pos=r.bench.getBlockPos().east();var l=h.getLevel();l.setBlockAndUpdate(pos,Bindery.GRAND.get().defaultBlockState());
        var desk=(BinderyEntity)l.getBlockEntity(pos);h.assertTrue(r.keeper.assign(l,desk,r.player),"Keeper accepts both desks");return desk;
    }
    static UseOnContext hit(Player p,BlockPos pos,Direction face){return new UseOnContext(p,InteractionHand.MAIN_HAND,new BlockHitResult(Vec3.atCenterOf(pos),face,pos,false));}
    @GameTest(template="room",timeoutTicks=350) public static void realFurnaceReloadAndExclusiveKeeper(GameTestHelper h){
        var r=rig(h,Blocks.FURNACE);var l=h.getLevel();var c=combiner(h,r);
        r.bench.patterns.set(0,leaf(s(Items.RAW_IRON),s(Items.IRON_INGOT),ItemStack.EMPTY));c.patterns.set(17,BinderyGameTests.pattern(h,List.of(s(Items.OAK_LOG)),1,1));
        r.lib().file(new ItemStack(Items.RAW_IRON,2));r.lib().file(s(Items.OAK_LOG));
        ((FurnaceBlockEntity)l.getBlockEntity(r.machine)).setItem(1,s(Items.COAL));
        r.bench.enqueue(key(Items.IRON_INGOT));
        h.runAtTickTime(55,()->{
            h.assertTrue(r.bench.machine.phase()==2 && r.count(Items.RAW_IRON)==1 && r.count(Items.IRON_INGOT)==0,"Ingredient actually in firing furnace");
            var tag=r.bench.saveWithFullMetadata(l.registryAccess());r.bench.loadWithComponents(tag,l.registryAccess());
            c.enqueue(key(Items.OAK_PLANKS));
        });
        h.runAtTickTime(105,()->h.assertTrue(r.count(Items.OAK_PLANKS)==0 && !c.hasKeeper() && r.keeper.lastObserveTick>=0,"A supervising Keeper cannot also craft at its other station"));
        h.succeedWhen(()->{
            h.assertTrue(r.count(Items.IRON_INGOT)==1 && r.count(Items.RAW_IRON)==1 && r.count(Items.OAK_PLANKS)==4,"Smelt once across reload and resume the waiting craft");
            h.assertTrue(!r.bench.machine.active()&&r.keeper.lastCraftTick>r.keeper.lastObserveTick,"Writing animation begins after observing");
        });
    }
    @GameTest(template="room",timeoutTicks=340) public static void mixedChainBecomesRealNuggets(GameTestHelper h){
        var r=rig(h,Blocks.FURNACE);var c=combiner(h,r);
        ((FurnaceBlockEntity)h.getLevel().getBlockEntity(r.machine)).setItem(1,s(Items.COAL));
        r.bench.patterns.set(0,leaf(s(Items.RAW_IRON),s(Items.IRON_INGOT),ItemStack.EMPTY));
        c.patterns.set(0,BinderyGameTests.pattern(h,List.of(s(Items.IRON_INGOT)),1,1));
        r.lib().file(s(Items.RAW_IRON));
        var chain=new ManuscriptPlan(new LibraryCrafting(r.lib())).plan(key(Items.IRON_NUGGET),c);
        h.assertTrue(chain.size()==2&&chain.getFirst().desk()==r.bench,"Preview orders physical smelting before ordinary crafting");
        ScribeTool.manuscript(r.lib(),r.player,s(Items.IRON_NUGGET),true);
        h.succeedWhen(()->h.assertTrue(r.count(Items.IRON_NUGGET)==9&&r.count(Items.IRON_INGOT)==0&&r.count(Items.RAW_IRON)==0&&c.queued()==0,"Root request resumes after actual furnace output"));
    }
    @GameTest(template="room") public static void countedScribeGhostsAndQuill(GameTestHelper h){
        var r=rig(h,Blocks.BARREL);var m=new ScribeMenu(4,r.player.getInventory(),r.lib());
        h.assertTrue(m.clickMenuButton(r.player,2),"Select machine pattern");m.clickMenuButton(r.player,3);
        for(int i:new int[]{0,6,7}){
            m.setCarried(new ItemStack(i==0?Items.WHEAT:i==6?Items.BREAD:Items.WHEAT_SEEDS,i==0?3:1));
            m.clicked(i,0,ClickType.PICKUP,r.player);
        }
        m.setCarried(s(Bindery.LEAF.get()));m.clicked(9,0,ClickType.PICKUP,r.player);
        h.assertTrue(m.clickMenuButton(r.player,0),"Inscribe through normal menu action");
        var pattern=m.paper.getItem(1);
        h.assertTrue(ProcessPattern.stacks(pattern,false).getFirst().getCount()==3 && ProcessPattern.stacks(pattern,true).size()==2 && ProcessPattern.requiredOutputs(pattern).size()==1,"Counts and chance policy survive inscription");
        var inventory=r.player.getInventory();inventory.setItem(2,s(Bindery.LEAF.get()));
        h.assertTrue(Industrious.QUILL.get().copyPattern(r.player,pattern)&&inventory.items.stream().filter(x->ItemStack.matches(x,pattern)).count()==1,"Copy consumes one blank and retains counted components");
        h.assertTrue(!ProcessPattern.blank(pattern)&&ProcessPattern.fits(pattern,true)&&!ProcessPattern.fits(pattern,false),"Crafting and machine books stay in the correct bays");h.succeed();
    }
    @GameTest(template="room") public static void grandIndexAndLivePatternBays(GameTestHelper h){
        var r=rig(h,Blocks.BARREL);var c=combiner(h,r);var l=h.getLevel();var at=new FurnitureMenu.LevelView(l,c.getBlockPos());var p=r.player;
        var first=new FurnitureMenu(1,p.getInventory(),5,at);var second=new FurnitureMenu(2,p.getInventory(),5,at);
        var plank=BinderyGameTests.pattern(h,List.of(s(Items.OAK_LOG)),1,1);
        first.setCarried(plank.copy());first.clicked(17,0,ClickType.PICKUP,p);
        second.setCarried(plank.copy());second.clicked(16,0,ClickType.PICKUP,p);
        h.assertTrue(first.locals==18 && !c.patterns.get(17).isEmpty()&&!c.patterns.get(16).isEmpty(),"Two readers edit separate live bays without clobbering patterns");
        var tag=c.saveWithFullMetadata(l.registryAccess());c.loadWithComponents(tag,l.registryAccess());h.assertTrue(c.patterns.get(17).is(Bindery.LEAF.get()),"Eighteenth bay survives reload");
        var idx=new WorkLedgerMenu(3,p.getInventory(),r.lib(),false,false);idx.filter(p,"minecraft:oak_planks");
        h.assertTrue(idx.rows.size()==1 && idx.clickMenuButton(p,2)&&c.queued()==1,"Master Index searches and queues a filed pattern");
        var ledger=new WorkLedgerMenu(4,p.getInventory(),r.lib(),true,false);
        h.assertTrue(ledger.rows.size()==1&&ledger.clickMenuButton(p,2)&&c.queued()==0,"Live ledger finds and cancels an unstarted batch");
        var handheld=s(Industrious.LEDGER.get());p.setItemInHand(InteractionHand.MAIN_HAND,handheld);
        Atlases.edit(handheld,t->{t.putLong("Desk",r.bench.getBlockPos().asLong());t.putString("Dimension",l.dimension().location().toString());});
        h.assertTrue(ScribeTool.canRead(p,l,r.bench.getBlockPos()),"Bound portable ledger opens in range");p.setPos(p.getX()+512,p.getY(),p.getZ());h.assertTrue(!ScribeTool.canRead(p,l,r.bench.getBlockPos()),"Out-of-range ledger closes");h.succeed();
    }
    @GameTest(template="room",timeoutTicks=100) public static void sentinelAndFulfilmentSeal(GameTestHelper h){
        var r=rig(h,Blocks.BARREL);var c=combiner(h,r);var l=h.getLevel();var pos=r.shelf.getBlockPos().north();
        l.setBlockAndUpdate(pos,Bindery.SENTINEL.get().defaultBlockState());var sentinel=(BinderyEntity)l.getBlockEntity(pos);
        var m=new FurnitureMenu(1,r.player.getInventory(),7,new FurnitureMenu.LevelView(l,pos));m.setCarried(s(Items.OAK_PLANKS));m.clicked(0,0,ClickType.PICKUP,r.player);
        h.assertTrue(m.numeric(r.player,0,6),"Sentinel accepts numeric thresholds");
        c.patterns.set(0,BinderyGameTests.pattern(h,List.of(s(Items.OAK_LOG)),1,1));r.lib().file(new ItemStack(Items.OAK_LOG,2));
        h.runAtTickTime(12,()->{
            h.assertTrue(l.getSignal(pos,Direction.NORTH)==15,"Missing stock powers neighbor");
            var target=new ItemStack(Items.OAK_PLANKS,6);
            ScribeTool.fulfil(r.lib(),r.player,target);ScribeTool.fulfil(r.lib(),r.player,target);
            h.assertTrue(c.queued()==2,"Repeated seals order exactly two four-plank batches");
        });
        h.runAtTickTime(64,()->{
            h.assertTrue(r.count(Items.OAK_PLANKS)==8 && l.getSignal(pos,Direction.UP)==0,"Threshold clears as real stock arrives");
            ScribeTool.fulfil(r.lib(),r.player,new ItemStack(Items.OAK_PLANKS,6));
            h.assertTrue(r.count(Items.OAK_PLANKS)==2 && r.player.getInventory().countItem(Items.OAK_PLANKS)==6,"Claim delivers exactly selected quantity");
            m.clickMenuButton(r.player,4);
        });
        h.runAtTickTime(83,()->{h.assertTrue(!sentinel.signal && sentinel.signalAbove,"Inverted threshold observes remaining stock");h.succeed();});
    }
    @GameTest(template="room") public static void remoteFacesStaleOutputAndSharedClaim(GameTestHelper h){
        var r=rig(h,Blocks.BARREL);var l=h.getLevel();var pos=r.bench.getBlockPos();var far=pos.east(3);
        l.setBlockAndUpdate(far,Blocks.BARREL.defaultBlockState());var mark=s(NewContent.MARK.get());r.player.setItemInHand(InteractionHand.MAIN_HAND,mark);
        Atlases.edit(mark,t->t.putInt("Mode",6));NewContent.MARK.get().onItemUseFirst(mark,hit(r.player,far,Direction.WEST));NewContent.MARK.get().onItemUseFirst(mark,hit(r.player,pos,Direction.NORTH));
        h.assertTrue(r.bench.machine.endpoint(true).equals(new ExternalStorage.Face(far,Direction.WEST)),"Bookmarker retains exact remote output and side");
        var p=leaf(s(Items.COBBLESTONE),s(Items.GRAVEL),ItemStack.EMPTY);r.bench.patterns.set(0,p);r.lib().file(new ItemStack(Items.COBBLESTONE,2));
        var barrel=(BarrelBlockEntity)l.getBlockEntity(far);barrel.setItem(0,s(Items.GRAVEL));
        h.assertTrue(!r.bench.machine.start(r.lib(),p,0)&&r.count(Items.COBBLESTONE)==2,"Pre-existing output cannot satisfy a fresh job");
        barrel.setItem(0,ItemStack.EMPTY);h.assertTrue(r.bench.machine.start(r.lib(),p,0),"New batch acquires the shared machine");
        h.assertTrue(!MachineClaims.get(l).available(pos.west(),List.of(far)),"Second catalogue cannot share a working endpoint");
        var nbt=r.bench.saveWithFullMetadata(l.registryAccess());r.bench.loadWithComponents(nbt,l.registryAccess());h.assertTrue(r.bench.machine.endpoint(true).pos().equals(far)&&r.bench.machine.phase()==1,"Remote face and unsent physical input saved");
        l.destroyBlock(pos,false);h.assertTrue(MachineClaims.get(l).available(pos.west(),List.of(far)),"Breaking catalogue releases both machine claims");
        int dropped=l.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,new AABB(pos).inflate(1)).stream().filter(e->e.getItem().is(Items.COBBLESTONE)).mapToInt(e->e.getItem().getCount()).sum();
        h.assertTrue(dropped==1,"Only the unsent physical ingredient drops");h.succeed();
    }
    @GameTest(template="room",timeoutTicks=125) public static void chanceByproductsSurplusAndBackpressure(GameTestHelper h){
        var r=rig(h,Blocks.BARREL);var l=h.getLevel();var out=r.machine.east();l.setBlockAndUpdate(out,Blocks.BARREL.defaultBlockState());r.bench.machine.output=new ExternalStorage.Face(out,Direction.WEST);
        var p=leaf(s(Items.COBBLESTONE),s(Items.GRAVEL),s(Items.FLINT));Atlases.edit(p,t->t.putBoolean("OptionalByproducts",true));r.bench.patterns.set(0,p);
        r.lib().file(new ItemStack(Items.COBBLESTONE,2));for(int i=1;i<5;i++)r.shelf.unmount(i);
        var voidBook=s(Archivist.OBLIVION.get());voidBook.set(Archivist.FILTER.get(),key(Items.GRAVEL));r.shelf.mount(1,voidBook);r.bench.enqueue(key(Items.GRAVEL));
        h.runAtTickTime(31,()->{
            var bin=(BarrelBlockEntity)l.getBlockEntity(r.machine);h.assertTrue(bin.removeItem(0,1).is(Items.COBBLESTONE),"Physical input reached external buffer");
            var output=(BarrelBlockEntity)l.getBlockEntity(out);output.setItem(0,new ItemStack(Items.GRAVEL,3));
        });
        h.runAtTickTime(60,()->{
            h.assertTrue(r.bench.machine.phase()==3 && r.count(Items.GRAVEL)==0,"Full library and Oblivion cannot discard a pending result");
            var tag=r.bench.saveWithFullMetadata(l.registryAccess());r.bench.loadWithComponents(tag,l.registryAccess());r.shelf.mount(2,s(Scriptorium.VOLUME.get()));
        });
        h.succeedWhen(()->h.assertTrue(r.count(Items.GRAVEL)==3 && !r.bench.machine.active() && r.count(Items.FLINT)==0,"Held surplus survives reload; absent chance byproduct does not block completion"));
    }
    @GameTest(template="room",timeoutTicks=140) public static void fullOutputReleasesWorkerAndResumes(GameTestHelper h){
        var r=rig(h,Blocks.BARREL);var c=combiner(h,r);var l=h.getLevel();
        var output=r.machine.east();l.setBlockAndUpdate(output,Blocks.BARREL.defaultBlockState());r.bench.machine.output=new ExternalStorage.Face(output,Direction.UP);
        var p=leaf(s(Items.COBBLESTONE),s(Items.GRAVEL),ItemStack.EMPTY);r.bench.patterns.set(0,p);
        c.patterns.set(0,BinderyGameTests.pattern(h,List.of(s(Items.OAK_LOG)),1,1));
        r.lib().file(new ItemStack(Items.COBBLESTONE,2));r.lib().file(new ItemStack(Items.OAK_LOG,2));r.lib().file(s(Items.OAK_PLANKS));
        for(int i=3;i<5;i++)r.shelf.unmount(i);
        r.bench.enqueue(key(Items.GRAVEL));
        h.runAtTickTime(30,()->{
            var bin=(BarrelBlockEntity)l.getBlockEntity(r.machine);bin.removeItem(0,1);
            ((BarrelBlockEntity)l.getBlockEntity(output)).setItem(0,s(Items.GRAVEL));
        });
        h.runAtTickTime(50,()->{h.assertTrue(r.bench.machine.phase()==3,"Output held and physically secure");c.enqueue(key(Items.OAK_PLANKS));});
        h.runAtTickTime(85,()->{
            h.assertTrue(r.count(Items.OAK_PLANKS)==5&&r.bench.machine.phase()==3,"Other assigned station works while the blocked return is safe");
            r.shelf.mount(3,s(Scriptorium.VOLUME.get()));
        });
        h.succeedWhen(()->h.assertTrue(r.count(Items.GRAVEL)==1&&r.count(Items.OAK_PLANKS)==5&&!r.bench.machine.active(),"One Keeper resumes filing when space returns"));
    }
    @GameTest(template="room") public static void dedicatedInputAndAvailableCatalogue(GameTestHelper h){
        var r=rig(h,Blocks.BARREL);var l=h.getLevel();var pos=r.bench.getBlockPos();var leaf=leaf(s(Items.COBBLESTONE),s(Items.GRAVEL),ItemStack.EMPTY);
        var barrel=(BarrelBlockEntity)l.getBlockEntity(r.machine);barrel.setItem(0,s(Items.COBBLESTONE));
        h.assertTrue(!r.bench.machine.ready(r.lib(),leaf),"A machine with an existing load is left alone");barrel.setItem(0,ItemStack.EMPTY);
        var other=pos.east();l.setBlockAndUpdate(other,Bindery.PROCESSOR.get().defaultBlockState());var offline=(BinderyEntity)l.getBlockEntity(other);
        r.keeper.assign(l,offline,r.player);offline.patterns.set(0,leaf.copy());r.bench.patterns.set(0,leaf);
        h.assertTrue(new LibraryCrafting(offline.index()).enqueue(key(Items.GRAVEL)) && r.bench.queued()==1 && offline.queued()==0,"Order at offline station selects the available twin");
        r.lib().file(s(Items.COBBLESTONE));h.assertTrue(r.bench.machine.start(r.lib(),leaf,0),"Start job on free machine");
        var ap=r.machine.south();l.setBlockAndUpdate(ap,Archivist.APPENDIX.get().defaultBlockState().setValue(AppendixLectern.TARGET,Direction.NORTH));
        barrel.setItem(0,s(Items.GOLD_INGOT));
        try(var otherNetwork=new LibraryIndex(l,ap)){otherNetwork.refresh();h.assertTrue(otherNetwork.count(key(Items.GOLD_INGOT))==0 && otherNetwork.withdraw(key(Items.GOLD_INGOT),1).isEmpty(),"Separate Appendix cannot extract from a reserved machine");}
        h.succeed();
    }
    @GameTestGenerator public static Collection<TestFunction> optionalMachines(){
        var tests=new ArrayList<TestFunction>();
        if(ModList.get().isLoaded("create"))tests.add(new TestFunction("defaultBatch","scriptorium:create_millstone","scriptorium:room",600,0,true,h->actualMachine(h,true)));
        if(ModList.get().isLoaded("mekanism"))tests.add(new TestFunction("defaultBatch","scriptorium:mekanism_crusher","scriptorium:room",600,0,true,h->actualMachine(h,false)));
        return tests;
    }
    static void actualMachine(GameTestHelper h,boolean create){
        var id=create?"create:millstone":"mekanism:crusher";var l=h.getLevel();
        var r=rig(h,BuiltInRegistries.BLOCK.get(ResourceLocation.parse(id)));
        if(create){
            var motor=BuiltInRegistries.BLOCK.get(ResourceLocation.parse("create:creative_motor"));
            l.setBlockAndUpdate(r.machine.below(),motor.defaultBlockState().setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING,Direction.UP));
        }else IndustriousMekTest.power(l,r.machine);
        r.bench.patterns.set(0,leaf(s(Items.COBBLESTONE),s(Items.GRAVEL),ItemStack.EMPTY));
        r.lib().file(s(Items.COBBLESTONE));r.bench.enqueue(key(Items.GRAVEL));
        h.succeedWhen(()->{
            h.assertTrue(r.count(Items.GRAVEL)==1 && r.count(Items.COBBLESTONE)==0 && !r.bench.machine.active(),"Powered "+id+" produces and files its recipe; phase "+r.bench.machine.phase());
            com.mojang.logging.LogUtils.getLogger().info("Verified live Scriptorium processing recipe on {}",id);
        });
    }
}
