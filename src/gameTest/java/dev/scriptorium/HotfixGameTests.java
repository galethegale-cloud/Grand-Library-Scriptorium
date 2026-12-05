package dev.scriptorium;

import java.util.List;
import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder("scriptorium") @PrefixGameTestTemplate(false)
public final class HotfixGameTests {
    private static ItemStack marker(Player p,int mode){
        var mark=new ItemStack(NewContent.MARK.get());
        Atlases.edit(mark,tag->tag.putInt("Mode",mode));p.setItemInHand(InteractionHand.MAIN_HAND,mark);return mark;
    }
    private static void mark(Player p,BlockPos pos){p.getMainHandItem().onItemUseFirst(WorkshopGameTests.hit(p,pos));}
    private static void floor(GameTestHelper h,int length){
        for(int x=0;x<=length;x++)for(int z=0;z<6;z++)h.setBlock(new BlockPos(x,0,z),Blocks.STONE);
    }
    @GameTest(template="hall",timeoutTicks=320)
    public static void keeperWalksToTheRequestedSecondCatalogue(GameTestHelper h){
        floor(h,20);var l=h.getLevel();var a=new BlockPos(2,1,1);var b=new BlockPos(15,1,1);
        h.setBlock(a,Bindery.COMBINER.get());h.setBlock(b,Bindery.COMBINER.get());h.setBlock(b.east(),Scriptorium.SHELF.get());
        BinderyEntity first=h.getBlockEntity(a),second=h.getBlockEntity(b);ShelfEntity shelf=h.getBlockEntity(b.east());
        h.setBlock(a.west(),Scriptorium.LECTERN.get());LibraryLinks.get(l).toggle(l,h.absolutePos(a.west()),second.getBlockPos());
        shelf.mount(0,new ItemStack(Scriptorium.VOLUME.get()));shelf.mount(1,new ItemStack(Scriptorium.VOLUME.get()));shelf.insert(0,new ItemStack(Items.OAK_LOG),1,false);
        second.patterns.set(0,BinderyGameTests.pattern(h,List.of(new ItemStack(Items.OAK_LOG)),1,1));
        var keeper=h.spawn(Bindery.KEEPER.get(),3,1,3);var p=h.makeMockPlayer(GameType.CREATIVE);marker(p,4);
        p.interactOn(keeper,InteractionHand.MAIN_HAND);mark(p,first.getBlockPos());mark(p,second.getBlockPos());
        var state=new CompoundTag();keeper.addAdditionalSaveData(state);keeper.readAdditionalSaveData(state);
        h.assertTrue(keeper.assigned(l,first.getBlockPos())&&keeper.assigned(l,second.getBlockPos()),"Both destinations bound through player interactions and persisted");
        var key=new ItemKey(new ItemStack(Items.OAK_PLANKS));
        try(var idx=new LibraryIndex(l,h.absolutePos(a.west()))){
            var orders=new OrderMenu(1,p.getInventory(),idx);p.setPos(h.absolutePos(a.west()).above().getCenter());orders.update();
            h.assertTrue(orders.icons.getItem(0).is(Items.OAK_PLANKS)&&orders.clickMenuButton(p,2),"Distant pattern is visible and the order can queue");
            h.assertTrue(second.queued()==1&&idx.count(key)==0,"Queueing did not craft at a distance");
        }
        h.succeedWhen(()->{h.assertTrue(second.index().count(key)==4,"Keeper has walked to B and made four planks");h.assertTrue(WorkerPath.inReach(keeper,second.getBlockPos())&&second.queued()==0,"Worker reached B and completed one order");});
    }

    @GameTest(template="hall",timeoutTicks=420)
    public static void markedWormWalksAnEntireRoute(GameTestHelper h){
        floor(h,14);var a=new BlockPos(2,1,1);var b=new BlockPos(11,1,1);
        h.setBlock(a,Blocks.CHEST);h.setBlock(b,Blocks.CHEST);ChestBlockEntity from=h.getBlockEntity(a),to=h.getBlockEntity(b);
        from.setItem(0,new ItemStack(Items.DIRT,19));from.setItem(1,new ItemStack(Items.COBBLESTONE,3));
        var p=h.makeMockPlayer(GameType.SURVIVAL);var worm=h.spawn(Bindery.WORM.get(),3,1,2);
        p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(NewContent.GNOSIS.get()));p.interactOn(worm,InteractionHand.MAIN_HAND);
        var m=marker(p,1);p.interactOn(worm,InteractionHand.MAIN_HAND);mark(p,from.getBlockPos());
        m.use(h.getLevel(),p,InteractionHand.MAIN_HAND);mark(p,to.getBlockPos());
        m.use(h.getLevel(),p,InteractionHand.MAIN_HAND);p.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(Items.DIRT));p.interactOn(worm,InteractionHand.MAIN_HAND);
        var state=new CompoundTag();worm.addAdditionalSaveData(state);worm.readAdditionalSaveData(state);
        h.assertTrue(from.getBlockPos().equals(worm.source)&&to.getBlockPos().equals(worm.dest),"Separate route endpoints remain after reload");
        h.succeedWhen(()->h.assertTrue(to.getItem(0).is(Items.DIRT)&&to.getItem(0).getCount()==19&&from.getItem(1).getCount()==3,"Courier trips. Position "+worm.position()+" / target "+to.getBlockPos()+" / cargo "+worm.cargo+" / chests "+from.getItem(0)+" & "+to.getItem(0)+" / AI "+worm.isEffectiveAi()+" / sitting "+worm.isOrderedToSit()+" / path "+worm.getNavigation().getPath()));
    }

    @GameTest(template="room")
    public static void chaptersAndBackpackShareTheMenu(GameTestHelper h){
        var p=h.makeMockPlayer(GameType.SURVIVAL);var book=new ItemStack(NewContent.BAGS.get(3).get());p.setItemInHand(InteractionHand.MAIN_HAND,book);
        var m=new CompendiumMenu(9,p.getInventory(),book);
        for(int i=1;i<=5;i++)m.getSlot(35+i).set(new ItemStack(NewContent.CHAPTERS.get(ChapterWing.NAMES.get(i)).get()));
        m.clickMenuButton(p,1);m.getSlot(0).set(new ItemStack(Items.OAK_LOG));
        h.assertTrue(m.clickMenuButton(p,10)&&m.wing()==1&&m.page()==1,"Chapter opened without closing the bag or resetting its page");
        m.clicked(0,0,ClickType.PICKUP,p);m.clicked(m.chapters.start[1],0,ClickType.PICKUP,p);
        h.assertTrue(m.getSlot(m.chapters.output[1]).getItem().getCount()==4,"Embedded crafting grid previews actual result");
        m.quickMoveStack(p,m.chapters.output[1]);
        h.assertTrue(m.getSlot(0).getItem().is(Items.OAK_PLANKS)&&m.getSlot(0).getItem().getCount()==4&&!m.getSlot(m.chapters.start[1]).hasItem(),"One log produced four planks in the open backpack");
        m.clickMenuButton(p,11);m.getSlot(m.chapters.start[2]).set(new ItemStack(Items.STONE));h.assertTrue(m.clickMenuButton(p,32)&&m.getSlot(m.chapters.output[2]).hasItem(),"Stonecutter recipes can be picked in the wing");
        m.clicked(m.chapters.output[2],0,ClickType.PICKUP,p);h.assertTrue(!m.getCarried().isEmpty(),"Stonecutting output can be taken");m.clicked(1,0,ClickType.PICKUP,p);
        m.clickMenuButton(p,12);m.getSlot(m.chapters.start[3]).set(new ItemStack(Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE));m.getSlot(m.chapters.start[3]+1).set(new ItemStack(Items.DIAMOND_SWORD));m.getSlot(m.chapters.start[3]+2).set(new ItemStack(Items.NETHERITE_INGOT));h.assertTrue(m.getSlot(m.chapters.output[3]).getItem().is(Items.NETHERITE_SWORD),"Smithing result resolves in the same menu");m.quickMoveStack(p,m.chapters.output[3]);
        m.clickMenuButton(p,13);m.getSlot(m.chapters.start[4]+1).set(new ItemStack(Items.PAPER));m.clickMenuButton(p,2);
        h.assertTrue(m.wing()==0&&p.getInventory().countItem(Items.PAPER)==1,"Folding returns unspent cartography ingredients exactly once");m.removed(p);
        var reopened=new CompendiumMenu(10,p.getInventory(),book);reopened.clickMenuButton(p,1);h.assertTrue(reopened.getSlot(0).getItem().getCount()==4,"Backpack page persisted");h.succeed();
    }
    @GameTest(template="room")
    public static void travelAndWirelessUseTheOpenBackpack(GameTestHelper h){
        var level=h.getLevel();var p=net.neoforged.neoforge.common.util.FakePlayerFactory.get(level,new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(),"WingReader"));
        var desk=new BlockPos(2,2,2);h.setBlock(desk,Scriptorium.LECTERN.get());h.setBlock(desk.east(),Scriptorium.SHELF.get());
        ShelfEntity shelf=h.getBlockEntity(desk.east());shelf.mount(0,new ItemStack(Scriptorium.VOLUME.get()));
        var bag=new ItemStack(NewContent.BAGS.get(3).get());Atlases.edit(bag,t->t.putBoolean("Wireless",true));
        p.setItemInHand(InteractionHand.MAIN_HAND,bag);Wireless.pair(bag,level,h.absolutePos(desk));p.setPos(h.absolutePos(desk).above().getCenter());
        var menu=new CompendiumMenu(4,p.getInventory(),bag);
        menu.getSlot(CompendiumMenu.PAGE).set(new ItemStack(Volumes.at("travel",0)));
        menu.clickMenuButton(p,1);menu.getSlot(0).set(new ItemStack(Items.BOOK));
        h.assertTrue(menu.clickMenuButton(p,10)&&menu.wing()==6&&menu.clickMenuButton(p,52),"Travel wing marks the current spot");
        var atlas=menu.getSlot(CompendiumMenu.PAGE).getItem();h.assertTrue(Atlases.tag(atlas).getList("Stops",10).size()==1,"Mounted atlas saved its visited stop");
        h.assertTrue(menu.clickMenuButton(p,20)&&menu.wing()==7,"Wireless opens beside the bag");
        p.giveExperiencePoints(20);menu.setCarried(new ItemStack(Items.DIRT,5));menu.clickMenuButton(p,62);
        var key=new ItemKey(new ItemStack(Items.DIRT));h.assertTrue(menu.getCarried().isEmpty()&&menu.wirelessMenu.index.count(key)==5,"Deposited exactly the held five items");
        var page=menu.wirelessMenu.page();menu.wirelessMenu.take(page.ticket(),0,true);
        h.assertTrue(p.getInventory().countItem(Items.DIRT)==1,"Withdrew one item through the live wireless page");
        menu.clickMenuButton(p,2);h.assertTrue(menu.page()==1&&menu.getSlot(0).getItem().is(Items.BOOK),"Both wings kept the same backpack page");menu.removed(p);
        var reopened=new CompendiumMenu(5,p.getInventory(),bag);h.assertTrue(Atlases.tag(reopened.getSlot(CompendiumMenu.PAGE).getItem()).getList("Stops",10).size()==1,"Travel mark persisted in the bag");h.succeed();
    }
    @GameTest(template="room")
    public static void grassIsVisibleUnderOpenFurniture(GameTestHelper h){
        var ground=h.absolutePos(new BlockPos(2,1,2));var l=h.getLevel();l.setBlockAndUpdate(ground,Blocks.GRASS_BLOCK.defaultBlockState());
        for(var b:List.of(NewContent.PRESS.get(),NewContent.WING.get(),Bindery.PORT.get(),Bindery.REQUESTER.get(),Workshop.SCRIBE.get(),Atlases.DESK.get(),Scriptorium.LECTERN.get())){
            l.setBlockAndUpdate(ground.above(),b.defaultBlockState());
            h.assertTrue(Block.shouldRenderFace(l.getBlockState(ground),l,ground,Direction.UP,ground.above()),"Grass top visible beneath "+b.getName().getString());
        }h.succeed();
    }
}
