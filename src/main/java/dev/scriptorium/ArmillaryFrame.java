package dev.scriptorium;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.phys.shapes.*;

final class ArmillaryFrame extends RotatedPillarBlock {
    static final net.minecraft.world.level.block.state.properties.BooleanProperty ASSEMBLED =
        net.minecraft.world.level.block.state.properties.BooleanProperty.create("assembled");
    final boolean corner;
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder){
        super.createBlockStateDefinition(builder);
        builder.add(ASSEMBLED);
    }
    @Override protected RenderShape getRenderShape(BlockState state){
        return state.getValue(ASSEMBLED) ? RenderShape.INVISIBLE : RenderShape.MODEL;
    }
    @Override public float getShadeBrightness(BlockState state,BlockGetter level,BlockPos pos){
        return state.getValue(ASSEMBLED) ? 1.0f : super.getShadeBrightness(state,level,pos);
    }
    @Override protected int getLightBlock(BlockState state,BlockGetter level,BlockPos pos){
        return state.getValue(ASSEMBLED) ? 0 : super.getLightBlock(state,level,pos);
    }
    ArmillaryFrame(boolean corner){super(BlockBehaviour.Properties.ofFullCopy(Blocks.COPPER_BLOCK).noOcclusion());this.corner=corner;registerDefaultState(defaultBlockState().setValue(ASSEMBLED,false));}
    public MapCodec<? extends RotatedPillarBlock> codec(){return simpleCodec(p->new ArmillaryFrame(corner));}
    protected VoxelShape getShape(BlockState state,BlockGetter world,BlockPos pos,CollisionContext ctx){
        if(corner)return box(0,0,0,16,16,16);
        return switch(state.getValue(AXIS)){
            case X->box(0,5,5,16,11,11);case Y->box(5,0,5,11,16,11);case Z->box(5,5,0,11,11,16);
        };
    }
    @Override protected void onRemove(BlockState state,Level level,BlockPos pos,BlockState next,boolean moved){
        if(!state.is(next.getBlock())&&level instanceof ServerLevel server)ArmillarySite.get(server).frameBroken(server,pos);
        super.onRemove(state,level,pos,next,moved);
    }
}
