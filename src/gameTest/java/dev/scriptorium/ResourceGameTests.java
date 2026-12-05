package dev.scriptorium;
import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.*;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.*;
import java.util.List;
@GameTestHolder("scriptorium") @PrefixGameTestTemplate(false)
public final class ResourceGameTests{
    @GameTest(template="room")public static void fourBindingsAndReset(GameTestHelper h){
        var recipe=new VolumeRecipe(CraftingBookCategory.MISC);ItemStack book=new ItemStack(Volumes.at("item",0));StorageVolume.insert(book,new ItemStack(Items.DIRT,31),31,false);
        var in=CraftingInput.of(3,2,List.of(book,book.copy(),book.copy(),book.copy(),new ItemStack(Items.DIAMOND),new ItemStack(NewContent.GNOSIS.get())));
        var next=recipe.assemble(in,h.getLevel().registryAccess());h.assertTrue(next.is(Volumes.at("item",1))&&StorageVolume.inscription(next).count()==124,"Four bound books merged without loss");
        h.assertTrue(StorageVolume.capacity(next,new ItemStack(Items.DIRT))==2048,"Large volume holds 32 stacks");
        var reset=recipe.assemble(CraftingInput.of(1,1,List.of(next)),h.getLevel().registryAccess());h.assertTrue(reset.is(next.getItem())&&StorageVolume.inscription(reset)==null,"Lone book resets at same tier");h.succeed();
    }
    @GameTest(template="room")public static void fluidAndFeCapabilities(GameTestHelper h){
        var pos=new BlockPos(2,2,2);h.setBlock(pos,Scriptorium.SHELF.get());ShelfEntity shelf=h.getBlockEntity(pos);
        shelf.mount(0,new ItemStack(Volumes.at("fluid",0)));shelf.mount(1,new ItemStack(Volumes.at("energy",2)));
        var tank=h.getLevel().getCapability(Capabilities.FluidHandler.BLOCK,shelf.getBlockPos(),Direction.UP);
        var power=h.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK,shelf.getBlockPos(),Direction.NORTH);
        var water=new FluidStack(Fluids.WATER,1000);h.assertTrue(tank.fill(water,FluidAction.SIMULATE)==1000&&tank.getFluidInTank(0).isEmpty(),"Fluid simulation read only");
        tank.fill(water,FluidAction.EXECUTE);h.assertTrue(tank.fill(new FluidStack(Fluids.LAVA,1000),FluidAction.EXECUTE)==0,"Water binding excludes lava");
        h.assertTrue(tank.drain(1000,FluidAction.EXECUTE).getAmount()==1000&&tank.fill(new FluidStack(Fluids.LAVA,1000),FluidAction.EXECUTE)==0,"Empty tank stays bound");
        h.assertTrue(power.receiveEnergy(50000,false)==50000&&power.extractEnergy(2500,false)==2500&&power.getEnergyStored()==47500,"FE counted");
        var portable=shelf.unmount(1);h.assertTrue(portable.getCapability(Capabilities.EnergyStorage.ITEM).getEnergyStored()==47500,"Portable charge retained");h.succeed();
    }
    @GameTest(template="room")public static void dedicatedCreativeTab(GameTestHelper h){
        var tab=net.minecraft.core.registries.BuiltInRegistries.CREATIVE_MODE_TAB.get(Scriptorium.id("library"));
        var params=new CreativeModeTab.ItemDisplayParameters(h.getLevel().enabledFeatures(),true,h.getLevel().registryAccess());
        tab.buildContents(params);var entries=tab.getDisplayItems();
        h.assertTrue(entries.stream().anyMatch(s->s.is(Scriptorium.LECTERN.get().asItem())),"Lectern is in the Scriptorium creative inventory");
        for(var tiers:Volumes.TYPES.values())for(var v:tiers)h.assertTrue(entries.stream().anyMatch(s->s.is(v.get())),"Missing volume "+v.get());
        h.assertTrue(entries.stream().filter(s->s.is(Scriptorium.VOLUME.get())).count()==1,"Base volume listed once");h.succeed();
    }
    @GameTest(template="room")public static void freshBookSpecialization(GameTestHelper h){
        var blank=new ItemStack(Volumes.at("item",0));
        var parts=List.of(blank,new ItemStack(NewContent.GNOSIS.get()),new ItemStack(Items.BUCKET));
        var recipe=h.getLevel().getRecipeManager().byKey(Scriptorium.id("fluid_volume")).orElseThrow();
        var crafting=(CraftingRecipe)recipe.value();
        h.assertTrue(crafting.matches(CraftingInput.of(3,1,parts),h.getLevel()),"Fresh book can become a tank");
        StorageVolume.insert(blank,new ItemStack(Items.DIAMOND),1,false);
        h.assertTrue(!crafting.matches(CraftingInput.of(3,1,parts),h.getLevel()),"Specialization protects filed diamonds");h.succeed();
    }
    @GameTest(template="room")public static void xpAndInfiniteSources(GameTestHelper h){
        var p=h.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);p.giveExperiencePoints(27);var book=new ItemStack(Volumes.at("experience",0));var xp=(ResourceVolume)book.getItem();
        int initial=ResourceVolume.playerPoints(p);h.assertTrue(xp.xp(book,p,false)&&ResourceVolume.playerPoints(p)+xp.amount(book)==initial,"XP conserved on deposit");
        xp.xp(book,p,true);h.assertTrue(ResourceVolume.playerPoints(p)+xp.amount(book)==initial,"XP conserved on withdrawal");
        var endless=new ItemStack(Volumes.END.get(Items.COBBLESTONE).get());
        for(int i=0;i<3;i++)h.assertTrue(StorageVolume.extract(endless,64,false).getCount()==64,"Infinite cobblestone");
        var lava=new ItemStack(Volumes.END.get(Items.LAVA_BUCKET).get());var handler=lava.getCapability(Capabilities.FluidHandler.ITEM);
        for(int i=0;i<3;i++)h.assertTrue(handler.drain(1000,FluidAction.EXECUTE).getAmount()==1000,"Infinite lava");
        h.succeed();
    }
}
