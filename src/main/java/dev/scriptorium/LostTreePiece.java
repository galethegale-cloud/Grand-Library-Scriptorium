package dev.scriptorium;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.*;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.storage.loot.*;
import net.minecraft.world.level.storage.loot.parameters.*;

final class LostTreePiece extends StructurePiece {
    static final ResourceKey<LootTable> REMNANTS=ResourceKey.create(Registries.LOOT_TABLE,Scriptorium.id("chests/lost_library_books"));
    final BlockPos base;final TreePalette wood;final long seed;
    boolean keeperSpawned,wormSpawned;
    LostTreePiece(BlockPos center,TreePalette wood,long seed){
        super(LostArchive.PIECE.get(),0,new BoundingBox(center.getX()-15,center.getY()-8,center.getZ()-15,center.getX()+15,center.getY()+31,center.getZ()+15));
        base=center;this.wood=wood;this.seed=seed;
    }
    LostTreePiece(CompoundTag tag){
        super(LostArchive.PIECE.get(),tag);base=BlockPos.of(tag.getLong("Root"));wood=TreePalette.load(tag);seed=tag.getLong("Grain");
        keeperSpawned=tag.getBoolean("Keeper");wormSpawned=tag.getBoolean("Worm");
    }
    protected void addAdditionalSaveData(StructurePieceSerializationContext ctx,CompoundTag tag){
        tag.putLong("Root",base.asLong());tag.putLong("Grain",seed);wood.save(tag);
        tag.putBoolean("Keeper",keeperSpawned);tag.putBoolean("Worm",wormSpawned);
    }
    public void postProcess(WorldGenLevel level,StructureManager manager,ChunkGenerator generator,RandomSource random,BoundingBox clip,ChunkPos chunk,BlockPos pivot){
        new Builder(level,clip).build();
    }
    private final class Builder {
        final WorldGenLevel level;final BoundingBox clip;final BlockState log=wood.trunk().defaultBlockState(),boards=wood.boards().defaultBlockState();
        final BlockState leaves;
        Builder(WorldGenLevel level,BoundingBox clip){
            this.level=level;this.clip=clip;var foliage=wood.leaves().defaultBlockState();
            leaves=foliage.hasProperty(LeavesBlock.PERSISTENT)?foliage.setValue(LeavesBlock.PERSISTENT,true):foliage;
        }
        void put(int x,int y,int z,BlockState state){
            var pos=base.offset(x,y,z);if(clip.isInside(pos))level.setBlock(pos,state,2);
        }
        void stem(int x,int y,int z,int r){
            for(int a=-r;a<=r;a++)for(int b=-r;b<=r;b++)if(a*a+b*b<=r*r+1)put(x+a,y,z+b,log);
        }
        void crown(int cx,int cy,int cz,int rx,int ry){
            for(int x=-rx;x<=rx;x++)for(int z=-rx;z<=rx;z++)for(int y=-ry;y<=ry;y++){
                double radial=(x*x+z*z)/(double)(rx*rx)+y*y/(double)(ry*ry);
                long hash=net.minecraft.util.Mth.getSeed(x+cx,y+cy,z+cz)^seed;
                if(radial<.84||radial<=1.04&&Math.floorMod(hash,5)!=0)put(cx+x,cy+y,cz+z,leaves);
            }
        }
        void build(){
            var variation=RandomSource.create(seed);
            int[][] arms={{8,2},{6,-7},{-2,-9},{-8,-4},{-8,5},{2,8}};
            // Foliage first so solid limbs reach into each irregular lobe.
            for(var arm:arms)crown(arm[0],18+variation.nextInt(4),arm[1],5+variation.nextInt(2),4);
            crown(0,24,0,8,5);crown(-3,26,1,4,4);
            for(int y=-5;y<25;y++)stem(0,y,0,y<0?6:y<8?6:y<12?5:y<17?3:y<21?2:1);
            for(var arm:arms){
                for(int i=0;i<=9;i++){
                    int x=Math.round(arm[0]*i/9f),z=Math.round(arm[1]*i/9f);
                    stem(x,11+i,z,i<4?2:1);
                    if(i>0){int r=Math.max(0,2-i/4);for(int y=-5;y<=Math.max(0,4-i/2);y++)stem(x,y,z,r);}
                }
            }
            // The library is carved into the living trunk. Its floor, ceiling, walls and doorway use the same timber.
            for(int x=-4;x<=4;x++)for(int z=-4;z<=4;z++)if(x*x+z*z<=23){
                put(x,0,z,boards);put(x,6,z,boards);
                for(int y=1;y<=5;y++)put(x,y,z,Blocks.AIR.defaultBlockState());
            }
            for(int z=-7;z<=-3;z++)for(int x=-1;x<=1;x++){
                put(x,0,z,boards);for(int y=1;y<=3;y++)put(x,y,z,Blocks.AIR.defaultBlockState());
            }
            for(int x=-2;x<=2;x++)put(x,4,-5,boards);
            for(int side:new int[]{-1,1}){
                for(int z=-1;z<=2;z++){put(side*4,1,z,boards);put(side*4,2,z,boards);}
                shelf(side*3,1,1,side<0?Direction.EAST:Direction.WEST);
                for(int y=2;y<=3;y++)for(int x=4;x<=6;x++)put(side*x,y,-1,Blocks.GLASS_PANE.defaultBlockState());
            }
            put(0,1,3,Blocks.LECTERN.defaultBlockState().setValue(LecternBlock.FACING,Direction.NORTH));
            put(0,5,0,Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING,true));
            put(-2,1,-2,boards);put(-2,2,-2,Blocks.CANDLE.defaultBlockState().setValue(CandleBlock.LIT,true));
            spawn(true,-1,2);spawn(false,2,-1);
        }
        void shelf(int x,int y,int z,Direction facing){
            var pos=base.offset(x,y,z);if(!clip.isInside(pos))return;
            var rng=RandomSource.create(seed^pos.asLong());
            var items=net.minecraft.core.NonNullList.withSize(ShelfEntity.SLOTS,ItemStack.EMPTY);
            var state=Scriptorium.SHELF.get().defaultBlockState().setValue(ArchiveShelf.FACING,facing);
            var params=new LootParams.Builder(level.getLevel()).withParameter(LootContextParams.ORIGIN,pos.getCenter()).create(LootContextParamSets.CHEST);
            var table=level.getLevel().getServer().reloadableRegistries().getLootTable(REMNANTS);
            int count=2+rng.nextInt(3);
            for(int i=0;i<count;i++){
                var book=new ItemStack(Scriptorium.VOLUME.get());
                if(i==0||i>1&&rng.nextBoolean()){
                    var rolls=table.getRandomItems(params,rng.nextLong());
                    if(!rolls.isEmpty()){var reward=rolls.getFirst();StorageVolume.insert(book,reward,reward.getCount(),false);}
                }
                items.set(i,book);state=state.setValue(ArchiveShelf.OCCUPIED.get(i),true);
            }
            level.setBlock(pos,state,2);
            if(level.getBlockEntity(pos) instanceof ShelfEntity shelf){
                var nbt=new CompoundTag();ContainerHelper.saveAllItems(nbt,items,level.registryAccess());
                shelf.loadWithComponents(nbt,level.registryAccess());shelf.setChanged();
            }
        }
        void spawn(boolean keeper,int x,int z){
            var pos=base.offset(x,1,z);if(!clip.isInside(pos)||(keeper?keeperSpawned:wormSpawned))return;
            var entity=(keeper?LostArchive.KEEPER:LostArchive.WORM).get().create(level.getLevel());if(entity==null)return;
            entity.moveTo(pos.getX()+.5,pos.getY(),pos.getZ()+.5,180,0);entity.restrictTo(base,16);
            entity.finalizeSpawn(level,level.getCurrentDifficultyAt(pos),MobSpawnType.STRUCTURE,null);
            if(level.addFreshEntity(entity)){if(keeper)keeperSpawned=true;else wormSpawned=true;}
        }
    }
}
