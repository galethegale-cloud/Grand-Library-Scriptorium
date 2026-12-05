package dev.scriptorium;

import static dev.scriptorium.IndustriousGameTests.*;
import static dev.scriptorium.FamiliarRunes.Rune.*;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.item.enchantment.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.*;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder("scriptorium") @PrefixGameTestTemplate(false)
public final class FamiliarGameTests {
    static BinderyEntity standard(GameTestHelper h,Rig r){
        var pos=r.bench().getBlockPos().east();var l=h.getLevel();l.setBlockAndUpdate(pos,Bindery.COMBINER.get().defaultBlockState());
        var d=(BinderyEntity)l.getBlockEntity(pos);r.keeper().setPos(pos.getX()+.5,pos.getY()+1.01,pos.getZ()+.5);
        h.assertTrue(r.keeper().assign(l,d,r.player()),"assigned six-bay Combiner");return d;
    }
    static ItemStack pattern(GameTestHelper h,Item item,int n){return BinderyGameTests.pattern(h,java.util.Collections.nCopies(n,s(item)),1,n);}
    @GameTest(template="room",timeoutTicks=125) public static void privateCommittedOrderReceipts(GameTestHelper h){
        var r=rig(h,Blocks.FURNACE);var d=standard(h,r);var l=h.getLevel();
        var owner=r.player().getUUID();var other=UUID.randomUUID();var key=key(Items.OAK_PLANKS);var notices=OrderNotices.get(l);
        d.patterns.set(0,pattern(h,Items.OAK_LOG,1));d.setChanged();d.enqueue(key,other);d.enqueue(key,owner);d.cancel(key);d.enqueue(key,other);
        h.assertTrue(notices.ready(owner).isEmpty()&&notices.ready(other).isEmpty(),"Queued and cancelled work is silent");
        r.lib().file(s(Items.OAK_LOG));var saved=d.saveWithFullMetadata(l.registryAccess());d.loadWithComponents(saved,l.registryAccess());
        h.runAtTickTime(29,()->{
            h.assertTrue(notices.ready(owner).size()==1&&notices.ready(other).isEmpty()&&d.queued()==1,"Only the player whose items arrived has a receipt");
            var msg=notices.ready(owner).getFirst();h.assertTrue(msg.units()==4&&msg.icon().is(Items.OAK_PLANKS),"Filed units and item icon");
            var copy=OrderNotices.load(notices.save(new CompoundTag(),l.registryAccess()),l.registryAccess());
            copy.reconnect(owner);copy.seen(other,msg.id());h.assertTrue(copy.ready(owner).size()==1,"Offline inbox survives reload and another player cannot acknowledge it");
            notices.seen(owner,msg.id());notices.reconnect(owner);h.assertTrue(notices.ready(owner).isEmpty(),"Acknowledged delivery clears across reconnect");
            r.lib().file(s(Items.OAK_LOG));});
        h.succeedWhen(()->h.assertTrue(r.count(Items.OAK_PLANKS)==8 && notices.ready(other).size()==1 && notices.ready(owner).isEmpty(),"Second player receives their own completion once"));
    }
    @GameTest(template="room",timeoutTicks=150) public static void fulfilmentSealOneToastPerSuccessfulOrder(GameTestHelper h){
        var r=rig(h,Blocks.FURNACE);var d=standard(h,r);d.patterns.set(0,pattern(h,Items.OAK_LOG,1));d.setChanged();
        var notices=OrderNotices.get(h.getLevel());r.lib().file(s(Items.OAK_LOG));ScribeTool.fulfil(r.lib(),r.player(),new ItemStack(Items.OAK_PLANKS,8));
        h.runAtTickTime(32,()->{h.assertTrue(r.count(Items.OAK_PLANKS)==4&&notices.ready(r.player().getUUID()).isEmpty(),"First of two batches is silent");r.lib().file(s(Items.OAK_LOG));});
        h.succeedWhen(()->h.assertTrue(notices.ready(r.player().getUUID()).size()==1&&notices.ready(r.player().getUUID()).getFirst().units()==8,"One grouped receipt for both batches"));
    }
    @GameTest(template="room",timeoutTicks=140) public static void processorOnlyNotifiesWhenFiled(GameTestHelper h){
        var r=rig(h,Blocks.BARREL);var l=h.getLevel();var out=r.machine().east();l.setBlockAndUpdate(out,Blocks.BARREL.defaultBlockState());r.bench().machine.output=new ExternalStorage.Face(out,Direction.WEST);
        r.bench().patterns.set(0,leaf(s(Items.COBBLESTONE),s(Items.GRAVEL),ItemStack.EMPTY));r.bench().setChanged();
        r.lib().file(new ItemStack(Items.COBBLESTONE,2));for(int i=1;i<5;i++)r.shelf().unmount(i);
        r.keeper().runes.set(FORESIGHT,1);var owner=r.player().getUUID();r.bench().enqueue(key(Items.GRAVEL),owner);var notices=OrderNotices.get(l);
        h.runAtTickTime(32,()->{h.assertTrue(r.bench().machine.phase()==2&&r.count(Items.COBBLESTONE)==1,"Machine consumed one reserved input");
            ((BarrelBlockEntity)l.getBlockEntity(r.machine())).removeItem(0,1);((BarrelBlockEntity)l.getBlockEntity(out)).setItem(0,s(Items.GRAVEL));});
        h.runAtTickTime(58,()->{h.assertTrue(notices.ready(owner).isEmpty()&&r.bench().machine.phase()==3,"Collected output with full shelves is silent");
            var nbt=r.bench().saveWithFullMetadata(l.registryAccess());r.bench().loadWithComponents(nbt,l.registryAccess());r.shelf().mount(1,s(Scriptorium.VOLUME.get()));});
        h.succeedWhen(()->h.assertTrue(r.count(Items.GRAVEL)==1&&notices.ready(owner).size()==1&&notices.ready(owner).getFirst().units()==1,"File before notifying"));
    }
    @GameTest(template="room",timeoutTicks=160) public static void keeperReservesRefundsAndSubstitutes(GameTestHelper h){
        var r=rig(h,Blocks.FURNACE);var d=standard(h,r);var l=h.getLevel();var sticks=key(Items.STICK);
        d.patterns.set(0,pattern(h,Items.OAK_PLANKS,2));d.setChanged();r.keeper().runes.set(FORESIGHT,1);
        r.lib().file(s(Items.OAK_PLANKS));d.enqueue(sticks,r.player().getUUID());
        h.runAtTickTime(30,()->{
            h.assertTrue(r.count(Items.OAK_PLANKS)==0&&d.batches(sticks).getFirst().reserve.stock.getOrDefault(key(Items.OAK_PLANKS),0)==1,"Missing second plank reserves the first against other orders");
            var tag=d.saveWithFullMetadata(l.registryAccess());d.loadWithComponents(tag,l.registryAccess());d.cancel(sticks);
            h.assertTrue(r.count(Items.OAK_PLANKS)==1,"Cancelling after reload refunds exactly one plank");
            r.lib().withdraw(key(Items.OAK_PLANKS),1);var named=s(Items.SPRUCE_PLANKS);named.set(DataComponents.CUSTOM_NAME,Component.literal("Keepsake"));r.lib().file(named);
            r.lib().file(new ItemStack(Items.BIRCH_PLANKS,2));d.enqueue(sticks,r.player().getUUID());
        });
        h.runAtTickTime(53,()->{h.assertTrue(r.count(Items.STICK)==0,"Untrained Keeper obeys the sample");r.keeper().runes.set(SUBSTITUTION,1);});
        h.succeedWhen(()->h.assertTrue(r.count(Items.STICK)==4&&r.count(Items.BIRCH_PLANKS)==0&&OrderNotices.get(l).ready(r.player().getUUID()).size()==1,"Valid substitutes produce exactly the inscribed sticks"));
    }
    @GameTest(template="room",timeoutTicks=95) public static void reserveDropsOnceAndUnsafeSubstitutionsStayFiled(GameTestHelper h){
        var r=rig(h,Blocks.FURNACE);var d=standard(h,r);var l=h.getLevel();var pos=d.getBlockPos();
        d.patterns.set(0,pattern(h,Items.OAK_LOG,1));d.patterns.set(1,pattern(h,Items.OAK_PLANKS,2));d.setChanged();r.keeper().runes.set(SUBSTITUTION,1);
        r.lib().file(s(Items.BIRCH_LOG));var named=s(Items.SPRUCE_PLANKS);named.set(DataComponents.CUSTOM_NAME,Component.literal("Keepsake"));r.lib().file(named);
        h.assertTrue(!new LibraryCrafting(r.lib()).produce(key(Items.OAK_PLANKS))&&r.count(Items.BIRCH_LOG)==1,"Different output species disallowed");
        r.keeper().runes.set(FORESIGHT,1);r.lib().file(s(Items.OAK_PLANKS));d.enqueue(key(Items.STICK));
        h.runAtTickTime(32,()->{
            h.assertTrue(r.lib().count(new ItemKey(named))==1&&r.count(Items.STICK)==0,"Named oak substitutes stay in storage");
            l.destroyBlock(pos,false);
            int drops=l.getEntitiesOfClass(ItemEntity.class,new AABB(pos)).stream().filter(e->e.getItem().is(Items.OAK_PLANKS)).mapToInt(e->e.getItem().getCount()).sum();
            h.assertTrue(drops==1,"Destroying the desk releases one physically reserved plank");h.succeed();});
    }
    @GameTest(template="room") public static void scholarshipSixBaysAndExclusiveMultitasking(GameTestHelper h){
        var r=rig(h,Blocks.FURNACE);var d=standard(h,r);var l=h.getLevel();var k=r.keeper();
        var leaf=pattern(h,Items.OAK_LOG,1);d.patterns.set(4,leaf.copy());d.setChanged();
        var state=l.getBlockState(d.getBlockPos());h.assertTrue(state.getValue(ArchiveShelf.OCCUPIED.get(4))&&!state.getValue(ArchiveShelf.OCCUPIED.get(0)),"Visible slot four and empty slot zero");
        d.patterns.set(4,ItemStack.EMPTY);d.setChanged();k.runes.set(SCHOLARSHIP,1);k.runes.remember(r.player(),leaf);
        h.assertTrue(leaf.isEmpty()&&d.recipes().size()==7,"Scholarship consumes one physical leaf and exposes it at an assigned crafting desk");
        r.lib().file(new ItemStack(Items.OAK_LOG,4));k.runes.set(MULTITASKING,2);k.runes.set(DILIGENCE,3);
        for(int i=0;i<3;i++)h.assertTrue(new LibraryCrafting(r.lib()).advance(key(Items.OAK_PLANKS),d),"Additional batch at same desk");
        h.assertTrue(!new LibraryCrafting(r.lib()).advance(key(Items.OAK_PLANKS),d)&&!k.canWrite(l,r.bench().getBlockPos())&&r.count(Items.OAK_PLANKS)==12,"Three batches exclusively at one station");
        int base=0,fast=0;for(int i=0;i<1000;i++){if(FamiliarCare.pulse(i,47,10,0))base++;if(FamiliarCare.pulse(i,47,10,k.care.bonus()))fast++;}
        h.assertTrue(base==100&&fast==145,"Diligence III accelerates pulses by 45 percent");h.succeed();
    }
    @GameTest(template="room") public static void fontFluidGnosisAndMoodClock(GameTestHelper h){
        var r=rig(h,Blocks.FURNACE);var l=h.getLevel();var p=r.bench().getBlockPos().above().east();
        l.setBlockAndUpdate(p,FamiliarChapter.FONT.get().defaultBlockState());var font=(FontEntity)l.getBlockEntity(p);
        var pipe=l.getCapability(Capabilities.FluidHandler.BLOCK,p,Direction.WEST);
        h.assertTrue(pipe.fill(new FluidStack(net.minecraft.world.level.material.Fluids.WATER,500),FluidAction.EXECUTE)==0,"Water is refused");
        h.assertTrue(pipe.fill(new FluidStack(FamiliarChapter.SOURCE.get(),300),FluidAction.EXECUTE)==300,"Tagged liquid XP accepted");
        h.assertTrue(!r.keeper().happy()&&r.keeper().care.bonus()==0&&font.serve(r.keeper(),false),"Neutral worker drinks at the font");
        h.assertTrue(r.keeper().happy()&&r.keeper().care.bonus()==25&&font.tank.getFluidAmount()==200&&!font.serve(r.keeper(),false),"Happy gains speed and declines duplicate servings");
        var tag=new CompoundTag();r.keeper().addAdditionalSaveData(tag);r.keeper().readAdditionalSaveData(tag);r.keeper().care.clock(l);
        h.assertTrue(r.keeper().happy(),"Happiness deadline persists");
        font.tank.drain(200,FluidAction.EXECUTE);font.food.insertItem(0,s(NewContent.GNOSIS.get()),false);
        r.keeper().care.happyUntil=l.getGameTime();r.keeper().care.clock(l);
        h.assertTrue(!r.keeper().happy()&&r.keeper().care.bonus()==0&&font.serve(r.keeper(),true)&&font.food.getStackInSlot(0).isEmpty()&&r.keeper().pose()==FamiliarCare.DRINKING,"Expired mood returns to Neutral. One Gnosis feeds once.");
        h.succeed();
    }
    @GameTest(template="room") public static void fontRespectsNetworkOptInAndPreservesTankOnBreak(GameTestHelper h){
        var r=rig(h,Blocks.FURNACE);var l=h.getLevel();var p=r.bench().getBlockPos().east();
        l.setBlockAndUpdate(p,FamiliarChapter.FONT.get().defaultBlockState());var f=(FontEntity)l.getBlockEntity(p);r.lib().file(new ItemStack(NewContent.GNOSIS.get(),2));
        h.assertTrue(!f.serve(r.keeper(),true)&&r.lib().count(key(NewContent.GNOSIS.get()))==2,"Nearby storage only drawn with permission");
        var menu=new FontMenu(1,r.player().getInventory(),f);h.assertTrue(menu.clickMenuButton(r.player(),0)&&f.serve(r.keeper(),true)&&r.lib().count(key(NewContent.GNOSIS.get()))==1,"Menu opts into connected network supply");
        f.tank.fill(new FluidStack(FamiliarChapter.SOURCE.get(),560),FluidAction.EXECUTE);f.food.insertItem(0,s(NewContent.GNOSIS.get()),false);
        l.destroyBlock(p,true);
        var drops=l.getEntitiesOfClass(ItemEntity.class,new AABB(p).inflate(.5));int fluids=0,food=0;
        for(var e:drops){var stack=e.getItem();if(stack.is(FamiliarChapter.FONT.get().asItem()))fluids+=stack.get(Volumes.FLUID_KEY.get()).copy().getAmount();if(stack.is(NewContent.GNOSIS.get()))food+=stack.getCount();}
        h.assertTrue(fluids==560&&food==1,"Broken font retains liquid on the block item and drops its food once");h.succeed();
    }
    @GameTest(template="room") public static void ownerOnlyGiftsScritchesAndInterruptedIdle(GameTestHelper h){
        var r=rig(h,Blocks.FURNACE);var k=r.keeper();var l=h.getLevel();var owner=r.player();owner.setPos(k.position().add(.6,0,.6));var outsider=h.makeMockPlayer(GameType.SURVIVAL);
        k.care.nextVisit=-1;h.assertTrue(k.care.visit(l,owner)&&k.pose()==FamiliarCare.PRESENTING,"Keeper holds up gift");
        h.assertTrue(!k.care.give(l,outsider)&&k.care.give(l,owner)&&!k.care.give(l,owner)&&!k.care.visit(l,owner),"One gift to owner with cooldown");
        var gifts=l.getEntitiesOfClass(ItemEntity.class,k.getBoundingBox().inflate(3)).stream().filter(e->owner.getUUID().equals(e.getTarget())).toList();
        h.assertTrue(gifts.size()==1&&Arrays.asList(FamiliarCare.GIFTS).contains(gifts.getFirst().getItem().getItem())&&r.lib().count(new ItemKey(gifts.getFirst().getItem()))==0,"Physical generated gift protected for its owner");
        var worm=h.spawn(Bindery.WORM.get(),2,3,2);worm.tame(owner);worm.setPos(k.position());worm.care.nextVisit=-1;
        h.assertTrue(worm.care.visit(l,owner)&&worm.pose()==FamiliarCare.ASKING&&!worm.care.scritch(l,outsider),"Only its owner can accept scritches");
        worm.mobInteract(owner,InteractionHand.MAIN_HAND);h.assertTrue(worm.pose()==FamiliarCare.SCRITCHED&&!worm.isOrderedToSit(),"Empty-hand scritch leaves courier standing");
        worm.care.working(l);h.assertTrue(worm.pose()==FamiliarCare.IDLE,"Delivery interrupts affection immediately");h.succeed();
    }
    @GameTest(template="room") public static void elevenBooksInSurvivalAndAnvilCompatibility(GameTestHelper h){
        var r=rig(h,Blocks.FURNACE);var l=h.getLevel();var worm=h.spawn(Bindery.WORM.get(),1,3,2);worm.tame(r.player());
        var foreign=h.makeMockPlayer(GameType.SURVIVAL);var registry=l.registryAccess();
        for(var rune:FamiliarRunes.Rune.values()){
            var result=l.getRecipeManager().byKey(Scriptorium.id("training_"+rune.name().toLowerCase(Locale.ROOT))).orElseThrow().value().getResultItem(registry).copy();
            var f=rune.worm?(FamiliarWorker)worm:r.keeper();var book=f.runes().holder(rune);
            h.assertTrue(result.is(Items.ENCHANTED_BOOK)&&result.get(DataComponents.STORED_ENCHANTMENTS).getLevel(book)==1,"Survival production "+rune);
            foreign.setItemInHand(InteractionHand.MAIN_HAND,result.copy());f.runes().book(foreign,InteractionHand.MAIN_HAND);
            h.assertTrue(f.runes().rank(rune)==0,"Foreign player cannot teach "+rune);
            r.player().setItemInHand(InteractionHand.MAIN_HAND,result);f.runes().book(r.player(),InteractionHand.MAIN_HAND);
            h.assertTrue(f.runes().rank(rune)==1&&result.isEmpty(),"Book applied "+rune);
            var item=s(rune.worm?FamiliarRecovery.WORM.get():FamiliarRecovery.KEEPER.get());
            h.assertTrue(book.value().isSupportedItem(item),"Vanilla anvil supports correct familiar");
            f.runes().imprint(item);f.runes().set(rune,0);f.runes().restore(item);
            h.assertTrue(f.runes().rank(rune)==1&&item.get(DataComponents.ENCHANTMENTS).getLevel(book)==1,"Recovered rune "+rune);
        }h.succeed();
    }
    @GameTest(template="room") public static void vanillaAnvilTrainsRecoveredWorkerAndPreservesSupplies(GameTestHelper h){
        var r=rig(h,Blocks.FURNACE);var l=h.getLevel();var k=r.keeper();
        k.runes.set(DILIGENCE,1);var portable=s(FamiliarRecovery.KEEPER.get());k.runes.imprint(portable);
        var lower=l.getRecipeManager().byKey(Scriptorium.id("training_diligence")).orElseThrow().value().getResultItem(l.registryAccess()).copy();
        var anvil=new net.minecraft.world.inventory.AnvilMenu(1,r.player().getInventory(),net.minecraft.world.inventory.ContainerLevelAccess.create(l,r.bench().getBlockPos()));
        anvil.getSlot(0).set(portable);anvil.getSlot(1).set(lower);anvil.createResult();var output=anvil.getSlot(2).getItem();
        h.assertTrue(!output.isEmpty()&&output.get(DataComponents.ENCHANTMENTS).getLevel(k.runes.holder(DILIGENCE))==2,"Vanilla anvil merges Diligence I into II on a recovered familiar");
        k.runes.restore(output);h.assertTrue(k.runes.rank(DILIGENCE)==2,"Released worker uses anvil rank");
        k.runes.set(DILIGENCE,3);var high=new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);high.set(k.runes.holder(DILIGENCE),10);
        var capped=s(Items.ENCHANTED_BOOK);capped.set(DataComponents.STORED_ENCHANTMENTS,high.toImmutable());r.player().setItemInHand(InteractionHand.MAIN_HAND,capped);k.runes.book(r.player(),InteractionHand.MAIN_HAND);
        h.assertTrue(capped.getCount()==1&&k.runes.rank(DILIGENCE)==3,"Already mastered books remain on the player");
        var w=h.spawn(Bindery.WORM.get(),2,3,2);w.tame(r.player());w.runes.set(CONSERVATION,1);
        r.player().setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);r.player().setItemInHand(InteractionHand.OFF_HAND,new ItemStack(NewContent.GNOSIS.get(),3));r.player().setShiftKeyDown(true);
        w.mobInteract(r.player(),InteractionHand.MAIN_HAND);var bin=new net.neoforged.neoforge.items.ItemStackHandler(1);bin.setStackInSlot(0,new ItemStack(NewContent.GNOSIS.get(),7));
        h.assertTrue(w.courier.available(bin,bin.getStackInSlot(0))==4,"Offhand samples can reserve Gnosis itself");h.succeed();
    }
    @GameTest(template="room") public static void courierParcelFilterReserveAndRecall(GameTestHelper h){
        var l=h.getLevel();var p=h.makeMockPlayer(GameType.SURVIVAL);var worm=h.spawn(Bindery.WORM.get(),1,3,2);worm.tame(p);var pos=h.absolutePos(ORIGIN);
        var dest=pos.east(10);l.setBlockAndUpdate(pos,Blocks.BARREL.defaultBlockState());l.setBlockAndUpdate(dest,Blocks.BARREL.defaultBlockState());
        for(var side:Direction.Plane.HORIZONTAL)l.setBlockAndUpdate(dest.relative(side).below(),Blocks.STONE.defaultBlockState());
        worm.route(l,p,pos,Direction.UP,1);worm.route(l,p,dest,Direction.UP,2);worm.setPos(pos.getX()+.5,pos.getY()+1.02,pos.getZ()+.5);
        var bin=(BarrelBlockEntity)l.getBlockEntity(pos);bin.setItem(0,new ItemStack(Items.OAK_PLANKS,58));
        for(var r:List.of(BURDEN,HASTE,ACQUISITION))worm.runes.set(r,3);
        worm.runes.set(CONSERVATION,1);worm.runes.set(DISCERNMENT,1);worm.runes.set(RECALL,1);
        worm.courier.reserve(p,new ItemStack(Items.OAK_PLANKS,7));worm.filters.add(key(Items.OAK_PLANKS));worm.courier.rules.put(key(Items.OAK_PLANKS),"minecraft:planks");
        h.assertTrue(worm.allowed(s(Items.BIRCH_PLANKS))&&!worm.allowed(s(Items.STICK))&&worm.courier.radius()==8&&worm.courier.capacity()==64&&worm.care.bonus()==45,"Learned tag, range, capacity and speed");
        worm.step(l);h.assertTrue(worm.cargo.getCount()==51&&bin.getItem(0).getCount()==7,"Physical staged parcel respects minimum");
        h.assertTrue(worm.courier.recall(l,dest)&&dest.distToCenterSqr(worm.position())<9&&!worm.courier.recall(l,pos),"One safe teleport and cooldown");
        worm.step(l);h.assertTrue(worm.cargo.isEmpty()&&((BarrelBlockEntity)l.getBlockEntity(dest)).getItem(0).getCount()==51,"Parcel arrives once");
        var data=new CompoundTag();worm.addAdditionalSaveData(data);worm.readAdditionalSaveData(data);
        h.assertTrue(worm.courier.available(l.getCapability(Capabilities.ItemHandler.BLOCK,pos,Direction.UP),bin.getItem(0))==0&&worm.courier.nextRecall>l.getGameTime(),"Pickup minima and recall deadline persisted");h.succeed();
    }
}