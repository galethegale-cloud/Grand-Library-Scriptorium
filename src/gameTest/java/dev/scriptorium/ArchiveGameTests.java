package dev.scriptorium;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("scriptorium")
@PrefixGameTestTemplate(false)
public final class ArchiveGameTests {
    private static final BlockPos DESK = new BlockPos(2,2,2);

    @GameTest(template="hall",timeoutTicks=220)
    public static void ironGolemIgnoresKeeperAndDefendsAgainstHusk(GameTestHelper h) {
        for(int x=1;x<=7;x++) for(int z=1;z<=5;z++) h.setBlock(new BlockPos(x,1,z), Blocks.STONE);
        var golem=h.spawn(EntityType.IRON_GOLEM,3,2,3);
        var keeper=h.spawn(Bindery.KEEPER.get(),4,2,3);
        keeper.setNoAi(true);
        h.assertTrue(!Enemy.class.isInstance(keeper) && keeper.getType().getCategory()==MobCategory.CREATURE,"Keeper is a friendly creature");
        h.runAtTickTime(60,()->{
            h.assertTrue(golem.getTarget()!=keeper && keeper.getHealth()==keeper.getMaxHealth(),"Golem left the adjacent Keeper unharmed");
            var husk=h.spawn(EntityType.HUSK,5,2,3);
            husk.setNoAi(true);
            h.succeedWhen(()->h.assertTrue((golem.getTarget()==husk || husk.getHealth()<husk.getMaxHealth()) &&
                keeper.getHealth()==keeper.getMaxHealth(),"Golem responds to an actual hostile mob"));
        });
    }

    private static ItemStack enchanted(ItemStack stack, Holder<Enchantment> type, int level) {
        EnchantmentHelper.updateEnchantments(stack, map->map.set(type,level));
        return stack;
    }

    @GameTest(template="hall")
    public static void copiesAndCombinesWithoutSpendingTheSource(GameTestHelper h) {
        var level=h.getLevel();
        var sharp=level.registryAccess().registryOrThrow(Registries.ENCHANTMENT).getHolderOrThrow(Enchantments.SHARPNESS);
        h.setBlock(DESK,ArchiveTable.TABLE.get());
        h.setBlock(DESK.east(),Scriptorium.SHELF.get());
        ShelfEntity shelf=h.getBlockEntity(DESK.east());
        var source=enchanted(new ItemStack(Items.ENCHANTED_BOOK),sharp,2);
        var volume=new ItemStack(Scriptorium.VOLUME.get());
        shelf.mount(0,volume);
        h.assertTrue(shelf.insert(0,source,1,false)==1,"Filed the original enchanted book");
        var xp=(ResourceVolume)Volumes.at("experience",0);
        var bank=new ItemStack(xp);
        xp.set(bank,9);
        shelf.mount(1,bank);
        var player=h.makeMockPlayer(GameType.SURVIVAL);
        player.giveExperiencePoints(1000);
        player.getInventory().setItem(0,enchanted(new ItemStack(Items.IRON_SWORD),sharp,2));
        var session=new ArchiveSession(player);
        try {
            session.connect(new LibraryIndex(level,h.absolutePos(DESK)));
            h.assertTrue(session.data.get(ArchiveSession.STATUS)==ArchiveSession.READY,"Ordinary levels need XP only");
            player.getInventory().setItem(1,new ItemStack(NewContent.GNOSIS.get(),2));
            session.update();
            int ticket=session.data.get(ArchiveSession.TICKET);
            h.assertTrue(session.data.get(ArchiveSession.LEVEL)==3 && session.apply(ticket),"Two equal levels combine");
            h.assertTrue(EnchantmentHelper.getEnchantmentsForCrafting(player.getInventory().getItem(0)).getLevel(sharp)==3,"Wrote Sharpness III");
            h.assertTrue(xp.amount(bank)==0 && ResourceVolume.playerPoints(player)==164,"Upgrade II to III costs 845 points, spending 9 banked first");
            h.assertTrue(player.getInventory().getItem(1).getCount()==2 && !session.apply(ticket),"A repeated click cannot spend twice");
            h.assertTrue(StorageVolume.inscription(volume).count()==1,"Reference book remains filed");
            player.getInventory().setItem(0,new ItemStack(Items.BOOK));
            session.control(ArchiveSession.LOWER);
            h.assertTrue(session.apply(session.data.get(ArchiveSession.TICKET)),"A normal book can receive a copy");
            h.assertTrue(player.getInventory().getItem(0).is(Items.ENCHANTED_BOOK),"Writes the stored enchantment component on books");
        } finally {session.close();}
        h.succeed();
    }

    @GameTest(template="hall")
    public static void overEnchantUsesOnlyFullShelves(GameTestHelper h) {
        var l=h.getLevel();
        var registry=l.registryAccess().registryOrThrow(Registries.ENCHANTMENT);
        var sharp=registry.getHolderOrThrow(Enchantments.SHARPNESS);
        var mend=registry.getHolderOrThrow(Enchantments.MENDING);
        h.setBlock(DESK,ArchiveTable.TABLE.get());
        ShelfEntity last=null;
        for(int n=0;n<15;n++){
            var pos=DESK.offset(1+n%5,0,n/5);
            h.setBlock(pos,Scriptorium.SHELF.get());
            last=h.getBlockEntity(pos);
            for(int bay=0;bay<6;bay++)last.mount(bay,n==0&&bay==0?enchanted(new ItemStack(Items.ENCHANTED_BOOK),sharp,5):new ItemStack(Scriptorium.VOLUME.get()));
        }
        var player=h.makeMockPlayer(GameType.CREATIVE);
        player.getInventory().setItem(0,new ItemStack(Items.DIAMOND_SWORD));
        var session=new ArchiveSession(player);
        try {
            session.connect(new LibraryIndex(l,h.absolutePos(DESK)));
            h.assertTrue(session.data.get(ArchiveSession.SHELVES)==15 && session.data.get(ArchiveSession.MAX)==6,"Fifteen six-book shelves unlock VI");
            for(int i=0;i<5;i++)session.control(ArchiveSession.HIGHER);
            int oldTicket=session.data.get(ArchiveSession.TICKET);
            last.unmount(5);
            h.assertTrue(!session.apply(oldTicket) && session.data.get(ArchiveSession.MAX)==5,"Losing the fifteenth shelf invalidates the level VI preview");
            last.mount(5,new ItemStack(Scriptorium.VOLUME.get()));
            session.control(ArchiveSession.HIGHER);
            h.assertTrue(session.apply(session.data.get(ArchiveSession.TICKET)),"Applies level VI after restoring shelf");
            h.assertTrue(ArchiveCollection.limit(sharp.value(),5,0,75)==10 && ArchiveCollection.limit(sharp.value(),5,0,150)==10,"Stops at level X");
            h.assertTrue(ArchiveCollection.limit(mend.value(),1,1,150)==1,"Single-level enchantments stay single-level");
        } finally {session.close();}
        h.succeed();
    }

    @GameTest(template="room")
    public static void archiveRejectsConflictsAndDisconnectedSources(GameTestHelper h) {
        var l=h.getLevel();
        var registry=l.registryAccess().registryOrThrow(Registries.ENCHANTMENT);
        var sharp=registry.getHolderOrThrow(Enchantments.SHARPNESS);
        var smite=registry.getHolderOrThrow(Enchantments.SMITE);
        h.setBlock(DESK,ArchiveTable.TABLE.get());
        h.setBlock(DESK.east(),Scriptorium.SHELF.get());
        ShelfEntity shelf=h.getBlockEntity(DESK.east());
        shelf.mount(0,enchanted(new ItemStack(Items.ENCHANTED_BOOK),sharp,3));
        var p=h.makeMockPlayer(GameType.SURVIVAL);
        p.giveExperiencePoints(10);
        p.getInventory().setItem(1,new ItemStack(NewContent.GNOSIS.get()));
        p.getInventory().setItem(0,enchanted(new ItemStack(Items.IRON_SWORD),smite,1));
        var session=new ArchiveSession(p);
        try {
            session.connect(new LibraryIndex(l,h.absolutePos(DESK)));
            h.assertTrue(session.data.get(ArchiveSession.STATUS)==ArchiveSession.CONFLICT,"Vanilla incompatibility respected");
            p.getInventory().setItem(0,new ItemStack(Items.STICK));
            session.update();
            h.assertTrue(session.data.get(ArchiveSession.STATUS)==ArchiveSession.UNSUITABLE,"Ineligible item rejected");
            p.getInventory().setItem(0,new ItemStack(Items.IRON_SWORD));
            session.update();
            int ticket=session.data.get(ArchiveSession.TICKET);
            shelf.unmount(0);
            h.assertTrue(!session.apply(ticket) && ResourceVolume.playerPoints(p)==10 && !p.getInventory().getItem(1).isEmpty(),"Removing the original costs nothing and grants no enchantment");
        } finally {session.close();}
        h.succeed();
    }

    @GameTest(template="room")
    public static void copiesRegistryEnchantmentToCompatibleArmor(GameTestHelper h) {
        var l=h.getLevel();
        var registry=l.registryAccess().registryOrThrow(Registries.ENCHANTMENT);
        var id=net.neoforged.fml.ModList.get().isLoaded("ars_nouveau") ? "ars_nouveau:mana_boost" : "minecraft:protection";
        var key=net.minecraft.resources.ResourceKey.create(Registries.ENCHANTMENT,net.minecraft.resources.ResourceLocation.parse(id));
        var enchant=registry.getHolderOrThrow(key);
        h.setBlock(DESK,ArchiveTable.TABLE.get());
        h.setBlock(DESK.east(),Scriptorium.SHELF.get());
        ShelfEntity shelf=h.getBlockEntity(DESK.east());
        shelf.mount(0,enchanted(new ItemStack(Items.ENCHANTED_BOOK),enchant,2));
        var p=h.makeMockPlayer(GameType.SURVIVAL);
        p.giveExperiencePoints(160);
        p.getInventory().setItem(0,new ItemStack(Items.IRON_CHESTPLATE));
        p.getInventory().setItem(1,new ItemStack(NewContent.GNOSIS.get()));
        var session=new ArchiveSession(p);
        try {
            session.connect(new LibraryIndex(l,h.absolutePos(DESK)));
            h.assertTrue(session.apply(session.data.get(ArchiveSession.TICKET)), "Copied registry enchantment "+id);
            h.assertTrue(EnchantmentHelper.getEnchantmentsForCrafting(p.getInventory().getItem(0)).getLevel(enchant)==1,
                "Armor retains the original enchantment registry identity");
        } finally {session.close();}
        h.succeed();
    }

    @GameTest(template="room")
    public static void armillaryBanksXpAndReturnsOverflow(GameTestHelper h) {
        h.setBlock(DESK,Armillaries.SMALL.get());
        h.setBlock(DESK.east(),Scriptorium.SHELF.get());
        ShelfEntity shelf=h.getBlockEntity(DESK.east());
        ArmillaryEntity sphere=h.getBlockEntity(DESK);
        var xp=(ResourceVolume)Volumes.at("experience",0);
        var bank=new ItemStack(xp);
        xp.set(bank,xp.capacity()-5);
        shelf.mount(0,bank);
        var p=h.makeMockPlayer(GameType.SURVIVAL);
        sphere.activate(p);
        sphere.fuel=1;
        sphere.bankExperience=true;
        sphere.progress=sphere.interval()-1;
        sphere.advance(p);
        h.assertTrue(xp.amount(bank)==xp.capacity() && ResourceVolume.playerPoints(p)==2,"Five of seven points banked and two credited to owner");
        var copy=new ArmillaryEntity(sphere.getBlockPos(),sphere.getBlockState());
        copy.loadWithComponents(sphere.saveWithoutMetadata(h.getLevel().registryAccess()),h.getLevel().registryAccess());
        h.assertTrue(copy.bankExperience,"Sphere keeps its output destination after reload");
        h.succeed();
    }
}
