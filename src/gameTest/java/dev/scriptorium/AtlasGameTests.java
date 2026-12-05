package dev.scriptorium;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.saveddata.maps.MapId;
import net.neoforged.neoforge.gametest.*;
@GameTestHolder("scriptorium") @PrefixGameTestTemplate(false)
public final class AtlasGameTests {
    @GameTest(template="room")public static void externalSpellSlots(GameTestHelper h){if(OptionalVolumes.IRON)CompatChecks.spells(h);h.succeed();}
    @GameTest(template="room")public static void externalChemicalStorage(GameTestHelper h){if(OptionalVolumes.MEK)CompatChecks.chemicals(h);h.succeed();}
    @GameTest(template="room")public static void externalSourceStorage(GameTestHelper h){if(OptionalVolumes.ARS)CompatChecks.source(h);h.succeed();}
    @GameTest(template="room")public static void visitingAndMarking(GameTestHelper h){
        var p=net.neoforged.neoforge.common.util.FakePlayerFactory.getMinecraft(h.getLevel());var a=new ItemStack(Volumes.at("travel",0));p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,a);
        var pos=h.absolutePos(new BlockPos(2,2,2));p.setPos(pos.getX()+.5,pos.getY(),pos.getZ()+.5);
        var menu=new AtlasMenu(4,p.getInventory(),a,null,null,-1);
        h.assertTrue(menu.clickMenuButton(p,2),"Current spot registered");h.assertTrue(!menu.clickMenuButton(p,2),"Duplicate mark ignored");
        var stop=Atlases.tag(a).getList("Stops",10).getCompound(0);
        h.assertTrue(stop.getLong("Pos")==p.blockPosition().asLong()&&stop.getString("Dimension").equals(p.level().dimension().location().toString()),"Only the visited location was marked");h.succeed();
    }
    @GameTest(template="room")public static void sheepColorsAndPayment(GameTestHelper h){
        var player=h.makeMockPlayer(GameType.SURVIVAL);var sheep=h.spawn(EntityType.SHEEP,2,2,2);sheep.setColor(DyeColor.BLUE);
        var book=new ItemStack(Volumes.at("creature",0));AtlasResearch.creature(book,player,sheep,h.getLevel(),false);
        h.assertTrue(!sheep.isRemoved()&&Atlases.tag(book).isEmpty(),"No partial payment or capture");
        player.getInventory().add(new ItemStack(Items.BLUE_WOOL));player.getInventory().add(new ItemStack(Items.MUTTON));
        AtlasResearch.creature(book,player,sheep,h.getLevel(),false);
        h.assertTrue(sheep.isRemoved()&&AtlasResearch.drops(book).containsAll(List.of(Items.BLUE_WOOL,Items.MUTTON))&&!AtlasResearch.drops(book).contains(Items.WHITE_WOOL),"Sheep color and real loot recorded");
        h.assertTrue(player.getInventory().countItem(Items.MUTTON)==0,"Offering consumed");h.succeed();
    }
    @GameTest(template="room")public static void generatedDropsAreSearchable(GameTestHelper h){
        var p=new BlockPos(2,2,2);h.setBlock(p,Scriptorium.SHELF.get());ShelfEntity shelf=h.getBlockEntity(p);
        var seed=new ItemStack(Volumes.at("seed",0));var plant=new BlockPos(3,2,2);h.setBlock(plant,Blocks.WHEAT.defaultBlockState());
        AtlasResearch.plant(seed,h.makeMockPlayer(GameType.SURVIVAL),h.getLevel(),h.absolutePos(plant));
        h.assertTrue(AtlasResearch.drops(seed).containsAll(List.of(Items.WHEAT,Items.WHEAT_SEEDS)),"Mature wheat loot");
        Atlases.edit(seed,t->t.putInt("Elapsed",LibraryConfig.value(LibraryConfig.SEED_RATE)-20));AtlasResearch.tick(seed,h.getLevel());
        shelf.mount(0,seed);var map=new ItemStack(Volumes.at("map",0));shelf.mount(1,map);
        var a=new ItemStack(Items.FILLED_MAP);a.set(DataComponents.MAP_ID,new MapId(101));var b=a.copy();b.set(DataComponents.MAP_ID,new MapId(102));
        try(var idx=new LibraryIndex(h.getLevel(),shelf.getBlockPos())){idx.refresh();h.assertTrue(idx.matching("").size()==1,"Generated item searchable");
            h.assertTrue(idx.file(a)==1&&idx.file(b)==1,"Both map identities stored");idx.refresh();
            h.assertTrue(idx.count(new ItemKey(b))==1&&idx.withdraw(new ItemKey(b),1).get(DataComponents.MAP_ID).id()==102,"Withdraw exact atlas page");}
        h.succeed();
    }
    @GameTest(template="room")public static void transportPreservesEntity(GameTestHelper h){
        var player=h.makeMockPlayer(GameType.SURVIVAL);var mob=h.spawn(EntityType.COW,1,2,1);var id=mob.getUUID();
        var atlas=new ItemStack(Volumes.at("transport",0));AtlasResearch.creature(atlas,player,mob,h.getLevel(),true);
        h.assertTrue(mob.isRemoved()&&Atlases.tag(atlas).contains("Specimen"),"Specimen captured with NBT");
        h.runAfterDelay(2,()->{AtlasResearch.release(atlas,player,h.getLevel(),h.absolutePos(new BlockPos(3,2,3)));
            h.assertTrue(h.getLevel().getEntity(id)!=null&&!Atlases.tag(atlas).contains("Specimen"),"Release restored a single original UUID");h.succeed();});
    }
    @GameTest(template="room")public static void wirelessBindingAndMeter(GameTestHelper h){
        var bag=new ItemStack(NewContent.BAGS.get(3).get());var comp=net.minecraft.world.item.component.ItemContainerContents.fromItems(List.of(new ItemStack(Items.DIAMOND,13)));bag.set(DataComponents.CONTAINER,comp);
        var wither=new ItemStack(Volumes.at("creature",0));var warden=wither.copy();
        AtlasResearch.record(wither,"minecraft:wither","Wither",List.of(Items.NETHER_STAR));AtlasResearch.record(warden,"minecraft:warden","Warden",List.of(Items.SCULK_CATALYST));
        var upgraded=new WirelessBinding(CraftingBookCategory.MISC).result(CraftingInput.of(2,2,List.of(bag,wither,warden,new ItemStack(Items.NETHERITE_INGOT))));
        h.assertTrue(Wireless.enabled(upgraded)&&upgraded.get(DataComponents.CONTAINER).getStackInSlot(0).getCount()==13,"Backpack survives wireless binding");
        var player=h.makeMockPlayer(GameType.SURVIVAL);player.giveExperiencePoints(1);int n=Wireless.affordable(upgraded,player,64);
        h.assertTrue(n==50,"One XP point pays for 50 items at default settings");Wireless.charge(upgraded,player,1);h.assertTrue(Wireless.affordable(upgraded,player,64)==49,"49 fractional prepaid items remain");h.succeed();
    }
}
