package dev.scriptorium;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.neoforged.neoforge.gametest.*;
@GameTestHolder("scriptorium") @PrefixGameTestTemplate(false)
public final class BinderyGameTests{
    static ItemStack pattern(GameTestHelper h,List<ItemStack> items,int w,int he){
        var in=CraftingInput.of(w,he,items);var r=h.getLevel().getRecipeManager().getRecipeFor(RecipeType.CRAFTING,in,h.getLevel()).orElseThrow();
        var s=new ItemStack(Bindery.LEAF.get());Patterns.write(s,r,in,h.getLevel());return s;}
    @GameTest(template="room")public static void keeperAndRecursiveCrafting(GameTestHelper h){
        var sp=new BlockPos(2,2,2);h.setBlock(sp,Scriptorium.SHELF.get());h.setBlock(sp.east(),Bindery.COMBINER.get());ShelfEntity shelf=h.getBlockEntity(sp);BinderyEntity desk=h.getBlockEntity(sp.east());
        for(int i=0;i<3;i++)shelf.mount(i,new ItemStack(Scriptorium.VOLUME.get()));
        desk.patterns.set(0,pattern(h,List.of(new ItemStack(Items.OAK_LOG)),1,1));desk.patterns.set(1,pattern(h,List.of(new ItemStack(Items.OAK_PLANKS),new ItemStack(Items.OAK_PLANKS)),1,2));
        var stick=new ItemKey(new ItemStack(Items.STICK));try(var lib=new LibraryIndex(h.getLevel(),shelf.getBlockPos())){
            lib.file(new ItemStack(Items.OAK_LOG));h.assertTrue(!new LibraryCrafting(lib).produce(stick),"Unattended shelf cannot autocraft");
            var keeper=h.spawn(Bindery.KEEPER.get(),3,2,3);keeper.assign(h.getLevel(),desk,h.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL));h.assertTrue(new LibraryCrafting(lib).produce(stick),"Keeper crafts nested planks and sticks");
            h.assertTrue(keeper.lastCraftTick==keeper.tickCount,"Committing a recipe starts the Keeper's writing animation");
            lib.refresh();h.assertTrue(lib.count(stick)==4&&lib.count(new ItemKey(new ItemStack(Items.OAK_PLANKS)))==2,"Nested remainder and yield");}
        h.succeed();}
    @GameTest(template="room",timeoutTicks=130)public static void requesterMaintainsStock(GameTestHelper h){
        for(int x=0;x<6;x++)for(int z=0;z<6;z++)h.setBlock(new BlockPos(x,1,z),Blocks.STONE);
        var a=new BlockPos(2,2,2);h.setBlock(a,Scriptorium.SHELF.get());h.setBlock(a.east(),Bindery.COMBINER.get());h.setBlock(a.west(),Bindery.REQUESTER.get());
        ShelfEntity shelf=h.getBlockEntity(a);BinderyEntity desk=h.getBlockEntity(a.east()),request=h.getBlockEntity(a.west());
        shelf.mount(0,new ItemStack(Scriptorium.VOLUME.get()));shelf.mount(1,new ItemStack(Scriptorium.VOLUME.get()));shelf.insert(0,new ItemStack(Items.OAK_LOG,3),3,false);
        desk.patterns.set(0,pattern(h,List.of(new ItemStack(Items.OAK_LOG)),1,1));request.focus=new ItemStack(Items.OAK_PLANKS,5);
        var keeper=h.spawn(Bindery.KEEPER.get(),3,2,3);keeper.assign(h.getLevel(),desk,h.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL));h.runAfterDelay(110,()->{var idx=request.index();
            h.assertTrue(idx.count(new ItemKey(new ItemStack(Items.OAK_PLANKS)))==8&&idx.count(new ItemKey(new ItemStack(Items.OAK_LOG)))==1,"Requester crafts two batches then stops. Stock "+idx.count(new ItemKey(new ItemStack(Items.OAK_PLANKS)))+"; keeper "+keeper.position()+"; reach "+WorkerPath.inReach(keeper,desk.getBlockPos()));h.succeed();});
    }
    @GameTest(template="room")public static void failedCraftKeepsIngredients(GameTestHelper h){
        var s=new BlockPos(2,2,2);h.setBlock(s,Scriptorium.SHELF.get());h.setBlock(s.east(),Bindery.COMBINER.get());ShelfEntity shelf=h.getBlockEntity(s);BinderyEntity desk=h.getBlockEntity(s.east());
        shelf.mount(0,new ItemStack(Scriptorium.VOLUME.get()));shelf.insert(0,new ItemStack(Items.OAK_LOG),1,false);
        desk.patterns.set(0,pattern(h,List.of(new ItemStack(Items.OAK_LOG)),1,1));h.spawn(Bindery.KEEPER.get(),2,2,3).assign(h.getLevel(),desk,h.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL));
        try(var lib=new LibraryIndex(h.getLevel(),shelf.getBlockPos())){h.assertTrue(!new LibraryCrafting(lib).produce(new ItemKey(new ItemStack(Items.OAK_PLANKS))),"No destination for output");
            lib.refresh();h.assertTrue(lib.count(new ItemKey(new ItemStack(Items.OAK_LOG)))==1,"Rollback preserves log");}h.succeed();}
    @GameTest(template="room")public static void wormCourierAndPort(GameTestHelper h){
        var a=new BlockPos(1,2,1);var b=new BlockPos(4,2,1);h.setBlock(a,Blocks.CHEST);h.setBlock(b,Blocks.CHEST);
        ChestBlockEntity source=h.getBlockEntity(a),dest=h.getBlockEntity(b);source.setItem(0,new ItemStack(Items.DIAMOND,5));source.setItem(1,new ItemStack(Items.COBBLESTONE,8));
        var worm=h.spawn(Bindery.WORM.get(),1,2,2);worm.source=h.absolutePos(a);worm.dest=h.absolutePos(b);worm.filters.add(new ItemKey(new ItemStack(Items.COBBLESTONE)));worm.step(h.getLevel());
        h.assertTrue(worm.cargo.is(Items.COBBLESTONE)&&source.getItem(0).getCount()==5,"Whitelist selects cobblestone");
        var at=h.absolutePos(b);worm.setPos(at.getX()+.5,at.getY()+1,at.getZ()+.5);worm.step(h.getLevel());
        h.assertTrue(worm.cargo.isEmpty()&&dest.getItem(0).getCount()==8,"Courier delivered whole parcel");
        var shelfPos=new BlockPos(2,2,3);h.setBlock(shelfPos,Scriptorium.SHELF.get());h.setBlock(shelfPos.east(),Bindery.PORT.get());ShelfEntity shelf=h.getBlockEntity(shelfPos);shelf.mount(0,new ItemStack(Scriptorium.VOLUME.get()));
        var io=h.getLevel().getCapability(net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.BLOCK,h.absolutePos(shelfPos.east()),Direction.UP);
        var input=new ItemStack(Items.IRON_INGOT,11);h.assertTrue(io.insertItem(0,input,true).isEmpty()&&shelf.extract(0,1,true).isEmpty(),"Interface simulation");
        io.insertItem(0,input,false);h.assertTrue(io.extractItem(0,10,false).getCount()==10,"Network port withdrawal");h.succeed();}
}
