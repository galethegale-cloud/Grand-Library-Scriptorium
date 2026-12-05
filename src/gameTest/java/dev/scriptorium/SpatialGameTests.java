package dev.scriptorium;

import java.util.UUID;
import java.nio.file.*;
import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder("scriptorium") @PrefixGameTestTemplate(false)
public final class SpatialGameTests{
    private static InteractionResult use(SpatialAtlas atlas,Player p,BlockPos pos){
        return atlas.onItemUseFirst(p.getMainHandItem(),new UseOnContext(p,InteractionHand.MAIN_HAND,
            new BlockHitResult(pos.getCenter(),Direction.UP,pos,false)));
    }
    @GameTest(template="room") public static void atlasLecternRoundTripAndCopiedClaim(GameTestHelper h)throws Exception{
        var l=h.getLevel();var desk=h.absolutePos(new BlockPos(1,2,1));var chest=desk.east(2);var base=chest.south(3).below();var target=base.above();
        l.setBlockAndUpdate(desk,SpatialChapter.DESK.get().defaultBlockState());l.setBlockAndUpdate(chest,Blocks.BARREL.defaultBlockState());
        ((BarrelBlockEntity)l.getBlockEntity(chest)).setItem(4,new ItemStack(Items.EMERALD,19));l.setBlockAndUpdate(base,Blocks.STONE.defaultBlockState());
        var p=h.makeMockPlayer(GameType.SURVIVAL);p.setPos(desk.getCenter());var book=SpatialChapter.LESSER.get();
        p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(book));
        use(book,p,desk);use(book,p,chest);use(book,p,chest);use(book,p,desk);
        var stack=p.getMainHandItem();h.assertTrue(l.getBlockState(chest).isAir()&&Atlases.tag(stack).hasUUID("Region"),"Captured using normal atlas interactions");
        var id=Atlases.tag(stack).getUUID("Region");h.assertTrue(Files.isRegularFile(SpatialLedger.path(l,id,"stored")),"World snapshot committed");
        var copy=stack.copy();var other=h.makeMockPlayer(GameType.SURVIVAL);other.setItemInHand(InteractionHand.MAIN_HAND,copy.copy());
        h.assertTrue(use(book,other,base)==InteractionResult.FAIL,"A different player cannot use a copied volume");
        use(book,p,base);use(book,p,desk);h.assertTrue(l.getBlockEntity(target) instanceof BarrelBlockEntity b&&b.getItem(4).getCount()==19,"Restored physical barrel inventory exactly once");
        p.setItemInHand(InteractionHand.MAIN_HAND,copy);use(book,p,base.west());use(book,p,desk);
        h.assertTrue(!SpatialLedger.exists(l,id)&&l.getBlockState(target.west()).isAir()&&!Atlases.tag(copy).hasUUID("Region"),"Copied and spent claim cannot restore again");
        h.assertTrue(l.getEntitiesOfClass(ItemEntity.class,new AABB(chest).inflate(1)).isEmpty(),"Capture does not eject container contents");h.succeed();
    }
    @GameTest(template="room") public static void spatialOccupiedDestinationAndPartialFurniture(GameTestHelper h)throws Exception{
        var l=h.getLevel();var p=h.makeMockPlayer(GameType.SURVIVAL);var base=h.absolutePos(new BlockPos(2,2,2));var dest=base.south(3);
        var id=UUID.randomUUID();l.setBlockAndUpdate(base,Blocks.GOLD_BLOCK.defaultBlockState());l.setBlockAndUpdate(base.east(2),Blocks.IRON_BLOCK.defaultBlockState());
        var r=SpatialRegion.collect(l,p,base,base.east(2),null,3);SpatialLedger.capture(l,id,r);
        l.setBlockAndUpdate(dest.east(),Blocks.GLASS.defaultBlockState());boolean refused=false;
        try{SpatialLedger.restore(l,p,id,dest,null,3);}catch(SpatialRegion.Problem problem){refused=problem.key.equals("occupied");}
        h.assertTrue(refused&&SpatialLedger.exists(l,id)&&l.getBlockState(dest).isAir()&&l.getBlockState(dest.east()).is(Blocks.GLASS),"Occupied air gap leaves claim and world untouched");
        l.removeBlock(dest.east(),false);SpatialLedger.restore(l,p,id,dest,null,3);
        h.assertTrue(l.getBlockState(dest).is(Blocks.GOLD_BLOCK)&&l.getBlockState(dest.east(2)).is(Blocks.IRON_BLOCK),"Claim can be retried once destination is clear");
        l.setBlockAndUpdate(base,Blocks.BEDROCK.defaultBlockState());
        try{SpatialRegion.collect(l,p,base,base,null,31);h.fail("Cannot store bedrock");}catch(SpatialRegion.Problem expected){h.assertTrue(expected.key.equals("fixed"),"Immutable block rejected");}
        h.assertTrue(SpatialRegion.fits(base,base.offset(30,30,30),31)&&!SpatialRegion.fits(base,base.east(31),31)&&!SpatialRegion.fits(base,base.east(3),3),"Inclusive per-tier size limits");h.succeed();
    }
    @GameTest(template="room") public static void spatialJournalReplaysPartialTransfers(GameTestHelper h)throws Exception{
        var l=h.getLevel();var p=h.makeMockPlayer(GameType.SURVIVAL);var start=h.absolutePos(new BlockPos(2,2,2));var dest=start.south(3);
        l.setBlockAndUpdate(start,Blocks.IRON_BLOCK.defaultBlockState());l.setBlockAndUpdate(start.east(),Blocks.BARREL.defaultBlockState());
        ((BarrelBlockEntity)l.getBlockEntity(start.east())).setItem(2,new ItemStack(Items.BOOK,13));
        var r=SpatialRegion.collect(l,p,start,start.east(),null,3);var id=UUID.randomUUID();SpatialLedger.write(SpatialLedger.path(l,id,"capture"),r.save());
        l.removeBlock(start,false);SpatialLedger.recover(l.getServer(),id,false);
        h.assertTrue(l.getBlockState(start.east()).isAir()&&Files.exists(SpatialLedger.path(l,id,"stored")),"Interrupted capture finishes before publishing its claim");
        SpatialLedger.write(SpatialLedger.path(l,id,"destination"),BranchData.point(Connections.point(l,dest)));
        Files.move(SpatialLedger.path(l,id,"stored"),SpatialLedger.path(l,id,"restore"),StandardCopyOption.ATOMIC_MOVE);
        l.setBlockAndUpdate(dest,Blocks.IRON_BLOCK.defaultBlockState());l.setBlockAndUpdate(dest.east(),Blocks.BARREL.defaultBlockState());SpatialLedger.recover(l.getServer(),id,true);
        h.assertTrue(l.getBlockEntity(dest.east()) instanceof BarrelBlockEntity b&&b.getItem(2).getCount()==13&&!SpatialLedger.exists(l,id),"Journal restores remaining block and retires the claim");
        h.succeed();
    }
    @GameTest(template="room") public static void spatialLibraryVolumesAndInternalLinksMove(GameTestHelper h)throws Exception{
        var l=h.getLevel();var p=h.makeMockPlayer(GameType.SURVIVAL);var start=h.absolutePos(new BlockPos(2,2,2));var dest=start.south(3);
        l.setBlockAndUpdate(start,Scriptorium.SHELF.get().defaultBlockState());l.setBlockAndUpdate(start.east(2),Scriptorium.LECTERN.get().defaultBlockState());
        var shelf=(ShelfEntity)l.getBlockEntity(start);shelf.mount(0,new ItemStack(Scriptorium.VOLUME.get()));shelf.insert(0,new ItemStack(Items.DIAMOND,5),5,false);
        LibraryLinks.get(l).toggle(l,start.east(2),start);
        try{SpatialRegion.collect(l,p,start,start,null,3);h.fail("Cross-boundary link should block capture");}catch(SpatialRegion.Problem expected){h.assertTrue(expected.key.equals("link"),"External links protected");}
        var r=SpatialRegion.collect(l,p,start,start.east(2),null,3);var id=UUID.randomUUID();SpatialLedger.capture(l,id,r);SpatialLedger.restore(l,p,id,dest,null,3);
        h.assertTrue(LibraryLinks.get(l).neighbors(dest.east(2)).contains(dest)&&LibraryLinks.get(l).neighbors(start).isEmpty(),"Internal Bookmarker thread moves to the new endpoints");
        try(var lib=new LibraryIndex(l,dest.east(2))){lib.refresh();h.assertTrue(lib.shelfCount()==1&&lib.count(new ItemKey(new ItemStack(Items.DIAMOND)))==5,"Restored shelf and mounted volume contain five diamonds");}
        h.succeed();
    }
    @GameTest(template="room") public static void spatialAtlasProtectsFormedArmillaryAndItsFrame(GameTestHelper h)throws Exception{
        var l=h.getLevel();var p=h.makeMockPlayer(GameType.SURVIVAL);var centre=h.absolutePos(new BlockPos(3,3,3));
        var part=ArmillarySite.PARTS.getFirst();var frame=centre.offset(part.offset());var site=ArmillarySite.get(l);
        l.setBlockAndUpdate(centre,Armillaries.LARGE.get().defaultBlockState());l.setBlockAndUpdate(frame,part.block().defaultBlockState());
        var arm=(ArmillaryEntity)l.getBlockEntity(centre);arm.owner=p.getUUID();arm.formed=true;arm.buffer=137;site.add(centre);
        try{
            for(var at:java.util.List.of(centre,frame)){
                try{SpatialRegion.collect(l,p,at,at,null,3);h.fail("A formed Armillary and its frame must stay assembled");}
                catch(SpatialRegion.Problem expected){h.assertTrue(expected.key.equals("fixed"),"Formed Armillary is fixed");}
            }
            h.assertTrue(arm.buffer==137&&site.containsFrame(frame)&&l.getEntitiesOfClass(net.minecraft.world.entity.ExperienceOrb.class,new AABB(centre).inflate(2)).isEmpty(),"Rejected captures conserve the buffer and do not spill experience");
        }finally{site.remove(centre);arm.formed=false;arm.buffer=0;}
        var portable=SpatialRegion.collect(l,p,centre,centre,null,3);h.assertTrue(portable.count==1,"A disassembled, uncharged controller is portable");h.succeed();
    }
}
