package dev.scriptorium;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.*;
import static dev.scriptorium.IndustriousGameTests.*;

@GameTestHolder("scriptorium") @PrefixGameTestTemplate(false)
public final class LibrarianGameTests {
    @GameTest(template="room") public static void commissionBindsARealLibrarian(GameTestHelper h){
        var l=h.getLevel();var desk=h.absolutePos(new BlockPos(2,2,2));var pad=desk.south(3);l.setBlockAndUpdate(desk,Scriptorium.LECTERN.get().defaultBlockState());
        l.setBlockAndUpdate(pad,Blocks.STONE.defaultBlockState());
        for(int x=-1;x<=1;x++)for(int y=1;y<=4;y++)for(int z=-1;z<=1;z++)l.removeBlock(pad.offset(x,y,z),false);
        var owner=h.makeMockPlayer(GameType.SURVIVAL);owner.setPos(desk.getCenter());var writ=new ItemStack(LibrarianChapter.COMMISSION.get());owner.setItemInHand(InteractionHand.MAIN_HAND,writ);
        var item=(LibrarianChapter.Commission)writ.getItem();
        h.assertTrue(item.onItemUseFirst(writ,hit(owner,desk,Direction.UP)).consumesAction(),"Sign commission at desk");
        l.setBlockAndUpdate(pad.above(2),Blocks.STONE.defaultBlockState());
        h.assertTrue(item.onItemUseFirst(writ,hit(owner,pad,Direction.UP))==InteractionResult.FAIL&&writ.getCount()==1,"Obstructed placement preserves commission");
        l.removeBlock(pad.above(2),false);h.assertTrue(item.onItemUseFirst(writ,hit(owner,pad,Direction.UP)).consumesAction(),"Deploy on clear ground");
        var mob=l.getEntitiesOfClass(GrandLibrarian.class,new net.minecraft.world.phys.AABB(pad).inflate(4)).getFirst();
        h.assertTrue(writ.isEmpty()&&owner.getUUID().equals(mob.custodian)&&mob.home.pos().equals(desk)&&mob.library()!=null,"Bound to placing player and physical library");
        var uuid=mob.getUUID();mob.supervise=true;mob.desired=19;mob.title=s(Items.IRON_INGOT);
        owner.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(FamiliarRecovery.WAND.get()));owner.interactOn(mob,InteractionHand.MAIN_HAND);
        var bound=owner.getInventory().getItem(1);h.assertTrue(mob.isRemoved()&&bound.is(LibrarianChapter.BOUND.get()),"Wand recovers the commissioned Librarian");
        owner.getInventory().selected=1;
        h.runAfterDelay(2,()->{
            h.assertTrue(bound.getItem().useOn(hit(owner,pad,Direction.UP)).consumesAction(),"Original Librarian redeploys");
            var same=(GrandLibrarian)l.getEntity(uuid);h.assertTrue(same!=null&&same.custodian.equals(owner.getUUID())&&same.home.pos().equals(desk)&&same.supervise&&same.desired==19&&same.title.is(Items.IRON_INGOT),"Original owner, supervision, register and home retained");
            h.succeed();
        });
    }
    @GameTest(template="room") public static void reserveAndPresentWithoutWithdrawing(GameTestHelper h){
        var l=h.getLevel();var desk=h.absolutePos(ORIGIN);l.setBlockAndUpdate(desk,Scriptorium.LECTERN.get().defaultBlockState());
        var shelf=ConnectedGameTests.shelf(l,desk.east());
        var owner=h.makeMockPlayer(GameType.SURVIVAL);var other=h.makeMockPlayer(GameType.SURVIVAL);
        other.setUUID(UUID.randomUUID());
        var mob=h.spawn(LibrarianChapter.LIBRARIAN.get(),1,3,3);mob.setNoAi(true);mob.bind(owner,desk);owner.setPos(mob.position().add(.2,0,1.7));other.setPos(owner.position());
        var lib=mob.library();mob.title=new ItemStack(Items.GOLD_INGOT);mob.desired=12;
        h.assertTrue(mob.assignVolume(lib)&&!mob.assignVolume(lib),"Reserve exactly one blank bay for requested title");
        h.assertTrue(StorageVolume.inscription(shelf.book(0)).count()==0&&lib.file(new ItemStack(Items.GOLD_INGOT,5))==5,"Reservation creates no gold");
        var available=new ItemStack(Scriptorium.VOLUME.get());h.assertTrue(mob.mountBlank(lib,available)&&available.isEmpty(),"Mount consumes the real book");
        var snapshots=java.util.stream.IntStream.range(0,6).mapToObj(i->shelf.book(i).copy()).toList();
        h.assertTrue(!mob.present(lib,other)&&mob.present(lib,owner)&&!mob.showing().isEmpty(),"Librarian shows a book to its owner only");
        for(int i=0;i<6;i++)h.assertTrue(ItemStack.matches(shelf.book(i),snapshots.get(i)),"Presentation leaves every shelf book intact");
        var m=new LibrarianMenu(3,owner.getInventory(),mob);h.assertTrue(m.stock()==5&&m.desired()==12&&m.stillValid(owner)&&!m.stillValid(other),"Live report and private actions");
        h.assertTrue(m.clickMenuButton(owner,5)&&mob.desired==24&&!m.clickMenuButton(other,5),"Stock goal respects ownership");
        var copy=LibrarianChapter.LIBRARIAN.get().create(l);copy.load(mob.saveWithoutId(new net.minecraft.nbt.CompoundTag()));
        h.assertTrue(copy.home.equals(mob.home)&&copy.custodian.equals(owner.getUUID())&&copy.desired==24&&copy.title.is(Items.GOLD_INGOT),"Owner, home and goal survive save");
        h.succeed();
    }
    @GameTest(template="room",timeoutTicks=160) public static void dispatchAndKeepStockWithoutDuplicateOrders(GameTestHelper h){
        var r=rig(h,Blocks.BARREL);var l=h.getLevel();var station=r.bench().getBlockPos();var desk=station.north();l.setBlockAndUpdate(desk,Scriptorium.LECTERN.get().defaultBlockState());
        var ordinary=station.east();l.setBlockAndUpdate(ordinary,Bindery.COMBINER.get().defaultBlockState());var combiner=(BinderyEntity)l.getBlockEntity(ordinary);
        var mob=h.spawn(LibrarianChapter.LIBRARIAN.get(),1,3,4);mob.setNoAi(true);mob.bind(r.player(),desk);
        var worker=h.spawn(Bindery.KEEPER.get(),3,3,2);worker.setNoAi(true);worker.setNoGravity(true);worker.setPos(ordinary.getX()+.5,ordinary.getY()+1,ordinary.getZ()+.5);worker.joinLibrary(r.player());
        var lib=mob.library();h.assertTrue(mob.dispatch(lib,r.player())&&combiner.keeper.equals(worker.getUUID()),"Idle worker receives separate catalogue");
        combiner.patterns.set(0,BinderyGameTests.pattern(h,List.of(s(Items.OAK_LOG)),1,1));combiner.setChanged();mob.title=s(Items.OAK_PLANKS);mob.desired=4;
        h.assertTrue(r.keeper().assign(l,combiner,r.player())&&!worker.assigned(l,ordinary),"A shared Keeper can cover both catalogues while the other waits");
        lib.file(s(Items.OAK_LOG));h.assertTrue(mob.replenish(lib,true)&&!mob.replenish(lib,false)&&combiner.queued()==1,"Repeated supervision creates exactly one outstanding request");
        h.assertTrue(mob.dispatch(lib,r.player())&&combiner.keeper.equals(worker.getUUID())&&!r.keeper().assigned(l,ordinary),"Queued desk leaves the shared Keeper and gains a dedicated idle Keeper");
        h.succeedWhen(()->{lib.refresh();h.assertTrue(lib.count(key(Items.OAK_PLANKS))==4&&!mob.replenish(lib,false)&&combiner.queued()==0,"Fulfilled stock target stops new orders");
            h.assertTrue(OrderNotices.get(l).ready(r.player().getUUID()).stream().anyMatch(c->c.icon().is(Items.OAK_PLANKS)&&c.units()==4),"Owner receives a successful stock-order receipt");});
    }
    @GameTest(template="room") public static void recoveryWandRestoresArcaneScribeAndAssignments(GameTestHelper h){
        var l=h.getLevel();var pad=h.absolutePos(new BlockPos(4,2,3));var pos=h.absolutePos(ORIGIN);
        l.setBlockAndUpdate(pos,NewContent.PRESS.get().defaultBlockState());
        l.setBlockAndUpdate(pad,Blocks.STONE.defaultBlockState());l.removeBlock(pad.above(),false);
        var station=(ArcaneStation)l.getBlockEntity(pos);
        var owner=h.makeMockPlayer(GameType.SURVIVAL);owner.setPos(pos.getCenter());
        var scribe=h.spawn(Arcana.SCRIBE.get(),1,3,1);scribe.owner=owner.getUUID();scribe.setNoAi(true);
        scribe.care.fed(l,false);long happyUntil=scribe.care.happyUntil;
        h.assertTrue(scribe.assign(station,owner),"Scribe accepts the Gnosis Press");var uuid=scribe.getUUID();
        owner.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(FamiliarRecovery.WAND.get()));owner.interactOn(scribe,InteractionHand.MAIN_HAND);
        var portable=owner.getInventory().getItem(1);
        h.assertTrue(scribe.isRemoved()&&portable.is(FamiliarRecovery.SCRIBE.get()),"Wand recovers the Scribe");
        var copy=portable.copy();owner.getInventory().selected=1;
        h.runAfterDelay(2,()->{
            var hit=hit(owner,pad,Direction.UP);
            h.assertTrue(portable.getItem().useOn(hit).consumesAction()&&portable.isEmpty(),"Redeploy Scribe");
            var same=(ArcaneScribe)l.getEntity(uuid);
            h.assertTrue(same!=null&&same.owner.equals(owner.getUUID())&&same.desks.contains(GlobalPos.of(l.dimension(),pos))&&uuid.equals(station.scribe)&&same.care.happyUntil==happyUntil,"Original Scribe, owner, happiness and station retained");
            owner.getInventory().setItem(1,copy);
            h.assertTrue(copy.getItem().useOn(hit)==InteractionResult.FAIL&&copy.getCount()==1&&l.getEntity(uuid)==same,"Spent ticket cannot create another Scribe");h.succeed();
        });
    }
    @GameTest(template="room") public static void restockingFetchesRealBooksAndHonorsArcaneRetry(GameTestHelper h){
        var l=h.getLevel();var desk=h.absolutePos(ORIGIN);var owner=h.makeMockPlayer(GameType.SURVIVAL);
        l.setBlockAndUpdate(desk,Scriptorium.LECTERN.get().defaultBlockState());
        l.setBlockAndUpdate(desk.west(),Scriptorium.SHELF.get().defaultBlockState());
        l.setBlockAndUpdate(desk.south(),Archivist.APPENDIX.get().defaultBlockState().setValue(AppendixLectern.TARGET,Direction.EAST));
        var barrelPos=desk.south().east();l.setBlockAndUpdate(barrelPos,Blocks.BARREL.defaultBlockState());
        var barrel=(net.minecraft.world.level.block.entity.BarrelBlockEntity)l.getBlockEntity(barrelPos);
        barrel.setItem(0,s(Scriptorium.VOLUME.get()));barrel.setItem(1,s(Scriptorium.VOLUME.get()));barrel.setItem(2,s(Items.GOLD_INGOT));
        l.setBlockAndUpdate(desk.east(),NewContent.PRESS.get().defaultBlockState());
        var press=(ArcaneStation)l.getBlockEntity(desk.east());var scribe=h.spawn(Arcana.SCRIBE.get(),3,3,1);scribe.owner=owner.getUUID();scribe.assign(press,owner);
        var mob=h.spawn(LibrarianChapter.LIBRARIAN.get(),1,3,3);mob.setNoAi(true);mob.bind(owner,desk);mob.title=s(NewContent.GNOSIS.get());
        var lib=mob.library();
        h.assertTrue(mob.assignVolume(lib)&&barrel.getItem(0).isEmpty()&&!barrel.getItem(1).isEmpty()&&!mob.assignVolume(lib),"Reserve one real blank from a linked barrel");
        h.assertTrue(mob.supplyBlank(lib,false)&&barrel.getItem(1).isEmpty()&&!mob.supplyBlank(lib,false),"Supply only actual spare volumes");
        press.retryRequired=true;
        h.assertTrue(!mob.replenish(lib,false)&&press.jobs.isEmpty()&&barrel.getItem(2).is(Items.GOLD_INGOT),"Supervision respects a paused Press");
        h.assertTrue(mob.replenish(lib,true)&&!mob.replenish(lib,false)&&press.jobs.size()==1&&barrel.getItem(2).isEmpty(),"Manual retry submits exactly one Gnosis order");h.succeed();
    }
}
