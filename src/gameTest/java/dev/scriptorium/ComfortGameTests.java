package dev.scriptorium;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.properties.*;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder("scriptorium")
@PrefixGameTestTemplate(false)
public class ComfortGameTests {
    static final BlockPos ORIGIN=new BlockPos(3,2,3);
    @GameTest(template="hall")
    public static void bulkDepositRespectsSlotsAndTransactionsSurviveReload(GameTestHelper h){
        var l=h.getLevel();var p=h.makeMockPlayer(GameType.SURVIVAL);var pos=h.absolutePos(ORIGIN);
        h.setBlock(ORIGIN,ScholarComfort.REGISTER.get());ConnectedGameTests.shelf(l,pos.east());var desk=(ComfortRegister)l.getBlockEntity(pos);
        p.getInventory().setItem(0,new ItemStack(Items.EMERALD,3));p.getInventory().setItem(9,new ItemStack(Items.EMERALD,8));
        try(var lib=new LibraryIndex(l,pos).as(p)){
            var key=new ItemKey(new ItemStack(Items.EMERALD));h.assertTrue(ScholarComfort.deposit(p,lib,ItemStack.EMPTY,100)==8&&p.getInventory().getItem(0).getCount()==3,"Hotbar starts locked");
            ScholarComfort.toggleLock(p,0);h.assertTrue(ScholarComfort.deposit(p,lib,ItemStack.EMPTY,100)==3,"One unlocked hotbar slot");
            var one=lib.withdraw(key,4,true);h.assertTrue(one.getCount()==4&&desk.recent.size()==1,"Simulation does not add a transaction");
            lib.withdraw(key,4);var s=desk.saveWithoutMetadata(l.registryAccess());desk.loadWithComponents(s,l.registryAccess());
            h.assertTrue(lib.available(key,Connections.VIEW)==7&&desk.recent.size()==2&&desk.recent.getFirst().actor().equals(p.getUUID()),"Ledger preserved the named withdrawal and the deposits");
            desk.reserve(key.sample(),5);lib.production=true;h.assertTrue(lib.withdraw(key,6,true).getCount()==2&&lib.withdraw(key,6).getCount()==2,"Production can take only unreserved surplus");
            h.assertTrue(lib.withdraw(key,1).isEmpty(),"Production respects the floor");lib.production=false;
            h.assertTrue(lib.withdraw(key,1).getCount()==1,"Owner can use conserved stock manually");
        }h.succeed();
    }
    @GameTest(template="hall")
    public static void patternedCraftCannotSpendThroughConservation(GameTestHelper h){
        var l=h.getLevel();var pos=h.absolutePos(ORIGIN);h.setBlock(ORIGIN,ScholarComfort.REGISTER.get());var shelf=ConnectedGameTests.shelf(l,pos.east());
        var desk=(ComfortRegister)l.getBlockEntity(pos);var logs=new ItemStack(Items.OAK_LOG,3);desk.reserve(logs,2);
        try(var lib=new LibraryIndex(l,pos)){
            lib.production=true;lib.refresh();lib.file(logs);var craft=new LibraryCrafting(lib);
            for(int i=0;i<6;i++){var b=shelf.book(i);if(!b.isEmpty())craft.bays.add(new LibraryCrafting.Bay(shelf,i,b,b.copy()));}
            craft.external=new AppendixCrafting(lib);var key=new ItemKey(logs);
            h.assertTrue(craft.take(key)&&!craft.take(key),"Pattern draft protects the last two physical logs");h.assertTrue(lib.count(key)==3,"Planning never removed actual stock");
        }h.succeed();
    }
    @GameTest(template="hall")
    public static void recoveryPreservesComponentsAndFavouritesArePersonal(GameTestHelper h){
        var l=h.getLevel();var p=h.makeMockPlayer(GameType.SURVIVAL);var pos=h.absolutePos(ORIGIN);
        var shelf=ConnectedGameTests.shelf(l,pos);var diary=new ItemStack(ScholarComfort.RECOVERY.get());shelf.mount(4,diary);
        var sword=new ItemStack(Items.IRON_SWORD);sword.setDamageValue(11);sword.set(DataComponents.CUSTOM_NAME,net.minecraft.network.chat.Component.literal("Indexer's Edge"));
        try(var lib=new LibraryIndex(l,pos)){lib.refresh();h.assertTrue(ScholarComfort.storeRecovery(lib,sword)==1,"Physical Recovery Volume holds stranded input");
          var recovered=shelf.book(4);h.assertTrue(ItemStack.isSameItemSameComponents(recovered.get(DataComponents.CONTAINER).getStackInSlot(0),sword),"Name and durability retained");
          p.setItemInHand(InteractionHand.MAIN_HAND,recovered.copy());p.getMainHandItem().use(l,p,InteractionHand.MAIN_HAND);
          h.assertTrue(p.getInventory().contains(s->ItemStack.isSameItemSameComponents(s,sword)),"Recovered the exact item in hand");
          ComfortTool.pin(p,sword);h.assertTrue(ComfortTool.favourites(p).contains(new ItemKey(sword))&&ComfortTool.favourites(h.makeMockPlayer(GameType.SURVIVAL)).isEmpty(),"Pins preserve identity and belong to one player");
        }h.succeed();
    }
    @GameTest(template="hall")
    public static void transcriptionCopiesSettingsWithoutMovingStockOrTools(GameTestHelper h){
        var l=h.getLevel();var p=h.makeMockPlayer(GameType.SURVIVAL);var a=h.absolutePos(ORIGIN);var b=a.east();
        l.setBlockAndUpdate(a,Bindery.REQUESTER.get().defaultBlockState());l.setBlockAndUpdate(b,Bindery.REQUESTER.get().defaultBlockState());
        var src=(BinderyEntity)l.getBlockEntity(a);var dst=(BinderyEntity)l.getBlockEntity(b);src.target(3,new ItemStack(Items.EMERALD),17);
        var seal=new ItemStack(ScholarComfort.TRANSCRIPTION.get());
        try(var lib=new LibraryIndex(l,a).as(p)){ComfortTool.transcribe(p,seal,l,a,lib);ComfortTool.transcribe(p,seal,l,b,lib);}
        h.assertTrue(dst.amounts[3]==17&&dst.targets.get(3).is(Items.EMERALD)&&dst.queued()==0,"Target count copied without any work or inventory");
        h.succeed();
    }
    @GameTest(template="hall")
    public static void architectsBillCountsDoubleSlabsOncePerMaterial(GameTestHelper h){
        var l=h.getLevel();var p=h.makeMockPlayer(GameType.SURVIVAL);var pos=h.absolutePos(ORIGIN);var index=new ItemStack(ScholarComfort.ARCHITECT.get());
        l.setBlockAndUpdate(pos,Blocks.BRICK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE,SlabType.DOUBLE));l.setBlockAndUpdate(pos.east(),Blocks.BRICKS.defaultBlockState());
        ComfortTool.survey(p,index,l,pos);ComfortTool.survey(p,index,l,pos.east());var bill=Atlases.tag(index).getCompound("Bill");
        h.assertTrue(bill.getInt("minecraft:brick_slab")==2&&bill.getInt("minecraft:bricks")==1,"Material bill measures parts instead of occupied cells");h.succeed();
    }
    @GameTest(template="hall")
    public static void publishedApiRetainsInputsAndSupportsSimulation(GameTestHelper h){
        var l=h.getLevel();var pos=h.absolutePos(ORIGIN);ConnectedGameTests.shelf(l,pos);var item=new ItemStack(Items.PAPER,13);
        h.assertTrue(ScriptoriumAccess.deposit(l,pos,null,item,true)==13&&ScriptoriumAccess.list(l,pos,null,"paper").isEmpty(),"Simulation is read-only");
        h.assertTrue(ScriptoriumAccess.deposit(l,pos,null,item,false)==13&&item.getCount()==13,"API never takes ownership of caller stack");
        h.assertTrue(ScriptoriumAccess.withdraw(l,pos,null,item,4,false).getCount()==4&&ScriptoriumAccess.list(l,pos,null,"paper").getFirst().amount()==9,"Exact extraction and snapshot");
        h.assertTrue(ScriptoriumAccess.list(l,pos.east(16000),null,"").isEmpty()&&!l.hasChunkAt(pos.east(16000)),"API does not load distant chunks");h.succeed();
    }

    @GameTest(template="hall")
    public static void courierFilesOnlyFreshPickupWithinRange(GameTestHelper h){
        var level=h.getLevel();
        var desk=h.absolutePos(ORIGIN);
        h.setBlock(ORIGIN,ScholarComfort.DEPOSIT.get());
        ConnectedGameTests.shelf(level,desk.east());
        var player=WanderingGameTests.localPlayer(h,"ParcelScholar");
        player.setPos(desk.getCenter());
        var satchel=new ItemStack(ScholarComfort.SATCHEL.get());
        Wireless.pair(satchel,level,desk);
        player.getInventory().setItem(0,satchel);
        player.getInventory().setItem(9,new ItemStack(Items.APPLE,13));
        var pickup=new net.minecraft.world.entity.item.ItemEntity(level,desk.getX(),desk.getY(),desk.getZ(),new ItemStack(Items.APPLE,1));
        try(var library=new LibraryIndex(level,desk).as(player)){
            var event=new net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent.Post(player,pickup,new ItemStack(Items.APPLE,4));
            ScholarComfort.pickup(event);
            var key=new ItemKey(new ItemStack(Items.APPLE));
            h.assertTrue(library.available(key,Connections.VIEW)==3&&player.getInventory().getItem(9).getCount()==10,"Satchel files the acquired quantity only");
            player.setPos(desk.east(33).getCenter());
            ScholarComfort.pickup(event);
            h.assertTrue(library.available(key,Connections.VIEW)==3&&player.getInventory().getItem(9).getCount()==10,"Unloaded or out-of-range binding cannot transfer items");
        }
        h.succeed();
    }
    @GameTest(template="hall")
    public static void brokenMachineRecoversStrandedInputToAdjacentVolume(GameTestHelper h){
        var level=h.getLevel();var pos=h.absolutePos(ORIGIN);
        level.setBlockAndUpdate(pos,Bindery.PROCESSOR.get().defaultBlockState());
        var desk=(BinderyEntity)level.getBlockEntity(pos);
        var shelf=ConnectedGameTests.shelf(level,pos.east());
        shelf.mount(4,new ItemStack(ScholarComfort.RECOVERY.get()));
        var stranded=new ItemStack(Items.IRON_PICKAXE);
        stranded.setDamageValue(17);
        level.removeBlock(pos,false);
        ScholarComfort.salvage(desk,stranded.copy());
        var saved=shelf.book(4).get(DataComponents.CONTAINER);
        h.assertTrue(saved!=null&&ItemStack.isSameItemSameComponents(saved.getStackInSlot(0),stranded),"Adjacent Recovery Volume accepts the stranded exact item after a station disappears");
        h.succeed();
    }
}
