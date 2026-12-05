package dev.scriptorium;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.*;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.*;
import net.minecraft.world.item.enchantment.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.gametest.*;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

@GameTestHolder("scriptorium")
@PrefixGameTestTemplate(false)
public class ArcanaGameTests {
    static final BlockPos CENTER=new BlockPos(3,3,3);
    static Holder<Enchantment> spell(GameTestHelper h, ResourceKey<Enchantment> key){
        return h.getLevel().registryAccess().registryOrThrow(Registries.ENCHANTMENT).getHolderOrThrow(key);
    }
    static ArcaneStation archive(GameTestHelper h){
        h.setBlock(CENTER,ArchiveTable.TABLE.get());
        for(var face:Direction.Plane.HORIZONTAL)h.setBlock(CENTER.relative(face),Arcana.PLINTH.get());
        return h.getBlockEntity(CENTER);
    }
    static ShelfEntity bank(GameTestHelper h,int amount){
        var shelf=ConnectedGameTests.shelf(h.getLevel(),h.absolutePos(CENTER.below()));
        var xp=(ResourceVolume)Volumes.at("experience",1);var book=new ItemStack(xp);
        xp.set(book,amount);shelf.mount(4,book);return shelf;
    }
    static ArcaneScribe staff(GameTestHelper h,ArcaneStation st){
        var worker=h.spawn(Arcana.SCRIBE.get(),CENTER.above());
        worker.setNoAi(true);worker.desks.add(Connections.point(h.getLevel(),st.getBlockPos()));worker.serving=st.getBlockPos();st.scribe=worker.getUUID();return worker;
    }
    @GameTest(template="hall")
    public static void cancelingMagicalOrderReturnsTheOriginalEvenWithoutScribe(GameTestHelper h){
        h.setBlock(CENTER,NewContent.PRESS.get());ArcaneStation press=h.getBlockEntity(CENTER);
        bank(h,250);staff(h,press);
        var p=h.makeMockPlayer(GameType.SURVIVAL);var pos=press.getBlockPos();
        p.moveTo(pos.getX()+.5,pos.getY()+1,pos.getZ()+.5);
        var menu=new OrderMenu(2,p.getInventory(),new LibraryIndex(h.getLevel(),pos));
        try{
            var lib=menu.index;lib.refresh();lib.file(new ItemStack(Items.GOLD_INGOT));
            var key=new ItemKey(new ItemStack(NewContent.GNOSIS.get()));h.assertTrue(new LibraryCrafting(lib).enqueue(key,p.getUUID()),"Placed paid stock order");
            press.scribe=null;menu.update();
            h.assertTrue(menu.icons.getItem(0).is(NewContent.GNOSIS.get())&&menu.state.get(3)==1,"Unstaffed pending order remains visible");
            h.assertTrue(menu.clickMenuButton(p,8),"Patron canceled from the menu");press.tick(h.getLevel());menu.update();
            h.assertTrue(press.jobs.isEmpty()&&lib.count(new ItemKey(new ItemStack(Items.GOLD_INGOT)))==1&&new ArchiveCollection(lib).experience==250,"Reservation returned exactly once with its original XP balance");
            h.assertTrue(OrderNotices.get(h.getLevel()).ready(p.getUUID()).isEmpty(),"Cancelled orders do not issue success notices");
        }finally{menu.removed(p);}
        h.succeed();
    }
    @GameTest(template="hall")
    public static void chapterElevenStationsBecomeDiscoverableOnFirstNetworkScan(GameTestHelper h){
        var level=h.getLevel();
        h.setBlock(CENTER,ArchiveTable.TABLE.get());h.setBlock(CENTER.east(),NewContent.PRESS.get());
        var archive=h.absolutePos(CENTER);var press=h.absolutePos(CENTER.east());
        level.removeBlockEntity(archive);level.removeBlockEntity(press);
        try(var index=new LibraryIndex(level,archive)){
            index.refresh();
            h.assertTrue(index.magical.size()==2&&index.magical.stream().anyMatch(ArcaneStation::press),
                "Both old block states acquire their station without a player opening them");
        }
        h.succeed();
    }
    @GameTest(template="hall")
    public static void teachingMultipleSpellsSurvivesHarvestAndPlacement(GameTestHelper h){
        var st=archive(h);var p=h.makeMockPlayer(GameType.SURVIVAL);var sharp=spell(h,Enchantments.SHARPNESS);var unbreaking=spell(h,Enchantments.UNBREAKING);
        var book=Arcana.inscribed(Arcana.inscribed(new ItemStack(Items.BOOK),sharp,1),unbreaking,2);
        var duplicate=book.copy();st.teach(p,book);
        h.assertTrue(book.isEmpty()&&st.learned.size()==2,"One book taught both enchantments");
        st.teach(p,duplicate);h.assertTrue(duplicate.isEmpty()&&p.totalExperience==(Arcana.cost(1)+Arcana.cost(2))/2,"Duplicate refunded its two XP shares");
        var drop=Block.getDrops(st.getBlockState(),h.getLevel(),st.getBlockPos(),st).stream().filter(i->i.is(ArchiveTable.TABLE.get().asItem())).findFirst().orElseThrow();
        h.assertTrue(drop.has(Arcana.MEMORY.get()),"The survival block drop holds permanent knowledge");
        h.setBlock(CENTER.above(2),ArchiveTable.TABLE.get());ArcaneStation rebuilt=h.getBlockEntity(CENTER.above(2));rebuilt.applyComponentsFromItemStack(drop);
        h.assertTrue(st.learned.equals(rebuilt.learned),"Moving the Archive preserves knowledge");h.succeed();
    }
    @GameTest(template="hall")
    public static void taughtRankOneReachesTenAndCanBeRemovedIndividually(GameTestHelper h){
        var st=archive(h);bank(h,0);var p=h.makeMockPlayer(GameType.SURVIVAL);var sharp=spell(h,Enchantments.SHARPNESS);
        st.teach(p,Arcana.inscribed(new ItemStack(Items.BOOK),sharp,1));p.getInventory().setItem(0,new ItemStack(Items.IRON_SWORD));p.getInventory().setItem(1,new ItemStack(NewContent.GNOSIS.get()));
        p.giveExperiencePoints(Arcana.cost(10));var session=new ArchiveSession(p);
        try{
            session.connect(new LibraryIndex(h.getLevel(),st.getBlockPos()));for(int k=1;k<10;k++)session.control(ArchiveSession.HIGHER);
            h.assertTrue(session.data.get(ArchiveSession.LEVEL)==10&&session.data.get(ArchiveSession.COST)==30970,"Rank X uses the complete level-100 XP curve");
            session.control(86);h.assertTrue(session.data.get(ArchiveSession.STATUS)==ArchiveSession.NEED_XP,"Fallback switch protects personal XP");
            session.control(86);h.assertTrue(session.apply(session.data.get(ArchiveSession.TICKET)),"Paid the exact personal XP shortfall");
            h.assertTrue(p.totalExperience==0&&p.getInventory().getItem(1).isEmpty()&&EnchantmentHelper.getEnchantmentsForCrafting(p.getInventory().getItem(0)).getLevel(sharp)==10,"XP and Gnosis spent once, rank ten inscribed");
            h.assertTrue(session.control(87)&&EnchantmentHelper.getEnchantmentsForCrafting(p.getInventory().getItem(0)).isEmpty(),"Free extraction cleaned the sword");
            h.assertTrue(p.getInventory().contains(i->i.is(Items.ENCHANTED_BOOK)&&EnchantmentHelper.getEnchantmentsForCrafting(i).getLevel(sharp)==10),"Removed enchantment became a separate book");
        }finally{session.close();}h.succeed();
    }
    @GameTest(template="hall")
    public static void plinthsControlCursesCompatibilityAndBatchCapacity(GameTestHelper h){
        var st=archive(h);var curse=spell(h,Enchantments.VANISHING_CURSE);var smite=spell(h,Enchantments.SMITE);var sharp=spell(h,Enchantments.SHARPNESS);
        var sword=Arcana.inscribed(new ItemStack(Items.IRON_SWORD),smite,2);
        h.assertTrue(!Arcana.supports(st,sword,curse)&&!Arcana.supports(st,sword,sharp),"Base station enforces curse and compatibility policies");
        h.setBlock(CENTER.east(),Arcana.CURSES.get());h.setBlock(CENTER.west(),Arcana.HARMONY.get());h.setBlock(CENTER.north(),Arcana.BATCH.get());
        h.assertTrue(Arcana.supports(st,sword,curse)&&Arcana.supports(st,sword,sharp)&&Arcana.cap(curse)==1,"Upgrades unlock curses and conflicts while single-rank enchantments stay binary");
        for(int i=0;i<4;i++){h.assertTrue(st.room(),"Batch has space for input "+(i+1));st.returns.add(new ItemStack(Items.BOOK));}
        h.assertTrue(!st.room(),"A fifth input is refused");h.succeed();
    }
    @GameTest(template="hall")
    public static void automatedInscriptionRestoresJobAndNotifiesOnlyBuyer(GameTestHelper h){
        var st=archive(h);bank(h,450);var worker=staff(h,st);var p=h.makeMockPlayer(GameType.SURVIVAL);var sharp=spell(h,Enchantments.SHARPNESS);
        st.teach(p,Arcana.inscribed(new ItemStack(Items.BOOK),sharp,1));var iron=new ItemStack(Items.IRON_SWORD);var wanted=Arcana.inscribed(iron,sharp,1);
        var leaf=new ItemStack(Bindery.LEAF.get());h.assertTrue(ArcanePattern.write(leaf,iron,wanted)&&st.install(leaf),"Written magical pattern installed");
        try(var lib=new LibraryIndex(h.getLevel(),st.getBlockPos()).as(p)){
            lib.refresh();h.assertTrue(lib.file(iron)==1,"Sword filed");var crafts=new LibraryCrafting(lib);var key=new ItemKey(wanted);
            h.assertTrue(crafts.products().containsKey(key)&&crafts.enqueue(key,p.getUUID()),"Order terminal can place the magical order");
            for(int k=0;k<20;k++)st.tick(h.getLevel());
            var saved=st.saveWithoutMetadata(h.getLevel().registryAccess());st.loadWithComponents(saved,h.getLevel().registryAccess());
            h.assertTrue(st.jobs.getFirst().ticks==20&&st.scribe.equals(worker.getUUID()),"The in-flight job retained its progress and worker");
            for(int k=20;k<60;k++)st.tick(h.getLevel());
            lib.refresh();h.assertTrue(st.jobs.isEmpty()&&lib.count(key)==1&&lib.count(new ItemKey(iron))==0,"Finished exactly one commission");
            h.assertTrue(new ArchiveCollection(lib).experience==450-Arcana.cost(1),"Debited raw XP exactly once");
            h.assertTrue(OrderNotices.get(h.getLevel()).ready(p.getUUID()).size()==1&&OrderNotices.get(h.getLevel()).ready(java.util.UUID.randomUUID()).isEmpty(),"Only the requester received the success");
        }h.succeed();
    }
    @GameTest(template="hall")
    public static void unpaidPressReturnsItsInputAndWaitsForRetry(GameTestHelper h){
        h.setBlock(CENTER,NewContent.PRESS.get());ArcaneStation st=h.getBlockEntity(CENTER);bank(h,0);staff(h,st);
        var one=new ItemStack(Items.GOLD_INGOT);var port=st.port;
        h.assertTrue(port.insertItem(0,one,true).isEmpty()&&st.jobs.isEmpty(),"Simulated insertion has no side effect");
        h.assertTrue(port.insertItem(0,one,false).isEmpty(),"Accepted the physical ingot");
        for(int k=0;k<60;k++)st.tick(h.getLevel());
        h.assertTrue(st.retryRequired&&st.jobs.isEmpty()&&port.extractItem(1,1,false).is(Items.GOLD_INGOT),"Unpaid commission returns its input");
        h.assertTrue(port.insertItem(0,one,false).getCount()==1,"External transport cannot retry endlessly");
        var saved=st.saveWithoutMetadata(h.getLevel().registryAccess());st.loadWithComponents(saved,h.getLevel().registryAccess());h.assertTrue(st.retryRequired,"Retry setting survives reload");h.succeed();
    }
    @GameTest(template="hall")
    public static void aBookAndQuillConvertsAnAllayAndKeepsItsInventory(GameTestHelper h){
        var p=h.makeMockPlayer(GameType.SURVIVAL);var a=h.spawn(EntityType.ALLAY,CENTER);a.getInventory().setItem(0,new ItemStack(Items.PAPER,3));
        p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.WRITABLE_BOOK));var e=new PlayerInteractEvent.EntityInteract(p,InteractionHand.MAIN_HAND,a);Arcana.convert(e);
        var workers=h.getLevel().getEntitiesOfClass(ArcaneScribe.class,a.getBoundingBox().inflate(2));h.assertTrue(e.isCanceled()&&workers.size()==1&&a.isRemoved()&&p.getMainHandItem().isEmpty(),"Converted exactly one Allay");
        var s=workers.getFirst();h.assertTrue(p.getUUID().equals(s.owner)&&s.getInventory().getItem(0).getCount()==3&&s.getMainHandItem().is(Items.WRITABLE_BOOK),"Owner, cargo and quill persisted");h.succeed();
    }
}
