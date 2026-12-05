package dev.scriptorium;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.FurnaceBlockEntity;
import net.neoforged.neoforge.gametest.*;
import static dev.scriptorium.IndustriousGameTests.*;

@GameTestHolder("scriptorium") @PrefixGameTestTemplate(false)
public final class GrandScriptoriumGameTests {
    record Hall(ServerLevel level,BlockPos lectern,BlockPos conduit,GrandRack shelf,GrandRack archive,BinderyEntity a,BinderyEntity b,Player owner){}
    static Hall hall(GameTestHelper h,boolean machines){
        var l=h.getLevel();var p=h.absolutePos(ORIGIN);var wire=p.east();var a=wire.east().above();var b=a.east();
        l.setBlockAndUpdate(p,GrandScriptorium.LECTERN.get().defaultBlockState());l.setBlockAndUpdate(wire,GrandScriptorium.CONDUIT.get().defaultBlockState());
        l.setBlockAndUpdate(p.north(),GrandScriptorium.SHELF.get().defaultBlockState());l.setBlockAndUpdate(wire.north(),GrandScriptorium.ARCHIVE.get().defaultBlockState());
        for(var pos:List.of(a,b)){
            l.setBlockAndUpdate(pos.below(),GrandScriptorium.NEST.get().defaultBlockState());l.setBlockAndUpdate(pos,GrandScriptorium.DESK.get().defaultBlockState().setValue(GrandDeskBlock.PROCESSING,machines));
            if(machines){l.setBlockAndUpdate(pos.south(),Blocks.FURNACE.defaultBlockState());((FurnaceBlockEntity)l.getBlockEntity(pos.south())).setItem(1,s(Items.COAL));}
        }
        ConnectedGameTests.shelf(l,p.west());
        var owner=h.makeMockPlayer(GameType.SURVIVAL);owner.setPos(p.getCenter());
        return new Hall(l,p,wire,(GrandRack)l.getBlockEntity(p.north()),(GrandRack)l.getBlockEntity(wire.north()),(BinderyEntity)l.getBlockEntity(a),(BinderyEntity)l.getBlockEntity(b),owner);
    }
    static BookKeeper assign(GameTestHelper h,Hall hall,BinderyEntity desk){
        var worker=h.spawn(Bindery.KEEPER.get(),2,3,2);worker.setNoAi(true);worker.setNoGravity(true);
        var pos=desk.getBlockPos();worker.setPos(pos.getX()+.5,pos.getY()+1.01,pos.getZ()+.5);
        h.assertTrue(worker.assign(hall.level,desk,hall.owner),"Assign a physical Keeper to the desk");return worker;
    }
    @GameTest(template="room") public static void shelvesAndNestedDesksDefineCapacity(GameTestHelper h){
        var hall=hall(h,false);var l=hall.level;var p=hall.lectern;var layout=GrandLayout.at(l,p);
        h.assertTrue(layout.assembled()&&layout.seats.size()==2&&layout.capacity==27,"Two seated desks and 9+18 physical pattern slots");
        var leaf=BinderyGameTests.pattern(h,List.of(s(Items.OAK_LOG)),1,1);
        h.assertTrue(hall.shelf.insert(leaf)&&leaf.isEmpty()&&hall.a.recipes().size()==1&&hall.b.recipes().size()==1,"Single physical leaf is visible at both desks");
        var tag=hall.shelf.saveWithFullMetadata(l.registryAccess());hall.shelf.loadWithComponents(tag,l.registryAccess());
        h.assertTrue(hall.shelf.books.get(0).is(Bindery.LEAF.get())&&!hall.shelf.insert(s(Items.DIAMOND)),"Only written pattern leaves survive and are accepted");
        l.removeBlock(hall.b.getBlockPos().below(),false);h.assertTrue(hall.b.recipes().isEmpty()&&hall.a.recipes().size()==1,"Removing a nest disables just its own desk");
        l.setBlockAndUpdate(p.above(),GrandScriptorium.LECTERN.get().defaultBlockState());
        h.assertTrue(!GrandLayout.at(l,p).assembled()&&hall.a.recipes().isEmpty(),"Two controllers cannot claim the same hall");
        l.removeBlock(p.above(),false);h.assertTrue(GrandLayout.at(l,p).assembled(),"Removing the extra lectern restores the original layout");
        l.setBlockAndUpdate(p.north(2),GrandScriptorium.SHELF.get().defaultBlockState());
        h.assertTrue(GrandLayout.at(l,p).capacity==36,"A new shelf adds nine physical slots");h.succeed();
    }
    @GameTest(template="room") public static void twoKeepersCraftSimultaneouslyFromOneLeaf(GameTestHelper h){
        var hall=hall(h,false);var w1=assign(h,hall,hall.a);var w2=assign(h,hall,hall.b);
        hall.archive.insert(BinderyGameTests.pattern(h,List.of(s(Items.OAK_LOG)),1,1));
        try(var lib=new LibraryIndex(hall.level,hall.lectern).as(hall.owner)){
            lib.file(new ItemStack(Items.OAK_LOG,2));var target=key(Items.OAK_PLANKS);
            h.assertTrue(new LibraryCrafting(lib).advance(target,hall.a)&&new LibraryCrafting(lib).advance(target,hall.b),"Two independent physical desks write during the same tick");
            lib.refresh();h.assertTrue(w1.lastWorkTime==w2.lastWorkTime&&lib.count(target)==8&&lib.count(key(Items.OAK_LOG))==0,"Exact output and consumption with no shared-worker double service");
        }h.succeed();
    }
    @GameTest(template="room") public static void sharedKeeperCannotDoubleBookInHall(GameTestHelper h){
        var hall=hall(h,false);var keeper=assign(h,hall,hall.a);
        h.assertTrue(keeper.assign(hall.level,hall.b,hall.owner),"One Keeper may be assigned both desks");hall.shelf.insert(BinderyGameTests.pattern(h,List.of(s(Items.OAK_LOG)),1,1));
        try(var lib=new LibraryIndex(hall.level,hall.lectern).as(hall.owner)){
            lib.file(new ItemStack(Items.OAK_LOG,2));var key=key(Items.OAK_PLANKS);
            h.assertTrue(new LibraryCrafting(lib).advance(key,hall.a)&&!new LibraryCrafting(lib).advance(key,hall.b),"Same Keeper cannot craft twice at different desks in one tick");
            lib.refresh();h.assertTrue(lib.count(key)==4&&lib.count(key(Items.OAK_LOG))==1,"Unserved desk leaves ingredients untouched");
        }h.succeed();
    }
    @GameTest(template="room",timeoutTicks=355) public static void twoRealFurnacesShareOneMachinePattern(GameTestHelper h){
        var hall=hall(h,true);assign(h,hall,hall.a);assign(h,hall,hall.b);var l=hall.level;
        hall.archive.insert(leaf(s(Items.RAW_IRON),s(Items.IRON_INGOT),ItemStack.EMPTY));var lib=new LibraryIndex(l,hall.lectern).as(hall.owner);lib.file(new ItemStack(Items.RAW_IRON,2));
        var craft=new LibraryCrafting(lib);var key=key(Items.IRON_INGOT);
        h.assertTrue(craft.enqueue(key,hall.owner.getUUID())&&craft.enqueue(key,hall.owner.getUUID())&&hall.a.queued()==1&&hall.b.queued()==1,"Orders distribute across separately staffed desks");
        h.runAtTickTime(60,()->{
            h.assertTrue(hall.a.machine.phase()==2&&hall.b.machine.phase()==2,"Both real furnaces smelt concurrently under distinct Keepers");
            l.removeBlock(hall.conduit,false);h.assertTrue(!hall.a.formedDesk()&&!hall.b.formedDesk(),"Disassembly pauses desk transfers");
            for(var desk:List.of(hall.a,hall.b)){var tag=desk.saveWithFullMetadata(l.registryAccess());desk.loadWithComponents(tag,l.registryAccess());}
        });
        h.runAtTickTime(108,()->l.setBlockAndUpdate(hall.conduit,GrandScriptorium.CONDUIT.get().defaultBlockState()));
        h.succeedWhen(()->{lib.refresh();h.assertTrue(lib.count(key)==2&&lib.count(key(Items.RAW_IRON))==0&&!hall.a.machine.active()&&!hall.b.machine.active(),"Reformation resumes both saved batches exactly once");lib.close();});
    }
}
