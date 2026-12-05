package dev.scriptorium;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.*;
import net.minecraft.resources.*;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder("scriptorium")
@PrefixGameTestTemplate(false)
public class UniversalArchiveGameTests {
    static final BlockPos ORIGIN=new BlockPos(3,3,3);
    @GameTest(template="hall")
    public static void growingTimberUsesActualBiomeFeaturesAndDarkOakFallback(GameTestHelper h){
        var reg=h.getLevel().registryAccess().registryOrThrow(Registries.BIOME);var pos=h.absolutePos(ORIGIN);
        for(int seed=0;seed<4;seed++){
            var roll=RandomSource.create(seed);
            h.assertTrue(TreePalette.choose(reg.getHolderOrThrow(Biomes.BIRCH_FOREST),pos,roll).boards()==Blocks.BIRCH_PLANKS,"Birch forest supplies birch");
            h.assertTrue(TreePalette.choose(net.minecraft.world.level.biome.BiomeGenerationSettings.EMPTY,pos,roll).equals(TreePalette.DARK),"Biome with no tree features uses dark oak");
            if(!net.neoforged.fml.ModList.get().isLoaded("ars_nouveau"))h.assertTrue(TreePalette.choose(reg.getHolderOrThrow(Biomes.DESERT),pos,roll).equals(TreePalette.DARK),"Vanilla desert uses the treeless fallback");
        }
        var archwood=ResourceKey.create(Registries.BIOME,ResourceLocation.parse("ars_nouveau:archwood_forest"));
        if(net.neoforged.fml.ModList.get().isLoaded("ars_nouveau")){
            var b=reg.getHolderOrThrow(archwood);
            var chosen=TreePalette.choose(b,pos,RandomSource.create(11));
            h.assertTrue(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(chosen.boards()).toString().equals("ars_nouveau:archwood_planks"),"Ars forest selects its own wood: "+net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(chosen.boards()));
        }h.succeed();
    }
    @GameTest(template="hall")
    public static void generatedTreeHasLivingGuardiansAndRealShelvedLoot(GameTestHelper h){
        var l=h.getLevel();var base=h.absolutePos(ORIGIN).atY(235);var random=RandomSource.create(81);
        var trees=l.registryAccess().registryOrThrow(Registries.STRUCTURE);h.assertTrue(trees.containsKey(Scriptorium.id("lost_library_tree")),"Structure registered for placement and location");
        var sets=l.registryAccess().registryOrThrow(Registries.STRUCTURE_SET);h.assertTrue(sets.containsKey(Scriptorium.id("lost_libraries")),"Natural placement set loaded");
        var piece=new LostTreePiece(base,new TreePalette(Blocks.BIRCH_LOG,Blocks.BIRCH_PLANKS,Blocks.BIRCH_LEAVES),87);
        var b=piece.getBoundingBox();for(var c:ChunkPos.rangeClosed(new ChunkPos(b.minX()>>4,b.minZ()>>4),new ChunkPos(b.maxX()>>4,b.maxZ()>>4)).toList()){
            l.getChunk(c.x,c.z);
            piece.postProcess(l,l.structureManager(),l.getChunkSource().getGenerator(),random,new BoundingBox(c.getMinBlockX(),l.getMinBuildHeight(),c.getMinBlockZ(),c.getMaxBlockX(),l.getMaxBuildHeight()-1,c.getMaxBlockZ()),c,base);
        }
        h.assertTrue(l.getBlockState(base).is(Blocks.BIRCH_PLANKS)&&l.getBlockState(base.offset(0,1,0)).isAir()&&l.getBlockState(base.offset(-5,4,0)).is(Blocks.BIRCH_LOG),"Tree has hollow reading room, timber floor and living trunk");
        var shelf=(ShelfEntity)l.getBlockEntity(base.offset(-3,1,1));h.assertTrue(shelf!=null&&StorageVolume.inscription(shelf.book(0)).count()>0,"Real leftovers stored inside a removable volume");
        var guardians=l.getEntitiesOfClass(ArchiveGuardian.class,new net.minecraft.world.phys.AABB(base).inflate(10));
        h.assertTrue(guardians.size()==2&&guardians.stream().allMatch(e->e instanceof Enemy&&e.hasRestriction()),"Exactly two hostile guardians");
        var state=piece.createTag(net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext.fromLevel(l));var loaded=new LostTreePiece(state);
        h.assertTrue(loaded.wood.equals(piece.wood)&&loaded.keeperSpawned&&loaded.wormSpawned&&loaded.seed==piece.seed,"Restored structure preserves wood and spawn flags");h.succeed();
    }
    @GameTest(template="hall")
    public static void allFramePiecesHideAndRevealThroughController(GameTestHelper h){
        var l=h.getLevel();var p=h.makeMockPlayer(GameType.CREATIVE);var c=h.absolutePos(ORIGIN).above(18);l.setBlockAndUpdate(c,Armillaries.LARGE.get().defaultBlockState());
        for(var part:ArmillarySite.PARTS)l.setBlockAndUpdate(c.offset(part.offset()),part.block().defaultBlockState());
        var a=(ArmillaryEntity)l.getBlockEntity(c);h.assertTrue(a.form(l,p),"Real multiblock forms");
        for(var part:ArmillarySite.PARTS){var state=l.getBlockState(c.offset(part.offset()));h.assertTrue(state.getRenderShape()==RenderShape.INVISIBLE&&!state.getCollisionShape(l,c.offset(part.offset())).isEmpty(),"Hidden frame remains physically intact");}
        var first=c.offset(ArmillarySite.PARTS.getFirst().offset());l.removeBlock(first,false);
        h.assertTrue(!a.formed,"Broken keystone exposes repair site");
        for(var part:ArmillarySite.PARTS){var pos=c.offset(part.offset());if(!pos.equals(first))h.assertTrue(l.getBlockState(pos).getRenderShape()==RenderShape.MODEL,"All surviving parts visible");}
        h.assertTrue(new ItemStack(NewContent.GNOSIS.get()).hasFoil(),"Gnosis has a live enchantment glint");h.succeed();
    }

    @GameTest(template="hall")
    public static void mostCommonTreeWinsAndEqualFamiliesShareSeededChoice(GameTestHelper h){
        var configured=h.getLevel().registryAccess().registryOrThrow(Registries.CONFIGURED_FEATURE);
        var oak=configured.getHolderOrThrow(net.minecraft.data.worldgen.features.TreeFeatures.OAK);
        var birch=configured.getHolderOrThrow(net.minecraft.data.worldgen.features.TreeFeatures.BIRCH);
        var few=net.minecraft.world.level.levelgen.placement.CountPlacement.of(1);
        var many=net.minecraft.world.level.levelgen.placement.CountPlacement.of(4);
        var pos=h.absolutePos(ORIGIN);var rng=RandomSource.create(12987);
        var oakOnce=Holder.direct(new net.minecraft.world.level.levelgen.placement.PlacedFeature(oak,List.of(few)));
        var birchOnce=Holder.direct(new net.minecraft.world.level.levelgen.placement.PlacedFeature(birch,List.of(few)));
        var birchFour=Holder.direct(new net.minecraft.world.level.levelgen.placement.PlacedFeature(birch,List.of(many)));
        var majority=new net.minecraft.world.level.biome.BiomeGenerationSettings.PlainBuilder().addFeature(0,oakOnce).addFeature(0,birchFour).build();
        var equal=new net.minecraft.world.level.biome.BiomeGenerationSettings.PlainBuilder().addFeature(0,oakOnce).addFeature(0,birchOnce).build();
        var displayed=new HashSet<Block>();
        for(int n=0;n<32;n++){
            h.assertTrue(TreePalette.choose(majority,pos,rng).boards()==Blocks.BIRCH_PLANKS,"Four birches outweigh a single oak");
            displayed.add(TreePalette.choose(equal,pos,rng).boards());
        }
        h.assertTrue(displayed.equals(Set.of(Blocks.OAK_PLANKS,Blocks.BIRCH_PLANKS)),"An equal tree mix can produce either timber");
        h.succeed();
    }
}
