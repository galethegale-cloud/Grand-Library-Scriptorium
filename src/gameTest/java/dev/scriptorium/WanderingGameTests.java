package dev.scriptorium;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.*;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.item.context.UseOnContext;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder("scriptorium") @PrefixGameTestTemplate(false)
public final class WanderingGameTests {
    static net.minecraft.server.level.ServerPlayer localPlayer(GameTestHelper h,String name){
        var level=h.getLevel();var profile=new com.mojang.authlib.GameProfile(UUID.randomUUID(),name);
        var player=new net.minecraft.server.level.ServerPlayer(level.getServer(),level,profile,net.minecraft.server.level.ClientInformation.createDefault());
        // Retain vanilla menu and teleport handling; this dedicated-server fixture has no network peer.
        var connection=new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND);
        new io.netty.channel.embedded.EmbeddedChannel(connection);
        player.connection=new net.minecraft.server.network.ServerGamePacketListenerImpl(level.getServer(),connection,player,
                net.minecraft.server.network.CommonListenerCookie.createInitial(profile,false)){
            @Override public void send(net.minecraft.network.protocol.Packet<?> packet){}
            @Override public void send(net.minecraft.network.protocol.Packet<?> packet,net.minecraft.network.PacketSendListener listener){}
        };
        return player;
    }
    static ItemStack chapter(Wandering.Kind k){return new ItemStack(NewContent.CHAPTERS.get(k.id()).get());}
    static ItemStack bag(Player p){var s=new ItemStack(NewContent.BAGS.get(0).get());p.getInventory().setItem(8,s);return s;}
    @GameTest(template="room") public static void allNineChaptersOpenThroughOrdinarySockets(GameTestHelper h){
        var p=h.makeMockPlayer(GameType.SURVIVAL);var bag=bag(p);var m=new CompendiumMenu(1,p.getInventory(),bag);
        for(var k:Wandering.Kind.values()){
            var page=chapter(k);var s=m.getSlot(CompendiumMenu.PAGE);h.assertTrue(s.mayPlace(page),"Upgrade fits side socket "+k);
            s.set(page);h.assertTrue(m.clickMenuButton(p,10)&&m.wing()==k.wing(),"Open "+k);m.broadcastChanges();
            s.set(ItemStack.EMPTY);m.broadcastChanges();h.assertTrue(m.wing()==0,"Removing chapter closes "+k);
        }h.succeed();
    }
    @GameTest(template="room") public static void restockKeepsIdentityAndRespectsTheCharter(GameTestHelper h){
        var l=h.getLevel();var p=h.makeMockPlayer(GameType.SURVIVAL);p.giveExperienceLevels(15);var bag=bag(p);
        var origin=h.absolutePos(new BlockPos(2,2,2));ConnectedGameTests.shelf(l,origin);var ch=ConnectedGameTests.node(l,origin.east(),Connections.CHARTER.get());ch.owner=UUID.randomUUID();ch.change(true);
        var paper=new ItemStack(Items.PAPER,10);paper.set(DataComponents.CUSTOM_NAME,Component.literal("Expedition notes"));
        try(var own=new LibraryIndex(l,origin).identity(ch.owner,false);var guest=new LibraryIndex(l,origin).as(p)){
            own.file(paper.copy());own.file(new ItemStack(Items.PAPER,9));
            var menu=new CompendiumMenu(2,p.getInventory(),bag);menu.getSlot(CompendiumMenu.PAGE).set(chapter(Wandering.Kind.REPLENISHMENT));
            p.getInventory().setItem(0,paper.copyWithCount(6));menu.clickMenuButton(p,10);h.assertTrue(menu.clickMenuButton(p,92),"Remember exact held slot target");p.getInventory().setItem(0,ItemStack.EMPTY);
            var mounted=Wandering.page(bag,Wandering.Kind.REPLENISHMENT);h.assertTrue(Wandering.restock(guest,p,bag,mounted)==0,"Charter denies withdrawals");
            ch.grants.put(p.getUUID(),Connections.WITHDRAW);ch.change(true);h.assertTrue(Wandering.restock(guest,p,bag,mounted)==6&&ItemStack.isSameItemSameComponents(p.getInventory().getItem(0),paper),"Restore selected named item and exactly its target");
            h.assertTrue(Wandering.restock(guest,p,bag,mounted)==0,"Full target does not pay twice");
            p.getInventory().setItem(0,new ItemStack(Items.STICK));h.assertTrue(Wandering.restock(guest,p,bag,mounted)==0,"An unrelated hotbar item stays in place");
        }h.succeed();
    }
    @GameTest(template="room") public static void loadoutsStorePhysicalArmorAndSurviveReopen(GameTestHelper h){
        var p=h.makeMockPlayer(GameType.SURVIVAL);var bag=bag(p);var menu=new CompendiumMenu(1,p.getInventory(),bag);
        menu.getSlot(CompendiumMenu.PAGE).set(chapter(Wandering.Kind.EQUIPMENT));menu.clickMenuButton(p,10);
        var helmet=new ItemStack(Items.DIAMOND_HELMET);helmet.setDamageValue(45);p.setItemSlot(EquipmentSlot.HEAD,helmet);
        p.setItemSlot(EquipmentSlot.OFFHAND,new ItemStack(Items.SHIELD));h.assertTrue(menu.clickMenuButton(p,92)&&p.getItemBySlot(EquipmentSlot.HEAD).isEmpty()&&p.getOffhandItem().isEmpty(),"Store actual equipped items");
        var reopened=new CompendiumMenu(2,p.getInventory(),bag);reopened.clickMenuButton(p,10);reopened.clickMenuButton(p,90);
        h.assertTrue(reopened.clickMenuButton(p,92)&&p.getOffhandItem().isEmpty(),"Second profile stays empty");reopened.clickMenuButton(p,90);
        h.assertTrue(reopened.clickMenuButton(p,92)&&ItemStack.matches(p.getItemBySlot(EquipmentSlot.HEAD),helmet)&&p.getOffhandItem().is(Items.SHIELD),"Original wear and equipment restored");
        h.succeed();
    }
    @GameTest(template="room") public static void classificationTabsAreIndependentAndComponentAware(GameTestHelper h){
        var p=h.makeMockPlayer(GameType.SURVIVAL);var bag=bag(p);var m=new CompendiumMenu(1,p.getInventory(),bag);m.getSlot(CompendiumMenu.PAGE).set(chapter(Wandering.Kind.CLASSIFICATION));m.clickMenuButton(p,10);
        var s=new ItemStack(Items.MAP);s.set(DataComponents.CUSTOM_NAME,Component.literal("Expeditions"));m.setCarried(s);
        h.assertTrue(m.clickMenuButton(p,92)&&m.clickMenuButton(p,93),"Add exact title and name tab with a sample");var page=m.chapterStack();
        h.assertTrue(Wandering.members(page,0,p).contains(new ItemKey(s))&&!Wandering.members(page,0,p).contains(new ItemKey(new ItemStack(Items.MAP)))&&Wandering.categoryName(page,0).equals("Expeditions"),"Tag/name preserved");
        m.clickMenuButton(p,96);h.assertTrue(Wandering.members(page,1,p).isEmpty()&&m.getCarried()==s,"Changing tabs does not consume or move the sample");
        var reopened=Wandering.page(bag,Wandering.Kind.CLASSIFICATION);h.assertTrue(Wandering.selection(reopened,4)==1&&Wandering.members(reopened,0,p).size()==1,"Independent tabs persist");h.succeed();
    }
    @GameTest(template="room") public static void collectionRespectsOwnershipAndSpace(GameTestHelper h){
        var p=h.makeMockPlayer(GameType.SURVIVAL);p.giveExperienceLevels(15);var bag=bag(p);var l=h.getLevel();var pos=h.absolutePos(new BlockPos(3,2,3));p.setPos(pos.getCenter());
        ConnectedGameTests.shelf(l,pos);var drop=new ItemEntity(l,p.getX(),p.getY(),p.getZ(),new ItemStack(Items.HONEYCOMB,5));drop.setNoPickUpDelay();drop.setTarget(UUID.randomUUID());l.addFreshEntity(drop);
        try(var lib=new LibraryIndex(l,pos).as(p)){
            h.assertTrue(Wandering.collect(lib,p,bag)==0&&drop.isAlive(),"Someone else's protected drop remains in world");drop.setTarget(p.getUUID());drop.setPickUpDelay(10);
            h.assertTrue(Wandering.collect(lib,p,bag)==0,"Pickup delay is respected");drop.setNoPickUpDelay();
            h.assertTrue(Wandering.collect(lib,p,bag)==5&&!drop.isAlive(),"Five objects physically transferred");
            lib.refresh();h.assertTrue(lib.count(new ItemKey(new ItemStack(Items.HONEYCOMB)))==5,"Exactly five filed");}
        h.succeed();
    }
    @GameTest(template="room") public static void mendingUsesStoredXpAndAppraisalLeavesStockAlone(GameTestHelper h){
        var l=h.getLevel();var pos=h.absolutePos(new BlockPos(2,2,2));var shelf=ConnectedGameTests.shelf(l,pos);
        var bank=new ItemStack(Volumes.TYPES.get("experience").getFirst().get());((ResourceVolume)bank.getItem()).set(bank,3);shelf.mount(4,bank);
        var p=h.makeMockPlayer(GameType.SURVIVAL);var pick=new ItemStack(Items.IRON_PICKAXE);pick.setDamageValue(8);
        try(var lib=new LibraryIndex(l,pos).as(p)){h.assertTrue(Wandering.repair(lib,p,pick)&&pick.getDamageValue()==2,"Three stored XP restore six durability");
            h.assertTrue(!Wandering.repair(lib,p,pick)&&p.totalExperience==0,"No personal XP fallback");}
        var barrel=pos.south();l.setBlockAndUpdate(barrel,Blocks.BARREL.defaultBlockState());var be=(BarrelBlockEntity)l.getBlockEntity(barrel);be.setItem(0,new ItemStack(Items.IRON_INGOT,7));
        var use=new UseOnContext(p,InteractionHand.MAIN_HAND,new BlockHitResult(Vec3.atCenterOf(barrel),Direction.NORTH,barrel,false));
        h.assertTrue(Wandering.inspect(use,bag(p))&&be.getItem(0).getCount()==7,"Appraising a real barrel leaves its contents intact");h.succeed();
    }
    @GameTest(template="room") public static void returnLeavesBlockedDestinationsAlone(GameTestHelper h){
        var l=h.getLevel();var pos=h.absolutePos(new BlockPos(3,2,3));l.setBlockAndUpdate(pos,Scriptorium.LECTERN.get().defaultBlockState());
        var p=localPlayer(h,"ReturningScholar");
        try(var lib=new LibraryIndex(l,pos).as(p)){
            var bag=bag(p);Wireless.pair(bag,l,pos);var fee=new ItemStack(NewContent.GNOSIS.get(),2);p.getInventory().setItem(2,fee);
            p.setPos(pos.east(3).getCenter());var start=p.position();var menu=new CompendiumMenu(1,p.getInventory(),bag);
            menu.getSlot(CompendiumMenu.PAGE).set(chapter(Wandering.Kind.RETURN));menu.clickMenuButton(p,10);
            for(var side:java.util.List.of(pos.north(),pos.east(),pos.south(),pos.west(),pos.above())){
                if(!side.below().equals(pos))l.setBlockAndUpdate(side.below(),Blocks.STONE.defaultBlockState());
                l.setBlockAndUpdate(side,Blocks.STONE.defaultBlockState());
            }
            h.assertTrue(!menu.clickMenuButton(p,92)&&p.position().equals(start)&&fee.getCount()==2,"Blocked return preserves player and Gnosis");
            l.setBlockAndUpdate(pos.north(),Blocks.AIR.defaultBlockState());l.setBlockAndUpdate(pos.north().above(),Blocks.AIR.defaultBlockState());
            l.setBlockAndUpdate(pos.north().below(),Blocks.MAGMA_BLOCK.defaultBlockState());
            h.assertTrue(!menu.clickMenuButton(p,92)&&fee.getCount()==2,"A hazardous floor is refused");
            l.setBlockAndUpdate(pos.north().below(),Blocks.STONE.defaultBlockState());
            h.assertTrue(menu.clickMenuButton(p,92)&&p.blockPosition().equals(pos.north())&&fee.getCount()==1,"Return finds clear supported position and spends exactly one Gnosis");
        }h.succeed();
    }
    @GameTest(template="room") public static void administrationTransfersRealLeavesAndRechecksAccess(GameTestHelper h){
        var l=h.getLevel();var pos=h.absolutePos(new BlockPos(2,2,2));l.setBlockAndUpdate(pos,Scriptorium.LECTERN.get().defaultBlockState());
        var target=pos.east();l.setBlockAndUpdate(target,Bindery.COMBINER.get().defaultBlockState());var desk=(BinderyEntity)l.getBlockEntity(target);
        var p=localPlayer(h,"AdminScholar");
        try{
            var bag=bag(p);Wireless.pair(bag,l,pos);
            var leaf=BinderyGameTests.pattern(h,java.util.List.of(new ItemStack(Items.OAK_LOG)),1,1);var prototype=leaf.copy();
            var menu=new CompendiumMenu(1,p.getInventory(),bag);menu.getSlot(CompendiumMenu.PAGE).set(chapter(Wandering.Kind.ADMINISTRATION));menu.clickMenuButton(p,10);
            p.setShiftKeyDown(true);p.setItemInHand(InteractionHand.MAIN_HAND,bag);var hit=new BlockHitResult(target.getCenter(),Direction.UP,target,false);
            h.assertTrue(Wandering.inspectOrMark(new UseOnContext(p,InteractionHand.MAIN_HAND,hit),bag).consumesAction(),"Catalogue selected from the world");
            p.setShiftKeyDown(false);menu.setCarried(leaf);h.assertTrue(menu.clickMenuButton(p,94)&&leaf.isEmpty()&&ItemStack.matches(prototype,desk.patterns.get(0)),"Actual cursor leaf filed");
            h.assertTrue(menu.clickMenuButton(p,95)&&desk.patterns.get(0).isEmpty()&&p.getInventory().contains(prototype),"Leaf retrieved into inventory once");
            h.assertTrue(!menu.clickMenuButton(p,95),"Cannot retrieve a leaf twice");
            h.assertTrue(menu.clickMenuButton(p,92)&&p.containerMenu instanceof WorkLedgerMenu ledger&&ledger.stillValid(p),"Portable jobs open in existing live ledger");
            var ch=ConnectedGameTests.node(l,pos.west(),Connections.CHARTER.get());ch.owner=UUID.randomUUID();ch.change(true);
            h.assertTrue(!p.containerMenu.stillValid(p),"Revoking remote access invalidates open administrator ledger");
        }finally{p.closeContainer();}h.succeed();
    }
    @GameTest(template="room") public static void allNineRecipesResolveToTheirChapter(GameTestHelper h){
        var level=h.getLevel();var materials=java.util.List.of(Items.BARREL,Items.HOPPER,Items.ENDER_PEARL,Items.BRICKS,Items.ANVIL,Items.ARMOR_STAND,Items.SPYGLASS,Items.WRITABLE_BOOK,Items.NAME_TAG);
        for(var k:Wandering.Kind.values()){
            var input=net.minecraft.world.item.crafting.CraftingInput.of(2,2,java.util.List.of(
                new ItemStack(Items.BOOK),new ItemStack(materials.get(k.ordinal())),new ItemStack(Items.FEATHER),new ItemStack(NewContent.GNOSIS.get())));
            var recipes=level.getRecipeManager().getRecipesFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING,input,level);
            h.assertTrue(recipes.size()==1&&recipes.getFirst().value().assemble(input,level.registryAccess()).is(chapter(k).getItem()),"Unique craft for "+k.id());
        }
        h.succeed();
    }
    @GameTest(template="room") public static void constructionReplacesOnlyAPlacedBlock(GameTestHelper h){
        var l=h.getLevel();var origin=h.absolutePos(new BlockPos(2,2,2));l.setBlockAndUpdate(origin,Scriptorium.LECTERN.get().defaultBlockState());
        ConnectedGameTests.shelf(l,origin.east());var anchor=origin.south(2);l.setBlockAndUpdate(anchor,Blocks.STONE.defaultBlockState());
        var p=net.neoforged.neoforge.common.util.FakePlayerFactory.get(l,new com.mojang.authlib.GameProfile(UUID.randomUUID(),"BuildingScholar"));
        p.setGameMode(GameType.SURVIVAL);p.setPos(anchor.east(2).getCenter());p.giveExperienceLevels(5);
        var bag=bag(p);Wireless.pair(bag,l,origin);var menu=new CompendiumMenu(2,p.getInventory(),bag);
        menu.getSlot(CompendiumMenu.PAGE).set(chapter(Wandering.Kind.CONSTRUCTION));menu.clickMenuButton(p,10);menu.clickMenuButton(p,91);
        try(var lib=new LibraryIndex(l,origin).as(p)){
            var blocks=new ItemStack(Items.BRICKS,3);lib.file(blocks.copy());p.setItemInHand(InteractionHand.MAIN_HAND,blocks);
            var hit=new BlockHitResult(anchor.getCenter().add(0,.5,0),Direction.UP,anchor,false);
            p.gameMode.useItemOn(p,l,blocks,InteractionHand.MAIN_HAND,hit);
            h.assertTrue(l.getBlockState(anchor.above()).is(Blocks.BRICKS)&&blocks.getCount()==2,"Survival placement spent one real block");
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.tick.PlayerTickEvent.Post(p));
            h.assertTrue(blocks.getCount()==3,"Construction restored the spent block");lib.refresh();h.assertTrue(lib.count(new ItemKey(blocks))==2,"Exactly one withdrawn from library");
            blocks.shrink(1);net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.tick.PlayerTickEvent.Post(p));
            h.assertTrue(blocks.getCount()==2,"Changing the hand without placement is not restocked");
        }h.succeed();
    }
}
