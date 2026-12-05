package dev.scriptorium;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder("scriptorium") @PrefixGameTestTemplate(false)
public final class WordGameTests {
    record Fixture(ServerLevel world,BlockPos pos,BlockPos front,ShelfEntity shelf,Player player,WordDesk desk){
        long count(Item item){
            try(var lib=new LibraryIndex(world,pos).as(player)){lib.refresh();return lib.count(new ItemKey(new ItemStack(item)));}
        }
        void file(ItemStack item){try(var lib=new LibraryIndex(world,pos).as(player)){if(lib.file(item)!=item.getCount())throw new AssertionError("Fixture could not file "+item);}}
    }
    static Fixture setup(GameTestHelper h,WordLectern block){
        var l=h.getLevel();var pos=h.absolutePos(new BlockPos(3,3,3));var front=pos.north();
        l.setBlockAndUpdate(pos,block.defaultBlockState());
        l.removeBlock(front,false);l.removeBlock(front.above(),false);
        var shelf=ConnectedGameTests.shelf(l,pos.south());
        var player=h.makeMockPlayer(GameType.SURVIVAL);player.setPos(pos.getCenter());
        var desk=(WordDesk)l.getBlockEntity(pos);desk.owner=player.getUUID();desk.setChanged();
        return new Fixture(l,pos,front,shelf,player,desk);
    }
    @GameTest(template="room") public static void manifestationWritesActualBlockAndDropsNormalItems(GameTestHelper h){
        var f=setup(h,WordsOfCreation.MANIFESTATION.get());var desk=f.desk();
        f.file(new ItemStack(Items.OAK_PLANKS,3));desk.sample=new ItemStack(Items.OAK_PLANKS);
        h.assertTrue(desk.perform(f.player())&&f.world().getBlockState(f.front()).is(Blocks.OAK_PLANKS)&&f.count(Items.OAK_PLANKS)==2,"One normal placement and one debit");
        h.assertTrue(!desk.perform(f.player())&&f.count(Items.OAK_PLANKS)==2,"Occupied square consumes nothing");
        f.world().removeBlock(f.front(),false);desk.sample=new ItemStack(Items.PAPER);f.file(new ItemStack(Items.PAPER,2));
        h.assertTrue(desk.perform(f.player())&&f.count(Items.PAPER)==1&&f.world().getEntitiesOfClass(ItemEntity.class,new AABB(f.front()),e->e.getItem().is(Items.PAPER)).size()==1,"Exactly one real loose item");
        h.succeed();
    }
    @GameTest(template="room") public static void manifestationUsesOneFullSourceAndCharter(GameTestHelper h){
        var f=setup(h,WordsOfCreation.MANIFESTATION.get());var volume=new ItemStack(Volumes.TYPES.get("fluid").getFirst().get());f.shelf().mount(4,volume);
        var tank=new VolumeTank(f.shelf().book(4),f.shelf()::contentsChanged);f.desk().sample=new ItemStack(Items.WATER_BUCKET);
        tank.fill(new FluidStack(Fluids.WATER,999),FluidAction.EXECUTE);
        h.assertTrue(!f.desk().perform(null)&&tank.getFluidInTank(0).getAmount()==999&&f.world().isEmptyBlock(f.front()),"Partial buckets stay in storage");
        tank.fill(new FluidStack(Fluids.WATER,101),FluidAction.EXECUTE);
        var charter=ConnectedGameTests.node(f.world(),f.pos().west(),Connections.CHARTER.get());charter.claim(f.player());charter.automationRights=0;charter.change(true);
        h.assertTrue(!f.desk().perform(null)&&tank.getFluidInTank(0).getAmount()==1100,"Pulse denied by Charter consumes no fluid");
        h.assertTrue(f.desk().perform(f.player())&&f.world().getFluidState(f.front()).isSource()&&tank.getFluidInTank(0).getAmount()==100,"Authorised manual operation transfers exactly one bucket");
        h.succeed();
    }
    @GameTest(template="room") public static void dissolutionUsesToolAndIgnoresExistingItems(GameTestHelper h){
        var f=setup(h,WordsOfCreation.DISSOLUTION.get());var d=f.desk();f.world().setBlockAndUpdate(f.front(),Blocks.STONE.defaultBlockState());
        var old=new ItemEntity(f.world(),f.front().getX()+.5,f.front().getY()+.3,f.front().getZ()+.5,new ItemStack(Items.EMERALD));
        f.world().addFreshEntity(old);
        h.assertTrue(!d.perform(f.player())&&!f.world().isEmptyBlock(f.front()),"Stone requires a mining tool");
        d.tool=new ItemStack(Items.IRON_PICKAXE);d.sample=new ItemStack(Items.OAK_PLANKS);
        h.assertTrue(!d.perform(f.player())&&d.tool.getDamageValue()==0,"Sample protects unmatched blocks");
        d.sample=ItemStack.EMPTY;h.assertTrue(d.perform(f.player()),"Mine stone using installed tool");
        h.assertTrue(f.count(Items.COBBLESTONE)==1&&d.tool.getDamageValue()==1&&!old.isRemoved()&&f.count(Items.EMERALD)==0,"Actual loot and durability; unrelated item left alone");
        var saved=d.saveWithFullMetadata(f.world().registryAccess());d.loadWithComponents(saved,f.world().registryAccess());
        h.assertTrue(d.owner.equals(f.player().getUUID())&&d.tool.getDamageValue()==1,"Tool and owner survive reload");h.succeed();
    }
    @GameTest(template="room") public static void dissolutionRetainsOverflowAcrossSave(GameTestHelper h){
        var f=setup(h,WordsOfCreation.DISSOLUTION.get());for(int i=0;i<6;i++)f.shelf().unmount(i);
        f.world().setBlockAndUpdate(f.front(),Blocks.DIRT.defaultBlockState());
        h.assertTrue(f.desk().perform(f.player())&&f.desk().pending.size()==1,"Unfiled drop safely retained");
        var tag=f.desk().saveWithFullMetadata(f.world().registryAccess());f.desk().loadWithComponents(tag,f.world().registryAccess());f.world().setBlockAndUpdate(f.front(),Blocks.DIRT.defaultBlockState());
        h.assertTrue(!f.desk().perform(null)&&f.world().getBlockState(f.front()).is(Blocks.DIRT),"Retained drops stop further mining");
        f.shelf().mount(0,new ItemStack(Scriptorium.VOLUME.get()));h.assertTrue(f.desk().perform(null)&&f.count(Items.DIRT)==1&&f.desk().pending.isEmpty(),"Recovery files exactly one");
        h.succeed();
    }
    @GameTest(template="room") public static void creatureLecternsUseRealTransportingAtlas(GameTestHelper h){
        var f=setup(h,WordsOfCreation.BINDING.get());f.shelf().mount(5,new ItemStack(Volumes.TYPES.get("transport").getFirst().get()));
        var patron=UUID.randomUUID();
        var scribe=Arcana.SCRIBE.get().create(f.world());scribe.owner=patron;
        var librarian=LibrarianChapter.LIBRARIAN.get().create(f.world());librarian.custodian=patron;
        h.assertTrue(!AtlasResearch.mayRecord(scribe,f.player())&&!AtlasResearch.mayRecord(librarian,f.player()),"Another patron's familiars are protected");
        scribe.owner=f.player().getUUID();librarian.custodian=f.player().getUUID();
        h.assertTrue(AtlasResearch.mayRecord(scribe,f.player())&&AtlasResearch.mayRecord(librarian,f.player()),"Patron can transport their own familiars");
        var pig=EntityType.PIG.create(f.world());pig.setNoAi(true);pig.setPos(f.front().getX()+.5,f.front().getY(),f.front().getZ()+.5);pig.setCustomName(Component.literal("Index Pig"));f.world().addFreshEntity(pig);var id=pig.getUUID();
        f.desk().species="minecraft:cow";h.assertTrue(!f.desk().perform(f.player())&&!pig.isRemoved(),"Wrong species stays in world");
        f.desk().species="minecraft:pig";h.assertTrue(f.desk().perform(f.player())&&pig.isRemoved(),"Bound selected creature");
        var atlas=f.shelf().book(5);h.assertTrue(Atlases.tag(atlas).getCompound("Specimen").getUUID("UUID").equals(id),"Original UUID serialized on the shelf");
        var station=f.pos().east();f.world().setBlockAndUpdate(station,WordsOfCreation.SUMMONING.get().defaultBlockState());
        var summon=(WordDesk)f.world().getBlockEntity(station);summon.owner=f.player().getUUID();
        h.runAfterDelay(2,()->{
            h.assertTrue(summon.perform(f.player())&&!Atlases.tag(atlas).contains("Specimen"),"Clear shelf atlas after successful spawn");
            var released=f.world().getEntity(id);h.assertTrue(released!=null&&released.getName().getString().equals("Index Pig"),"Original entity identity and name restored");
            h.assertTrue(!summon.perform(null),"Second pulse cannot duplicate a creature");h.succeed();
        });
    }
    @GameTest(template="room") public static void heldSignalRunsOnlyOnRisingEdge(GameTestHelper h){
        var f=setup(h,WordsOfCreation.MANIFESTATION.get());f.file(new ItemStack(Items.OAK_PLANKS,3));f.desk().sample=new ItemStack(Items.OAK_PLANKS);
        f.world().setBlockAndUpdate(f.pos().east(),Blocks.REDSTONE_BLOCK.defaultBlockState());
        h.runAtTickTime(6,()->{h.assertTrue(f.count(Items.OAK_PLANKS)==2&&f.world().getBlockState(f.front()).is(Blocks.OAK_PLANKS),"First pulse writes once");f.world().removeBlock(f.front(),false);});
        h.runAtTickTime(12,()->{h.assertTrue(f.world().isEmptyBlock(f.front())&&f.count(Items.OAK_PLANKS)==2,"Holding signal does not repeatedly spend stock");f.world().removeBlock(f.pos().east(),false);f.world().setBlockAndUpdate(f.pos().east(),Blocks.REDSTONE_BLOCK.defaultBlockState());});
        h.runAtTickTime(18,()->{h.assertTrue(f.count(Items.OAK_PLANKS)==1&&f.world().getBlockState(f.front()).is(Blocks.OAK_PLANKS),"Second pulse writes once");h.succeed();});
    }
}
