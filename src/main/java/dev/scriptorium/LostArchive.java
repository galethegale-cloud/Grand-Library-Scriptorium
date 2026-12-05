package dev.scriptorium;

import com.mojang.serialization.MapCodec;
import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.*;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

final class LostArchive extends Structure {
    static final MapCodec<LostArchive> CODEC=simpleCodec(LostArchive::new);
    static final DeferredRegister<StructureType<?>> TYPES=DeferredRegister.create(Registries.STRUCTURE_TYPE,Scriptorium.ID);
    static final DeferredRegister<StructurePieceType> PIECES=DeferredRegister.create(Registries.STRUCTURE_PIECE,Scriptorium.ID);
    static final Supplier<StructureType<LostArchive>> TYPE=TYPES.register("lost_library_tree",()->()->CODEC);
    static final Supplier<StructurePieceType> PIECE=PIECES.register("lost_library_tree",()->(ctx,tag)->new LostTreePiece(tag));
    static final Supplier<EntityType<ArchiveGuardian>> KEEPER=guardian("lost_book_keeper",1.05f,.72f);
    static final Supplier<EntityType<ArchiveGuardian>> WORM=guardian("lost_bookworm",.72f,.59f);
    private static Supplier<EntityType<ArchiveGuardian>> guardian(String id,float width,float height){
        return Bindery.MOBS.register(id,()->EntityType.Builder.of(ArchiveGuardian::new,MobCategory.MONSTER)
            .sized(width,height).clientTrackingRange(8).build("scriptorium:"+id));
    }
    static void init(IEventBus bus){
        TYPES.register(bus);PIECES.register(bus);
        bus.addListener((net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent e)->{
            e.put(KEEPER.get(),ArchiveGuardian.attributes(true).build());e.put(WORM.get(),ArchiveGuardian.attributes(false).build());
        });
    }
    LostArchive(StructureSettings settings){super(settings);}
    public StructureType<?> type(){return TYPE.get();}
    public Optional<GenerationStub> findGenerationPoint(GenerationContext c){
        int x=c.chunkPos().getMiddleBlockX(),z=c.chunkPos().getMiddleBlockZ();
        int y=c.chunkGenerator().getFirstFreeHeight(x,z,Heightmap.Types.WORLD_SURFACE_WG,c.heightAccessor(),c.randomState());
        int floor=c.chunkGenerator().getFirstFreeHeight(x,z,Heightmap.Types.OCEAN_FLOOR_WG,c.heightAccessor(),c.randomState());
        if(y-floor>2||y+32>=c.heightAccessor().getMaxBuildHeight()||y-9<c.heightAccessor().getMinBuildHeight())return Optional.empty();
        var pos=new BlockPos(x,y,z);
        var biome=c.biomeSource().getNoiseBiome(QuartPos.fromBlock(x),QuartPos.fromBlock(y),QuartPos.fromBlock(z),c.randomState().sampler());
        var palette=TreePalette.choose(c.chunkGenerator().getBiomeGenerationSettings(biome),pos,c.random());long seed=c.random().nextLong();
        return Optional.of(new GenerationStub(pos,builder->builder.addPiece(new LostTreePiece(pos,palette,seed))));
    }
}
