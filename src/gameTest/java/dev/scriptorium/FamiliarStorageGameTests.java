package dev.scriptorium;

import static dev.scriptorium.IndustriousGameTests.*;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.*;
import net.neoforged.neoforge.fluids.*;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.*;
import net.neoforged.neoforge.items.ItemStackHandler;

@GameTestHolder("scriptorium") @PrefixGameTestTemplate(false)
@EventBusSubscriber(modid="scriptorium")
public final class FamiliarStorageGameTests {
    // Test-only capability models a machine whose real insert changes after simulation.
    static final Map<GlobalPos,ChangingOutput> handlers=new HashMap<>();
    static final class ChangingOutput extends ItemStackHandler{
        boolean accepting;
        ChangingOutput(){super(1);}
        public ItemStack insertItem(int i,ItemStack stack,boolean sim){
            return accepting||sim?super.insertItem(i,stack,sim):stack;
        }
    }
    @SubscribeEvent public static void inventory(RegisterCapabilitiesEvent e){
        e.registerBlock(Capabilities.ItemHandler.BLOCK,(l,p,state,be,side)->handlers.get(GlobalPos.of(l.dimension(),p)),Blocks.BARRIER);
    }
    @GameTest(template="room",timeoutTicks=125) public static void lateAppendixRefusalKeepsItemsAndPostponesToast(GameTestHelper h){
        var r=rig(h,Blocks.FURNACE);var l=h.getLevel();var d=FamiliarGameTests.standard(h,r);var p=r.shelf().getBlockPos().north();
        var face=p.north();var where=GlobalPos.of(l.dimension(),face);
        var output=new ChangingOutput();handlers.put(where,output);
        l.setBlockAndUpdate(face,Blocks.BARRIER.defaultBlockState());
        l.setBlockAndUpdate(p,Archivist.APPENDIX.get().defaultBlockState().setValue(AppendixLectern.TARGET,Direction.NORTH));
        r.lib().file(new ItemStack(Items.OAK_LOG,2));for(int i=1;i<5;i++)r.shelf().unmount(i);
        d.patterns.set(0,FamiliarGameTests.pattern(h,Items.OAK_LOG,1));d.setChanged();var owner=r.player().getUUID();d.enqueue(key(Items.OAK_PLANKS),owner);
        h.runAtTickTime(35,()->{
            h.assertTrue(d.filing.active()&&r.count(Items.OAK_LOG)==1&&output.getStackInSlot(0).isEmpty()&&OrderNotices.get(l).ready(owner).isEmpty(),"External refused at commit: one craft held, no false success");
            var snapshot=d.saveWithFullMetadata(l.registryAccess());d.loadWithComponents(snapshot,l.registryAccess());
            output.accepting=true;
        });
        h.succeedWhen(()->{h.assertTrue(!d.filing.active()&&r.count(Items.OAK_LOG)==1&&output.getStackInSlot(0).getCount()==4&&OrderNotices.get(l).ready(owner).size()==1,"Unblocked external received result once after reload");handlers.remove(where);});
    }
    @GameTest(template="room",timeoutTicks=135) public static void oldAnonymousQueueAndAutomaticRequesterStaySilent(GameTestHelper h){
        var r=rig(h,Blocks.FURNACE);var l=h.getLevel();var d=FamiliarGameTests.standard(h,r);var k=key(Items.OAK_PLANKS);
        d.patterns.set(0,FamiliarGameTests.pattern(h,Items.OAK_LOG,1));d.setChanged();d.enqueue(k);d.enqueue(k);
        var old=d.saveWithFullMetadata(l.registryAccess());var record=old.getList("Orders",10).getCompound(0);record.remove("Requests");record.putLongArray("RequestTimes",new long[]{17,29});
        d.loadWithComponents(old,l.registryAccess());h.assertTrue(d.queued()==2&&d.oldest(k)==17&&d.batches(k).stream().allMatch(b->b.listeners.isEmpty()),"Migrated 1.9 timestamps without fabricating player owners");
        var p=d.getBlockPos().east();l.setBlockAndUpdate(p,Bindery.REQUESTER.get().defaultBlockState());((BinderyEntity)l.getBlockEntity(p)).target(0,s(Items.OAK_PLANKS),12);
        r.lib().file(new ItemStack(Items.OAK_LOG,3));
        h.succeedWhen(()->h.assertTrue(d.queued()==0&&r.count(Items.OAK_PLANKS)==12&&OrderNotices.get(l).ready(r.player().getUUID()).isEmpty(),"Two migrated crafts and one automatic craft file silently"));
    }
    @GameTest(template="room") public static void liquidExperienceBucketAndVolumeRoundTrip(GameTestHelper h){
        var r=rig(h,Blocks.FURNACE);var l=h.getLevel();var p=r.bench().getBlockPos().east();
        l.setBlockAndUpdate(p,FamiliarChapter.FONT.get().defaultBlockState());var font=(FontEntity)l.getBlockEntity(p);
        var book=(ResourceVolume)Volumes.at("experience",0);var stack=s(book);book.set(stack,67);
        h.assertTrue(font.pour(book,stack)==67&&book.amount(stack)==0&&font.tank.getFluidAmount()==1340&&l.getBlockState(p).getValue(FamiliarFont.FULLNESS)==2,"A point yields 20 mB with visible basin fullness");
        var filled=FluidUtil.tryFillContainer(s(Items.BUCKET),font.tank,1000,r.player(),true);
        h.assertTrue(filled.isSuccess()&&filled.getResult().is(FamiliarChapter.BUCKET.get())&&font.tank.getFluidAmount()==340,"Empty bucket takes exactly 1000 mB");
        var emptied=FluidUtil.tryEmptyContainer(filled.getResult(),font.tank,1000,r.player(),true);
        h.assertTrue(emptied.isSuccess()&&emptied.getResult().is(Items.BUCKET)&&font.tank.getFluidAmount()==1340,"Native XP bucket returns exactly 1000 mB");
        font.tank.drain(4000,FluidAction.EXECUTE);book.set(stack,7);r.shelf().mount(5,stack);font.useLibrary=true;
        h.assertTrue(font.serve(r.keeper(),false)&&book.amount(r.shelf().book(5))==2,"Linked XP volume debited exactly five points");h.succeed();
    }
    @GameTest(template="room") public static void acquisitionLeavesProtectedGiftsAlone(GameTestHelper h){
        var r=rig(h,Blocks.BARREL);var l=h.getLevel();var worm=h.spawn(Bindery.WORM.get(),1,3,2);var pos=r.machine();
        worm.tame(r.player());worm.dest=pos;worm.setPos(pos.getX()+.5,pos.getY()+1.01,pos.getZ()+.5);worm.setNoAi(true);
        var drop=new net.minecraft.world.entity.item.ItemEntity(l,worm.getX()+5,worm.getY(),worm.getZ(),s(Items.PAPER));drop.setNoPickUpDelay();l.addFreshEntity(drop);
        worm.step(l);h.assertTrue(worm.cargo.isEmpty(),"Loose paper five blocks away is beyond an untrained courier");
        worm.runes.set(FamiliarRunes.Rune.ACQUISITION,3);drop.setTarget(r.player().getUUID());worm.step(l);
        h.assertTrue(worm.cargo.isEmpty(),"Acquisition respects player-reserved gift drops");drop.setTarget(null);worm.step(l);
        h.assertTrue(worm.cargo.is(Items.PAPER)&&!drop.isAlive(),"Acquisition collects the same unreserved item in its expanded radius");h.succeed();
    }
}