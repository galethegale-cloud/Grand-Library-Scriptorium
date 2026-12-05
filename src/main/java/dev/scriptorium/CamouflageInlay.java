package dev.scriptorium;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
final class CamouflageInlay extends LibraryBlock implements EntityBlock {
    static final BooleanProperty COVERED=BooleanProperty.create("covered");
    static final MapCodec<CamouflageInlay> CODEC=simpleCodec(CamouflageInlay::new);
    CamouflageInlay(Properties p){super(p);registerDefaultState(defaultBlockState().setValue(COVERED,false));}
    @Override protected MapCodec<CamouflageInlay> codec(){return CODEC;}
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){b.add(COVERED);}
    @Override public BlockEntity newBlockEntity(BlockPos p,BlockState s){return new InlayEntity(p,s);}
}
