package dev.scriptorium;

import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder("scriptorium") @PrefixGameTestTemplate(false)
public final class ArmillaryGameTests{
    static ArmillaryEntity frame(ServerLevel l,BlockPos p){
        for(var part:BlockPos.betweenClosed(p.offset(-2,-2,-2),p.offset(2,2,2)))l.setBlockAndUpdate(part,Blocks.AIR.defaultBlockState());
        l.setBlockAndUpdate(p,Armillaries.LARGE.get().defaultBlockState());
        for(var part:ArmillarySite.PARTS)l.setBlockAndUpdate(p.offset(part.offset()),part.block().defaultBlockState());
        return (ArmillaryEntity)l.getBlockEntity(p);
    }
    static BlockPos centre(GameTestHelper h){return h.absolutePos(new BlockPos(3,5,3));}
    static Player operator(GameTestHelper h,BlockPos p){var who=h.makeMockPlayer(GameType.SURVIVAL);who.setPos(p.getCenter());return who;}
    @GameTest(template="room") public static void poweredArmillaryStillConsumesFuel(GameTestHelper h){
        var p=operator(h,centre(h));var a=new BlockPos(2,2,2);h.setBlock(a,Armillaries.SMALL.get());ArmillaryEntity e=h.getBlockEntity(a);
        e.activate(p);e.progress=e.interval()-1;e.advance(p);h.assertTrue(p.experienceLevel==0,"Unfueled rudimentary sphere pauses");
        e.fuel=1;e.advance(h.makeMockPlayer(GameType.SURVIVAL));h.assertTrue(e.fuel==1,"Attunement stays personal");e.advance(p);
        h.assertTrue(p.experienceLevel==1&&e.fuel==0,"One remaining tick completes the payout");
        var copy=new ArmillaryEntity(e.getBlockPos(),e.getBlockState());copy.loadWithComponents(e.saveWithoutMetadata(h.getLevel().registryAccess()),h.getLevel().registryAccess());h.assertTrue(p.getUUID().equals(copy.owner),"Owner persists");h.succeed();
    }
    @GameTest(template="room") public static void siderealMigrationAndHollowBlueprint(GameTestHelper h){
        var l=h.getLevel();var p=centre(h);var who=operator(h,p);l.setBlockAndUpdate(p,Armillaries.LARGE.get().defaultBlockState());
        var a=(ArmillaryEntity)l.getBlockEntity(p);var legacy=new CompoundTag();legacy.putUUID("Owner",who.getUUID());legacy.putInt("Progress",11999);legacy.putBoolean("BankExperience",true);
        a.loadWithComponents(legacy,l.registryAccess());
        h.assertTrue(a.owner.equals(who.getUUID())&&!a.formed&&a.buffer==0,"An existing large sphere becomes the unformed controller at the same position");
        h.assertTrue(!a.form(l,who)&&a.previewUntil>l.getGameTime(),"Incomplete structure projects missing blocks");
        h.assertTrue(ArmillarySite.PARTS.size()==44&&ArmillarySite.PARTS.stream().filter(ArmillarySite.Part::corner).count()==8,"Only cubical edge members required");
        a=frame(l,p);l.setBlockAndUpdate(p.above(),Blocks.STONE.defaultBlockState());h.assertTrue(!a.form(l,who),"An obstructed interior refuses formation");
        l.removeBlock(p.above(),false);h.assertTrue(a.form(l,who),"Aligned 5x5x5 forms");
        var axis=l.getBlockState(p.offset(0,2,2)).getValue(RotatedPillarBlock.AXIS);h.assertTrue(axis==Direction.Axis.X,"Beam follows edge");
        a.disassemble(l);h.succeed();
    }
    @GameTest(template="room") public static void siderealProductionRulesAndWholeSky(GameTestHelper h){
        var l=h.getLevel();var p=centre(h).above(20);
        double max=ArmillarySite.perSecond(Level.OVERWORLD,true,true,true,false,80);
        h.assertTrue(Math.abs(max-Math.pow(2,14.5))<.001,"All Overworld exponents stack");
        h.assertTrue(ArmillarySite.perSecond(Level.NETHER,true,true,true,true,0)==.5,"Nether halves the base rate and ignores all environmental bonuses");
        h.assertTrue(ArmillarySite.perSecond(Level.END,true,true,true,true,30)==2*max,"End Highlands, whole sky and height 30 stack");
        h.assertTrue(ArmillarySite.perSecond(Level.END,false,true,true,false,31)==2&&ArmillarySite.perSecond(Level.END,false,false,false,false,0)==2048,"Void boundary inclusive with independent dimension base");
        l.setBlockAndUpdate(p.offset(-2,3,-2),Blocks.GLASS.defaultBlockState());h.assertTrue(ArmillarySite.openSky(l,p),"Glass over the frame permits sky bonus");
        l.setBlockAndUpdate(p.offset(2,4,2),Blocks.STONE.defaultBlockState());h.assertTrue(!ArmillarySite.openSky(l,p),"An opaque block on one outer column denies sky bonus");
        l.removeBlock(p.offset(-2,3,-2),false);l.removeBlock(p.offset(2,4,2),false);h.succeed();
    }
    @GameTest(template="room") public static void siderealFilesAndWithdrawsXpOnce(GameTestHelper h){
        var l=h.getLevel();var p=centre(h);var who=operator(h,p);var a=frame(l,p);h.assertTrue(a.form(l,who),"Machine formed");
        a.harvest(l,.5);a.harvest(l,.5);h.assertTrue(a.buffer==1&&a.fraction==0,"Fractional XP survives successive seconds");
        a.harvest(l,1000000);a.harvest(l,1);h.assertTrue(a.buffer==30970,"Unconnected machine stops at exact level 100 point total");
        var desk=p.offset(3,0,0);l.setBlockAndUpdate(desk,Scriptorium.LECTERN.get().defaultBlockState());l.setBlockAndUpdate(desk.north(),Scriptorium.SHELF.get().defaultBlockState());
        var shelf=(ShelfEntity)l.getBlockEntity(desk.north());var v=(ResourceVolume)Volumes.at("experience",0);var book=new ItemStack(v);v.set(book,v.capacity()-7);shelf.mount(0,book);
        LibraryLinks.get(l).toggle(l,desk,p);a.harvest(l,0);
        h.assertTrue(v.amount(shelf.book(0))==v.capacity()&&a.buffer==30963,"Linked storage consumes seven buffered points exactly");
        var menu=new ArmillaryMenu(7,who.getInventory(),a);h.assertTrue(menu.clickMenuButton(who,5)&&ResourceVolume.playerPoints(who)==100&&a.buffer==30863,"Selectable raw XP delivered to interacting player");
        a.harvest(l,.5);var copy=new ArmillaryEntity(p,a.getBlockState());copy.loadWithComponents(a.saveWithoutMetadata(l.registryAccess()),l.registryAccess());
        h.assertTrue(copy.formed&&copy.buffer==30863&&copy.fraction==.5,"Controller saves contents and fractional carry");
        var corner=p.offset(2,2,2);l.setBlockAndUpdate(corner.above(),Blocks.REDSTONE_BLOCK.defaultBlockState());a.pulse(l);h.assertTrue(a.lastRate==0&&a.buffer==30863,"Powered corner pauses generation");
        h.assertTrue(menu.clickMenuButton(who,2)&&a.tickingArea,"Optional chunk tickets enabled through menu");
        a.withdraw(who,30862);l.removeBlock(corner,false);
        h.assertTrue(!a.formed&&!a.tickingArea&&a.buffer==0,"Opening frame releases tickets, charge and ownership of frame");
        int released=l.getEntitiesOfClass(ExperienceOrb.class,new AABB(p).inflate(1)).stream().mapToInt(ExperienceOrb::getValue).sum();
        a.disassemble(l);h.assertTrue(released==1&&l.getEntitiesOfClass(ExperienceOrb.class,new AABB(p).inflate(1)).size()==1,"Buffered XP released once");
        l.removeBlock(corner.above(),false);h.succeed();
    }
}
